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
                System.out.println(command.substring(5, command.length()));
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
                String[] part = command.split("\\s+");
                String ee = exiexe(part[0]);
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
}
