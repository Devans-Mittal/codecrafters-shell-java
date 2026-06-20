import java.util.*;
import java.io.*;
public class Main {
    static File currDir = new File(System.getProperty("user.dir"));
    public static void main(String[] args) throws Exception {
        Scanner sx = new Scanner(System.in);
        while(true){
            System.out.print("$ ");
            String command = sx.nextLine();
            if(command.equals("exit") || command.equals("exit 0")){break;}
            else if(command.trim().isEmpty()){continue;} 
            else if(command.startsWith("type ")){
                System.out.println(which(command.substring(5, command.length())));
            }
            else if(command.startsWith("echo ")){
                List<String> tokens = tokenize(command);
                for(int i = 1; i < tokens.size(); i++){
                    if(i > 1) System.out.print(" ");
                    System.out.print(tokens.get(i));
                }
                System.out.println();

            }
            else if(command.equals("pwd")){
                System.out.println(currDir.getAbsolutePath());
            }
            else if(command.startsWith("cd ")){
                String p = command.substring(3).trim();
                if(p.equals("~")){
                    currDir = new File(System.getenv("HOME")).getCanonicalFile();
                }
                else{
                    File newDir = new File(p);
                    if(!newDir.isAbsolute()){
                        newDir = new File(currDir, p);
                    }
                    newDir = newDir.getCanonicalFile();
                    if(newDir.isDirectory()){
                        currDir = newDir;
                    }
                    else{
                        System.out.println("cd: " + command.substring(3) + ": No such file or directory");
                    }
                }
            }
            else{
                List<String> part = tokenize(command);
                String ee = exiexe(part.get(0));
                if(ee != null){
                    ProcessBuilder pb = new ProcessBuilder(part);
                    pb.directory(currDir);
                    pb.inheritIO();
                    Process p = pb.start();
                    p.waitFor();
                }
                else{
                    System.out.println(command + ": command not found");
                }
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
}
