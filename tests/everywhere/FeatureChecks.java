package everywhere;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;
import static everywhere.Checks.*;

final class FeatureChecks {
    static class Platform extends Checks.Context {
        final ByteArrayOutputStream out=new ByteArrayOutputStream();
        String input="";
        @Override public void pickMarkdown(Consumer<Source> read){read.accept(()->new ByteArrayInputStream(input.getBytes("UTF-8")));}
        @Override public void saveMarkdown(Consumer<Target> write){write.accept(()->out);}
    }
    static class Service extends Checks.Fake {
        @Override Page repositories(String tag,String term,long after,int page){
            Page results=new Page();
            for(int i=0;i<25;i++){
                Project p=project("search-"+page+"-"+i,"python");
                p.pushed=i==0?"2020-01-01T00:00:00Z":"2026-12-01T01:20:00Z";
                if(page==1 && i==1)p=explorer();
                results.projects.add(p);
            }
            results.more=page<3;
            return results;
        }
        @Override List<Project> repositoriesByName(List<String> names){
            Project p=project("file","news");p.name=names.get(0);return Collections.singletonList(p);
        }
        @Override List<String> githubTopics(String key){return Arrays.asList("object-detection","computer-vision");}
        @Override String request(String url,String type,String key,String body,int max)throws IOException{
            if(Checks.DEEPSEEK.equals(url) && body.contains("话题推荐助手")){
                check("sk-example".equals(key) && body.contains("照片"),"topic request");
                String payload="{\"topics\":{\"image-recognition\":\"图像识别\",\"../bad\":\"错误\"}}";
                return "{\"choices\":[{\"message\":{\"content\":"+State.GSON.toJson(payload)+"}}]}";
            }
            return super.request(url,type,key,body,max);
        }
    }
    static void run()throws Exception{
        Platform h=new Platform();
        Service api=new Service();
        File home=Files.createTempDirectory(Paths.get("build"),"features").toFile();
        App a=new App(h,home,api);
        a.launch();h.idle(a);
        Project original=a.current();
        a.state.cardOffset=35;
        a.search("compiler");h.idle(a);
        check(a.state.feed.size()==20 && a.query.equals("compiler"),"search page");
        a.disk.submit(()->{}).get();
        check(State.read(home).feed.get(0).name.equals(original.name),"search does not replace persisted feed");
        Project first=a.current();
        a.block(first);
        check(a.state.feed.size()==19 && a.end==19 && !State.contains(a.state.feed,first),"remove blocked project");
        a.append();h.idle(a);
        check(a.state.feed.size()==39 && !State.contains(a.state.feed,first),"append after block");
        a.search("compiler");h.idle(a);
        check(!State.contains(a.state.feed,first),"blocked search");
        Screen ui=new Screen(a);
        a.toast="";render(ui,"search",390,825);
        a.back();h.idle(a);
        check(a.query.isEmpty() && a.current()==original && a.state.cardOffset==35,"restore discovery exactly");
        a.go(App.HIDDEN);render(ui,"hidden",390,825);
        a.unblock(first);
        a.go(App.HOME);
        a.setAfter(Updates.parse("2020-01-01T00:00:00Z"));h.idle(a);
        check(a.state.feed.size()==20 && a.state.feed.stream().allMatch(p->p.timestamp()>a.state.after),"exclusive time filter");
        a.go(App.DATES);a.toast="";render(ui,"dates",390,825);
        check(Updates.local(Updates.parse("2026-10-01 12:03")).equals("2026-10-01 12:03"),"local time");
        a.search("compiler");h.idle(a);
        check(a.state.feed.stream().allMatch(p->p.timestamp()>a.state.after),"search time filter");
        a.exitSearch();
        a.favorite(explorer());a.go(App.SAVED);
        a.exportSaved();a.files.submit(()->{}).get();h.process();
        h.input=h.out.toString("UTF-8").replace("<!-- everywhere:","<!-- previous:");
        check(h.input.contains("<!-- previous:"),"old export metadata marker");
        check(h.input.contains(explorer().url()) && h.input.contains("汇编") && !h.input.contains("sealedKey"),"readable markdown");
        a.state.saved.clear();
        h.input+="\nhttps://github.com/Compiler-Explorer/compiler-explorer\n[另一项](https://github.com/demo/file)\nhttps://github.com/topics/foo\nhttps://github.com/other/..\nhttps://fakegithub.com/some/name";
        a.importSaved();a.files.submit(()->{}).get();h.process();a.metadata.submit(()->{}).get();h.process();
        check(a.state.saved.size()==2 && a.state.saved.get(0).topics.equals(explorer().topics) &&
                a.state.saved.get(1).topics.contains("news"),"import with enrichment and validation");
        a.importSaved();a.files.submit(()->{}).get();h.process();
        check(a.state.saved.size()==2,"merge repeat");
        a.state.saved.addAll(a.state.feed);
        File data=new File("build/live");
        if(data.isDirectory())for(Project p:State.read(data).feed)if(!a.saved(p))a.state.saved.add(p);
        a.toast="";render(ui,"saved",390,825);
        a.go(App.CLOUD);render(ui,"cloud",1120,809);render(ui,"cloud-phone",390,825);
        a.setTheme(2);
        ArrayList<Project> keep=a.state.saved;
        a.state.saved=new ArrayList<>();
        for(int i=0;i<95;i++){
            Project item=project("sample"+i,i%3==0?"ai":i%3==1?"ai-agents":"python");
            for(int j=0;j<8;j++){
                int index=(i*17+j*13)%95;
                String[] special={"llm","claude-code","rag","rust","mcp","c-plus-plus","gemini","terminal","chinese","open-source"};
                item.topics.add(index<special.length*2?special[index/2]:new ArrayList<String>(Topics.ALL).get(index));
            }
            a.state.saved.add(item);
        }
        a.state.translatedTags.put("claude-code","Claude Code");
        render(ui,"cloud-night",390,825);render(ui,"cloud-large",1120,900);
        a.setTheme(1);render(ui,"cloud-light",390,825);a.state.saved=keep;a.setTheme(0);
        Map<String,Integer> counts=Topics.counts(a.state.saved);
        check(counts.get("python")>=20,"tag frequency");
        a.filterSaved("python");
        check(a.savedItems().size()==counts.get("python"),"filter word cloud");
        a.go(App.TAGS);a.summaries.reset(Checks.official(api));
        a.suggest("我想识别照片里的物体");a.topicWorker.submit(()->{}).get(4,TimeUnit.SECONDS);h.process();
        check(a.suggestions.contains("image-recognition") && a.suggestions.contains("object-detection")
                && !a.suggestions.contains("../bad") && !a.draft.contains("image-recognition"),"topic suggestions");
        check(Topics.ALL.size()>150 && Topics.local("图片").contains("image-generation"),"expanded topics");
        render(ui,"suggest",390,825);
        a.clearSuggestions();render(ui,"tags-phone",390,825);
        a.summaries.reset(null);
        a.block(a.current());
        a.close();
        State disk=State.read(home);
        check(disk.blocked.size()==1 && disk.after>0,"durable filters");
        State ranking=new State();
        Project fresh=project("fresh","other"),stale=project("stale","other");
        stale.pushed="2020-01-01T00:00:00Z";fresh.pushed=java.time.Instant.now().toString();
        Feed rank=new Feed(api,ranking,true);
        check(rank.score(fresh)>rank.score(stale),"freshness");
        System.out.println("PASS: markdown, search, restoration, blocking, dates, cloud, AI topics, "+Topics.ALL.size()+" presets");
    }
}
