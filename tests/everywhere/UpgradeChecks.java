package everywhere;

import java.io.*;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;
import com.google.gson.*;
import static everywhere.Checks.*;

final class UpgradeChecks {
    static class Service extends Fake {
        int reviews,groups,lookups;
        @Override Page repositories(String tag,String term,long after,int page){
            check(term.contains("created:>=")&&term.contains("sort:stars"),"rising query");
            lookups++;
            Page list=new Page();
            long now=System.currentTimeMillis();
            for(int i=0;i<15;i++){
                Project p=project("new-tool-"+i,"rust");
                p.created=Instant.ofEpochMilli(now-(i+1)*Rising.DAY/2).toString();
                p.pushed=p.created;p.stars=i==1?95:100;p.forks=5;
                list.projects.add(p);
            }
            return list;
        }
        @Override String request(String url,String type,String key,String body,int max)throws IOException{
            if(!url.equals(DEEPSEEK))return super.request(url,type,key,body,max);
            check(key.equals("sk-example"),"key");
            String inner;
            if(body.contains("为收藏项目分类")){
                groups++;
                String data=JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("messages").get(1).getAsJsonObject().get("content").getAsString();
                check(!data.contains("manual-only"),"manual folder sent to AI");
                int total=JsonParser.parseString(data).getAsJsonArray().size();
                check(total<=12,"bounded request");
                inner="{\"folders\":"+State.GSON.toJson(Collections.nCopies(total,"智能助手"))+"}";
            }else if(body.contains("开源项目评价")){
                reviews++;
                check(body.contains("Jupiter documents"),"README evidence in review");
                inner="{\"use\":{\"score\":9,\"reason\":\"可以批量整理本地文档。\"},\"ease\":{\"score\":7,\"reason\":\"安装前需要准备运行环境。\"},\"docs\":{\"score\":8,\"reason\":\"文档提供了完整的命令示例。\"},\"risk\":\"使用旧系统时，请先核对支持的版本。\"}";
            }else return super.request(url,type,key,body,max);
            return "{\"choices\":[{\"message\":{\"content\":"+State.GSON.toJson(inner)+"}}]}";
        }
    }
    static void switchModel()throws Exception{
        Context h=new Context();Service api=new Service();
        App a=new App(h,Files.createTempDirectory(Paths.get("build"),"featureSwitch").toFile(),api);
        try{
            a.state.prefetch=false;a.state.previews=false;
            Project p=project("pending","ai");
            a.state.saved.add(p);
            a.modelChanged(official(api));
            a.go(App.FOLDERS);a.extra.classify();
            // Finish the worker, but switch models before the UI receives its reply.
            a.extra.worker.submit(()->{}).get();
            a.modelChanged(official(api));h.process();
            check(api.groups==1 && a.extra.suggestions.isEmpty() && !a.extra.classifying && a.state.folders.isEmpty(),"ignore stale folder suggestions");
            a.go(App.SAVED);a.state.options.evaluate=true;a.show(p);
            a.extra.reviewer.submit(()->{}).get();
            a.modelChanged(null);h.process();
            check(api.reviews==1 && a.state.reviews.isEmpty() && a.extra.pendingReview.isEmpty(),"ignore stale review");
        }finally{a.close();}
    }
    static void run()throws Exception{
        switchModel();
        Context h=new Context();Service api=new Service();
        File dir=Files.createTempDirectory(Paths.get("build"),"features").toFile();
        App a=new App(h,dir,api);
        State s=a.state;
        Extras e=a.extra;
        Screen ui=new Screen(a);
        try{
            s.prefetch=false;s.previews=false;
            e.parameter(0,0);e.parameter(1,0);e.parameter(2,100);e.parameter(3,100);
            s.tags.clear();s.tags.add("ai");
            Project negative=project("ignored","ai"),next=project("next","ai");
            next.name="another/next";
            s.history.add(next);
            Feed f=new Feed(api,s,true);
            check(f.score(next)==f.score(project("unrelated","other")),"personalization off");
            f.load();
            check(f.batch.size()==20 && f.countMatches(f.batch)==20 && f.batch.stream().allMatch(p->p.stars<100),"low stars and tag controls");
            s.feed.add(negative);s.feed.add(next);a.updateBounds();
            render(ui,null,390,840);ui.feedbackAt(ui.x+70,ui.y+70);
            check(a.page==App.FEEDBACK && e.target==negative,"long press");
            e.feedback(1);
            f=new Feed(api,s,false);
            check(!s.feed.contains(negative)&&s.rejected(negative) && !s.hidden(negative) &&
                f.score(next)<f.score(project("neutral","other")),"negative feedback");
            e.pick(negative,App.FEEDBACK);e.feedback(3);
            check(s.hidden(negative)&&!s.hidden(next)&&new Feed(api,s,true).muted(negative),"author filter");
            s.mutedOwners.clear();a.go(App.HIDDEN);render(ui,null,390,840);
            ui.hits.get(ui.hits.size()-1).task.run();
            check(s.less.isEmpty() && !s.rejected(negative),"undo feedback");
            s.less.add(negative);
            a.back();
            e.parameter(4,40);
            for(int i=0;i<19;i++){Project p=project("looked-"+i,"ai");p.name="reader/book"+i;s.history.add(p);}
            f=new Feed(api,s,true);
            check(!f.revisit.isEmpty()&&Collections.disjoint(f.revisit,s.history.subList(0,5)),"revisit cooldown");
            e.defaults();
            a.go(App.SETTINGS);e.preferences();a.toast="";
            render(ui,"prefs21",390,840);
            Screen.Hit firstTrack=ui.sliders.get(0);
            ui.beginSlide(firstTrack.x+80,firstTrack.y+10);
            check(ui.slide(firstTrack.x+firstTrack.w,firstTrack.y+10)&&s.options.personal==100,"drag preferences");
            ui.beginSlide(firstTrack.x+80,firstTrack.y+10);
            check(!ui.slide(firstTrack.x+72,firstTrack.y+30)&&s.options.personal==100,"vertical scroll stays vertical");
            e.defaults();a.toast="";
            e.reading(0,3);e.reading(1,0);e.reading(2,3);
            check(s.previews&&s.options.picture==3,"image preference");
            e.reading(2,0);
            a.scroll=a.maxScroll;render(ui,"reading21",390,840);
            e.immersion();render(ui,"immersion21",320,580);
            check(ui.nav==0 && ui.font==19 && ui.hero==102 && e.immersive && a.back() && !e.immersive,"immersion and typography");
            e.openBoard(7,true);e.boards.submit(()->{}).get();h.process();
            check(api.lookups==2&&e.board.size()>=13&&e.board.size()<=14&&e.board.get(0).rate==100,"rising scores, dates, duplicates");
            e.openBoard(7,false);check(api.lookups==2,"board cache");
            s.mutedOwners.clear();render(ui,"rising21",390,840);
            Project main=project("manual-only","ai");
            s.saved.add(main);s.assign("工作",main);s.assign("整理",main);
            for(int i=0;i<14;i++){
                Project p=project(new String[]{"DeepResearch","OpenStudio","inference","MiniMind","DocChat","tiny-ui","Cloud"}[i%7]+(i>=7?"-tools":""),i%2==0?"ai":"java");
                s.saved.add(p);
            }
            e.filterFolder("工作");check(a.savedItems().size()==1,"folder filter");
            e.pick(main,App.PICK);e.assign("工作");check(s.memberships(main).size()==1,"toggle folder");
            e.assign("工作");a.back();e.filterFolder("");
            e.classify();e.worker.submit(()->{}).get();h.process();
            check(e.localOnly&&e.suggestions.size()==14&&e.suggestions.containsValue("人工智能"),"offline fallback");
            a.back();a.summaries.reset(official(api));
            e.classify();e.worker.submit(()->{}).get();h.process();
            check(!e.classifying && api.groups==2 && e.suggestions.size()==14 && !s.folders.containsKey("智能助手"),"AI batching, preview");
            e.omitted.add(Feed.key(s.saved.get(1)));
            render(ui,"classify21",390,840);
            e.applyClassification();a.toast="";
            check(s.folders.get("智能助手").size()==13&&s.memberships(main).size()==2&&s.memberships(s.saved.get(1)).isEmpty(),"selected only");
            render(ui,"folders21",390,840);
            State imported=new State();
            Markdown.merge(imported,Markdown.parse(new ByteArrayInputStream(Markdown.export(s).getBytes("UTF-8"))));
            check(imported.folders.equals(s.folders),"markdown folders");
            e.graph(main);
            check(new Connections(s,main).links.size()==14,"graph");
            render(ui,"graph21",390,840);render(ui,"graph21desk",1100,810);
            a.show(main);check(api.reviews==0&&!s.options.evaluate,"evaluation opt in");a.back();
            e.evaluation();a.show(main);e.reviewer.submit(()->{}).get();h.process();
            check(api.reviews==1 && s.reviews.containsKey(main.version()),"AI review");
            render(ui,null,390,840);a.scroll=a.maxScroll;render(ui,"review21",390,840);
            e.pick(main,App.PICK);a.back();check(a.detail==main,"return to detail");
            a.back();a.show(main);e.reviewer.submit(()->{}).get();h.process();
            check(api.reviews==1,"reuse evaluation");
            e.evaluation();a.back();check(!s.options.evaluate,"disable evaluation");
            a.favorite(main);check(s.memberships(main).isEmpty(),"clear folder links on removal");
            e.deleteFolder("工作");check(s.saved.size()==14 && !s.folders.containsKey("工作"),"non-destructive delete");
        }finally{a.close();}
        State copy=State.read(dir);
        check(copy.options.font==3 && copy.folders.equals(s.folders) && copy.reviews.size()==1 && copy.less.size()==1,"restored features");
        System.out.println("PASS: feedback, parameters, rising, immersion, reading, folders, AI preview, graph and evaluation");
    }
}
