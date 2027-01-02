package everywhere;

import java.util.*;
import java.util.regex.*;
import java.io.*;
import java.nio.charset.StandardCharsets;

final class Markdown {
    // Keep a human-readable list and optional metadata for offline round trips.
    // Only accept literal repository URLs, never arbitrary targets from Markdown.
    private static final Pattern URL=Pattern.compile("(?i)(?<![\\w./@:-])https?://(?:www\\.)?github\\.com/([a-z0-9-]{1,39}/[\\w.-]{1,104})(?=[/?#\\s)\\]>，。；,;|\"']|$)");
    private static final Pattern META=Pattern.compile("^<!-- [a-zA-Z0-9_-]{3,32}:([A-Za-z0-9+/=]+) -->$");
    private static final Set<String> RESERVED=new HashSet<>(Arrays.asList("topics","orgs","users","settings","search","collections","sponsors","features","marketplace","explore","apps","login","new","events"));
    static final int LIMIT=16*1024*1024;

    static class Entry {
        Project project;
        List<String> folders=new ArrayList<>();
        String summary="",intro="";
        Entry(Project p){project=p;}
    }
    static Project placeholder(String name){
        Project p=new Project();
        p.name=name;p.description=p.language=p.pushed="";p.license="未注明";p.stars=p.forks=-1;
        return p;
    }
    static String export(State state){
        StringBuilder out=new StringBuilder("# GitHubEverywhere收藏\n\n共 "+state.saved.size()+" 个 GitHub 项目\n\n");
        for(Project p:state.saved){
            Entry entry=new Entry(p);
            entry.folders=state.memberships(p);
            entry.intro=state.intro(p);
            String summary=state.summary(p);
            entry.summary=summary==null?state.guide(p):summary;
            out.append("## [").append(p.name).append("](").append(p.url()).append(")\n\n");
            if(!entry.folders.isEmpty())out.append("收藏夹　").append(String.join("、",entry.folders).replace("<","&lt;").replace(">","&gt;")).append("\n\n");
            String text=entry.summary.isEmpty()?entry.intro:entry.summary;
            if(!text.isEmpty())out.append(text.replace("\n","\n\n示例　").replace("<","&lt;").replace(">","&gt;")).append("\n\n");
            if(p.stars>=0)out.append("星标 ").append(p.stars).append(" · 派生 ").append(p.forks).append(" · ");
            out.append("最后更新 ").append(p.updated()).append("\n\n");
            if(!p.topics.isEmpty()){
                out.append("标签　");
                for(String t:p.topics)out.append('#').append(t).append("  ");
                out.append("\n\n");
            }
            String data=Base64.getEncoder().encodeToString(State.GSON.toJson(entry).getBytes(StandardCharsets.UTF_8));
            out.append("<!-- everywhere:").append(data).append(" -->\n\n");
        }
        return out.toString();
    }
    static List<Entry> parse(InputStream input)throws IOException{
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        byte[] block=new byte[8192];
        int n;
        while((n=input.read(block))!=-1){
            if(buf.size()+n>LIMIT)throw new IOException("文件超过 16 MB");
            buf.write(block,0,n);
        }
        LinkedHashMap<String,Entry> results=new LinkedHashMap<>();
        String last="";
        for(String line:buf.toString("UTF-8").split("\\r?\\n")){
            Matcher meta=META.matcher(line.trim());
            if(line.length()<48000 && meta.matches()){
                try{
                    Entry e=State.GSON.fromJson(new String(Base64.getDecoder().decode(meta.group(1)),StandardCharsets.UTF_8),Entry.class);
                    Project p=e.project;
                    if(!Project.valid(p.name) || !p.name.equalsIgnoreCase(last) || p.language==null || p.license==null ||
                            p.pushed==null || p.description==null || p.topics==null || p.topics.size()>50 ||
                            p.description.length()>3000 || p.language.length()>50 || p.license.length()>60 ||
                            (!p.pushed.isEmpty() && p.timestamp()==0))continue;
                    p.topics.removeIf(t->!Topics.valid(t));
                    if(!Chinese.readable(e.summary) || e.summary.length()>600)e.summary="";
                    if(!Chinese.readable(e.intro) || e.intro.length()>1500)e.intro="";
                    results.put(last,e);
                }catch(RuntimeException ignored){ /* The plain link remains usable. */ }
                continue;
            }
            if(line.startsWith("收藏夹　"))continue;
            Matcher links=URL.matcher(line);
            while(links.find()){
                String name=links.group(1).replaceFirst("\\.+$","").replaceFirst("(?i)\\.git$","");
                if(!Project.valid(name) || RESERVED.contains(name.substring(0,name.indexOf('/')).toLowerCase(Locale.ROOT)))continue;
                last=name.toLowerCase(Locale.ROOT);
                results.putIfAbsent(last,new Entry(placeholder(name)));
            }
        }
        return new ArrayList<>(results.values());
    }
    static int merge(State state,List<Entry> entries){
        Set<String> existing=new HashSet<>();
        for(Project p:state.saved)existing.add(p.name.toLowerCase(Locale.ROOT));
        int count=0;
        for(Entry e:entries){
            Project p=e.project;
            if(e.folders!=null && e.folders.size()<=200)for(String folder:e.folders)state.assign(folder,p);
            if(!existing.add(p.name.toLowerCase(Locale.ROOT)))continue;
            state.saved.add(p);
            if(!e.summary.isEmpty() && state.summary(p)==null)state.saveGuide(p,e.summary);
            if(!e.intro.isEmpty() && state.intro(p).isEmpty())state.saveTranslation(p,e.intro);
            count++;
        }
        return count;
    }
}
