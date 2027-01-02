package everywhere;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;

final class WindowsHosts {
    private static final String BEGIN="# BEGIN GitHubEverywhere";
    private static final String END="# END GitHubEverywhere";
    static final String ACTION="--update-github-hosts";

    static boolean request(String lines)throws Exception{
        String file=System.getProperty("jpackage.app-path");
        if(file==null || !Files.isRegularFile(Paths.get(file)))return false;
        String argument=lines.isEmpty()?"clear":lines.trim().replace(' ','=').replace('\n',',');
        validated(argument);
        String script="$ErrorActionPreference='Stop'; $p=Start-Process -FilePath '"+
            file.replace("'","''")+"' -Verb RunAs -WindowStyle Hidden -Wait -PassThru -ArgumentList '"+
            ACTION+" "+argument+"'; exit $p.ExitCode";
        String powershell=Paths.get(System.getenv("SystemRoot"),"System32","WindowsPowerShell","v1.0","powershell.exe").toString();
        return new ProcessBuilder(powershell,"-NoProfile","-NonInteractive","-Command",script).start().waitFor()==0;
    }
    static Map<String,String> validated(String arg)throws IOException{
        Map<String,String> result=new LinkedHashMap<>();
        if(arg.equals("clear"))return result;
        for(String pair:arg.split(",",-1)){
            String[] parts=pair.split("=",-1);
            if(parts.length!=2 || !GitHubAccess.valid(parts[0]) || !GitHubAccess.DOMAINS.contains(parts[1])
                    || result.put(parts[1],parts[0])!=null)throw new IOException("Invalid mapping");
        }
        return result;
    }
    // Keep all pre-existing bytes, including the original encoding, comments and line endings.
    static byte[] update(byte[] original,String arg)throws IOException{
        Map<String,String> targets=validated(arg);
        String body=new String(original,StandardCharsets.ISO_8859_1);
        if(body.indexOf('\0')>=0)throw new IOException("Unknown encoding");
        String eol=body.contains("\r\n")?"\r\n":"\n";
        int start=body.indexOf(BEGIN),end=body.indexOf(END);
        if(start>=0 || end>=0){
            if(start<0 || start> end || body.lastIndexOf(BEGIN)!=start || body.lastIndexOf(END)!=end ||
                    (start>0 && body.charAt(start-1)!='\n'))throw new IOException("Incomplete marker");
            String[] section=body.substring(start,end).split("\\r?\\n");
            if(section.length==0 || !section[0].equals(BEGIN))throw new IOException("Unexpected block header");
            for(int i=1;i<section.length;i++)validated(section[i].replace(' ','='));
            int last=end+END.length();
            if(last<body.length() && body.charAt(last)=='\r')last++;
            if(last<body.length() && body.charAt(last++)!='\n')throw new IOException("Unexpected block footer");
            body=body.substring(0,start)+body.substring(last);
        }
        if(!targets.isEmpty()){
            for(String line:body.split("\\r?\\n")){
                String[] fields=line.split("#",2)[0].trim().toLowerCase(Locale.ROOT).split("\\s+");
                for(int j=1;j<fields.length;j++)if(targets.containsKey(fields[j]))throw new IOException("Existing manual entry");
            }
            if(!body.isEmpty() && !body.endsWith("\n"))body+=eol;
            body+=BEGIN+eol+GitHubAccess.hosts(targets).replace("\n",eol)+END+eol;
        }
        return body.getBytes(StandardCharsets.ISO_8859_1);
    }
    static int run(String argument){
        try{
            validated(argument);
            Path dir=Paths.get(System.getenv("SystemRoot"),"System32","drivers","etc");
            Path hosts=dir.resolve("hosts");
            if(!Files.isRegularFile(hosts,LinkOption.NOFOLLOW_LINKS) || Files.size(hosts)>8_000_000)return 2;
            byte[] before=Files.readAllBytes(hosts),after=update(before,argument);
            if(Arrays.equals(before,after))return 0;
            Path backup=dir.resolve("hosts.GitHubEverywhere-"+UUID.randomUUID()+".bak");
            Files.write(backup,before,StandardOpenOption.CREATE_NEW);
            if(!Arrays.equals(before,Files.readAllBytes(hosts)))return 3;
            try{Files.write(hosts,after,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING);}
            catch(IOException e){Files.write(hosts,before,StandardOpenOption.WRITE,StandardOpenOption.TRUNCATE_EXISTING);throw e;}
            return 0;
        }catch(Exception ex){return 1;}
    }
}
