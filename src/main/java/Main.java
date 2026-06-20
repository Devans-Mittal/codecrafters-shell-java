import java.util.*;
import java.io.*;
public class Main {
    public static void main(String[] args) throws Exception {
        // TODO: Uncomment the code below to pass the first stage
        System.out.print("$ ");
        Scanner sx = new Scanner(System.in);
        String command = sx.nextLine();
        while(!command.equals("exit")){
            if(command.startsWith("type ")){
                System.out.println(which(command.substring(5, command.length())));
            }
            else if(command.startsWith("echo ")){
                System.out.println(command.substring(5, command.length()));
            }
            else{
                System.out.println(command + ": command not found");
            }
            System.out.print("$ ");
            command = sx.nextLine();
        }

    }

    public static String which(String command){
        switch(command){
            case "echo":
            case "exit":
            case "type":
                return command + " is a shell builtin";
        }
        String path = System.getenv("PATH");
        String[] paths = path.split(":");
        for(String p: paths){
            File f = new File(p + "/" + command);
            if(f.exists() && f.canExecute()){
                return command + " is "+ f.getAbsolutePath();
            }
        }
        return command + ": not found";
    }
}
