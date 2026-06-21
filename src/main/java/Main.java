import java.util.*;
import java.io.*;
public class Main {
    static File currDir = new File(System.getProperty("user.dir"));
    static List<Job> jobs = new ArrayList<>();
    static int nextJobId = 1;
    static PriorityQueue<Integer> freeJobIds = new PriorityQueue<>();
    public static void main(String[] args) throws Exception {
        Scanner sx = new Scanner(System.in);
        while(true){
            reapJobs();
            printDoneNotifications();
            cleanupDoneJobs();

            
            if (System.console() != null && args.length == 0) {
                System.out.print("$ ");
                System.out.flush();
            }
            String command = sx.nextLine();

            if(command.equals("exit") || command.equals("exit 0")){break;}
            else if(command.trim().isEmpty()){continue;} 

            List<String> tokens = tokenize(command);

            if (tokens.contains("|")) {
                runPipeline(parsePipeline(tokens));
                continue;
            }

            Redirection r = parse(tokens);
            if (r.cmd.isEmpty()) continue;

            String cmd = r.cmd.get(0);

            switch (cmd) {
                case "echo": {
                    createErrFileIfNeeded(r);
                    PrintStream out = getOut(r);
                    for (int i = 1; i < r.cmd.size(); i++) {
                        if (i > 1) out.print(" ");
                        out.print(r.cmd.get(i));
                    }
                    out.println();
                    if (out != System.out) out.close();
                    break;
                }
                case "pwd": {
                    createErrFileIfNeeded(r);
                    PrintStream out = getOut(r);
                    out.println(currDir.getAbsolutePath());
                    if (out != System.out) out.close();
                    break;
                }
                case "type": {
                    createErrFileIfNeeded(r);
                    PrintStream out = getOut(r);
                    if (r.cmd.size() > 1) {
                        out.println(which(r.cmd.get(1)));
                    }
                    if (out != System.out) out.close();
                    break;
                }
                case "cd": {
                    if (r.cmd.size() < 2) break;
                    String p = r.cmd.get(1);

                    if (p.equals("~")) {
                        currDir = new File(System.getenv("HOME")).getCanonicalFile();
                    } else {
                        File newDir = new File(p);
                        if (!newDir.isAbsolute()) {
                            newDir = new File(currDir, p);
                        }
                        newDir = newDir.getCanonicalFile();
                        if (newDir.isDirectory()) {
                            currDir = newDir;
                        } else {
                            System.out.println("cd: " + p + ": No such file or directory");
                        }
                    }
                    break;
                }
                case "jobs": {
                    try { Thread.sleep(50); } catch (InterruptedException ignored) {}
                    
                    reapJobs();
                    
                    for (Job j : jobs) {
                        String marker = getMarker(j);
                        String state = j.done ? "Done" : "Running";
                        String cmdText = j.done
                                ? j.command.replaceAll("\\s*&\\s*$", "")
                                : j.command;

                        System.out.printf("[%d]%s  %-22s %s%n",
                                j.id, marker, state, cmdText);
                    }
                    for (Job j : jobs) if (j.done) j.reported = true;
                    cleanupDoneJobs();
                    break;
                }
                default:
                    runExternal(r, command);
            }
        }
    }

    public static String which(String command){
        switch(command){
            case "echo":
            case "exit":
            case "type":
            case "pwd":
            case "cd":
            case "jobs":
                return command + " is a shell builtin";
        }
        String ee = exiexe(command);
        if (ee != null){
            return command + " is " + ee;
        }
        return command + ": not found";
    }

    public static String exiexe(String command){
        String path = System.getenv("PATH");
        String[] paths = path.split(File.pathSeparator);
        for(String p: paths){
            File f = new File(p,command);  // p,command can also be written instead of p + "/" + command
            if(f.exists() && f.canExecute()){
                return f.getAbsolutePath();
            }
        }
        return null;
    }
    
    public static List<String> tokenize(String command) {
        List<String> tokens = new ArrayList<>();
        StringBuilder curr = new StringBuilder();

        boolean inSingle = false;
        boolean inDouble = false;
        boolean escaping = false;

        for (int i = 0; i < command.length(); i++) {
            char c = command.charAt(i);

            if (escaping) {
                curr.append(c);
                escaping = false;
                continue;
            }
            
            if (!inSingle && !inDouble) {
                if (c == '&') {
                    if (curr.length() > 0) {
                        tokens.add(curr.toString());
                        curr.setLength(0);
                    }

                    tokens.add("&");
                    continue;
                }

                if (c == '|') {
                    if (curr.length() > 0) {
                        tokens.add(curr.toString());
                        curr.setLength(0);
                    }
                    tokens.add("|");
                    continue;
                }

                if (c == '>' ||
                    ((c == '1' || c == '2')
                        && i + 1 < command.length()
                        && command.charAt(i + 1) == '>')) {
                    if (curr.length() > 0) {
                        tokens.add(curr.toString());
                        curr.setLength(0);
                    }
                    // 1> 1>> 2> 2>>
                    if ((c == '1' || c == '2')
                            && i + 1 < command.length()
                            && command.charAt(i + 1) == '>') {
                        String op = "" + c + ">";
                        i++;
                        if (i + 1 < command.length()
                                && command.charAt(i + 1) == '>') {
                            op += ">";
                            i++;
                        }
                        tokens.add(op);
                        continue;
                    }
                    // > >>
                    if (c == '>') {
                        String op = ">";
                        if (i + 1 < command.length()
                                && command.charAt(i + 1) == '>') {
                            op = ">>";
                            i++;
                        }
                        tokens.add(op);
                        continue;
                    }
                }
            }

            if (inDouble && c == '\\' && i + 1 < command.length()) {
                char next = command.charAt(i + 1);

                if (next == '"' || next == '\\' || next == '$' || next == '`') {
                    curr.append(next);
                    i++;
                } else {
                    curr.append('\\');
                }
                continue;
            }

            if (!inSingle && !inDouble && c == '\\') {
                escaping = true;
                continue;
            }

            if (c == '\'' && !inDouble) {
                inSingle = !inSingle;
            }
            else if (c == '"' && !inSingle) {
                inDouble = !inDouble;
            }
            else if (Character.isWhitespace(c) && !inSingle && !inDouble) {
                if (curr.length() > 0) {
                    tokens.add(curr.toString());
                    curr.setLength(0);
                }
            }
            else {
                curr.append(c);
            }
        }

        if (curr.length() > 0) {
            tokens.add(curr.toString());
        }

        return tokens;
    }

    public static Redirection parse(List<String> tokens) {
        Redirection r = new Redirection();

        for (int i = 0; i < tokens.size(); i++) {
            String t = tokens.get(i);

            switch (t) {
                case ">":
                case "1>":
                    r.stdout = new File(tokens.get(++i));
                    r.appendOut = false;
                    break;

                case ">>":
                case "1>>":
                    r.stdout = new File(tokens.get(++i));
                    r.appendOut = true;
                    break;

                case "2>":
                    r.stderr = new File(tokens.get(++i));
                    r.appendErr = false;
                    break;

                case "2>>":
                    r.stderr = new File(tokens.get(++i));
                    r.appendErr = true;
                    break;
                case "&":
                    if(i == tokens.size() - 1){
                        r.background = true;
                    }
                    else{
                        r.cmd.add("&");
                    }
                    break;
                default:
                    r.cmd.add(t);
            }
        }

        return r;
    }

    static List<List<String>> parsePipeline(List<String> tokens) {
        List<List<String>> pipeline = new ArrayList<>();
        List<String> current = new ArrayList<>();

        for (String t : tokens) {
            if (t.equals("|")) {
                pipeline.add(current);
                current = new ArrayList<>();
            } else {
                current.add(t);
            }
        }

        if (!current.isEmpty()) {
            pipeline.add(current);
        }

        return pipeline;
    }

    static void runPipeline(List<List<String>> cmds) throws Exception {

        InputStream prevOut = null;

        for (int i = 0; i < cmds.size(); i++) {

            List<String> cmd = cmds.get(i);
            boolean isLast = (i == cmds.size() - 1);

            PipedOutputStream pipeOut = isLast ? null : new PipedOutputStream();
            PipedInputStream pipeIn = isLast ? null : new PipedInputStream(pipeOut);

            boolean isBuiltin = isBuiltin(cmd.get(0));

            if (isBuiltin) {

                ByteArrayOutputStream baos = new ByteArrayOutputStream();
                executeBuiltin(cmd, baos);

                byte[] data = baos.toByteArray();

                if (prevOut != null) {
                    // prevOut.readAllBytes(); // drain old stream safely
                }

                if (!isLast) {
                    pipeOut.write(data);
                    pipeOut.close();
                    prevOut = pipeIn;
                } else {
                    System.out.flush();
                    System.out.print(new String(data));
                    System.out.flush();
                }

                continue;
            }

            ProcessBuilder pb = new ProcessBuilder(cmd);
            pb.directory(currDir);

            Process p = pb.start();

            // FEED INPUT
            if (prevOut != null) {
                InputStream in = prevOut;
                OutputStream out = p.getOutputStream();

                Thread t = new Thread(() -> {
                    try (in; out) {
                        byte[] buffer = new byte[8192];
                        int read;
                        while ((read = in.read(buffer)) != -1) {
                            out.write(buffer, 0, read);
                            out.flush(); // <-- CRUCIAL: Wakes up the next process immediately!
                        }
                    } catch (Exception ignored) {
                        // When 'head' exits, writing to 'out' throws a "Broken pipe" exception.
                        // Ignoring it here is correct, and the try-with-resources closes 'in', 
                        // which correctly sends a SIGPIPE to 'tail'.
                    }
                });
                t.start();
            }

            if (!isLast) {
                prevOut = p.getInputStream();
            } else {
                InputStream in = p.getInputStream();

                // Synchronous manual pump for the final output
                try {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        System.out.write(buffer, 0, read);
                        System.out.flush(); // <-- CRUCIAL: Print to terminal immediately
                    }
                    p.waitFor();
                } catch (Exception ignored) {}
            }
        }
    }

    static boolean isBuiltin(String cmd) {
        return cmd.equals("echo") ||
            cmd.equals("pwd") ||
            cmd.equals("type") ||
            cmd.equals("cd") ||
            cmd.equals("jobs");
    }

    static void executeBuiltin(List<String> cmd, OutputStream out) throws Exception {
        PrintStream ps = new PrintStream(out);

        String name = cmd.get(0);

        switch (name) {
            case "echo":
                for (int i = 1; i < cmd.size(); i++) {
                    if (i > 1) ps.print(" ");
                    ps.print(cmd.get(i));
                }
                ps.println();
                break;

            case "pwd":
                ps.println(currDir.getAbsolutePath());
                break;

            case "type":
                if (cmd.size() > 1) {
                    ps.println(which(cmd.get(1)));
                }
                break;

            default:
                break;
        }
    }

    static void transferAsync(InputStream in, OutputStream out) {
        new Thread(() -> {
            try (in; out) {
                in.transferTo(out);
            } catch (Exception ignored) {}
        }).start();
    }

    static class Redirection {
        List<String> cmd = new ArrayList<>();
        File stdout = null;
        File stderr = null;
        boolean appendOut = false;
        boolean appendErr = false;
        boolean background = false;
    }

    public static PrintStream getOut(Redirection r) throws Exception {
        if (r.stdout == null) return System.out;

        return new PrintStream(
            new FileOutputStream(r.stdout, r.appendOut)
        );
    }

    public static PrintStream getErr(Redirection r) throws Exception {
        if (r.stderr == null) return System.err;

        return new PrintStream(
            new FileOutputStream(r.stderr, r.appendErr)
        );
    }

    public static void createErrFileIfNeeded(Redirection r) throws Exception {
        if (r.stderr != null) {
            new FileOutputStream(r.stderr, r.appendErr).close();
        }
    }

    static class Job {
        int id;
        Process process;
        String command;
        boolean done = false;
        boolean reported = false;
        boolean notified = false;
        Job(int id, Process process, String command) {
            this.id = id;
            this.process = process;
            this.command = command;
        }
    }

    public static void runExternal(Redirection r, String rawCommand) throws Exception {

        String ee = exiexe(r.cmd.get(0));

        if (ee == null) {
            System.out.println(rawCommand + ": command not found");
            return;
        }

        ProcessBuilder pb = new ProcessBuilder(r.cmd);
        pb.directory(currDir);

        // stdout
        if (r.stdout == null) {
            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
        } else if (r.appendOut) {
            pb.redirectOutput(ProcessBuilder.Redirect.appendTo(r.stdout));
        } else {
            pb.redirectOutput(r.stdout);
        }

        // stderr
        if (r.stderr == null) {
            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
        } else if (r.appendErr) {
            pb.redirectError(ProcessBuilder.Redirect.appendTo(r.stderr));
        } else {
            pb.redirectError(r.stderr);
        }

        Process p = pb.start();

        if (r.background) {
            int id = allocateJobId();
            String displayCmd = rawCommand.trim();
            jobs.add(new Job(id, p, displayCmd));
            System.out.println("[" + id + "] " + getPid(p));
        } else {
            p.waitFor();
        }
    }

    public static long getPid(Process p) {
        return p.pid();
    }

    static void reapJobs() {
        for (Job j : jobs) {
            if (j.done) continue;
            
            // Much cleaner than catching IllegalThreadStateException!
            if (!j.process.isAlive()) {
                j.done = true;
            }
        }
    }

    static String getMarker(Job target) {
        // Just look at the main jobs list!
        int idx = jobs.indexOf(target);
        
        // If it's the last job in the list, it's the current (+) job
        if (idx == jobs.size() - 1) return "+";
        
        // If it's the second to last, it's the previous (-) job
        if (idx == jobs.size() - 2) return "-";
        
        return " ";
    }

    static int allocateJobId() {
        if (!freeJobIds.isEmpty()) {
            return freeJobIds.poll();
        }
        return nextJobId++;
    }

    static void cleanupDoneJobs() {
        Iterator<Job> it = jobs.iterator();
        while (it.hasNext()) {
            Job j = it.next();
            if (j.done && j.reported) {
                freeJobIds.add(j.id);
                it.remove();
            }
        }
    }

    static void printDoneNotifications() {
        for (Job j : jobs) {
            if (j.done && !j.reported) {
                System.out.printf(
                    "[%d]%s  Done                 %s%n",
                    j.id,
                    getMarker(j),
                    j.command.replaceAll("\\s*&\\s*$", "")
                );
                j.reported = true;
            }
        }
    }
}
