package starflow;

import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static starflow.Checks.*;

final class ModeChecks {
    static class Platform extends Checks.Context {
        boolean dark;
        public boolean systemDark(){return dark;}
    }
    static class TestApi extends Checks.Fake {
        List<String> terms=new ArrayList<>();
        int plans,docs;
        @Override String request(String url,String type,String key,String body,int max)throws IOException{
            if(url.equals(DEEPSEEK) && body.contains("GitHub 开源项目搜索计划")){
                check(key.equals("sk-example") && body.contains("字幕"),"search key routing");
                plans++;
                String text="{\"queries\":[\"subtitle editor\",\"#subtitles\",\"user:example\",\"https://bad\"],\"signals\":[\"subtitle\",\"offline\",\"subtitles\"]}";
                return "{\"choices\":[{\"message\":{\"content\":"+State.GSON.toJson(text)+"}}]}";
            }
            if(url.startsWith(RAW))docs++;
            return super.request(url,type,key,body,max);
        }
        @Override Page repositories(String tag,String term,long after,int page){
            Page result=new Page();
            terms.add(term);
            String name=term.startsWith("stars:")?"random":term.contains("subtitle")?"captions":"project";
            if(term.startsWith("#"))result.projects.add(Checks.explorer());
            for(int i=0;i<30;i++){
                Project p=project(name+page+"-"+i,i%2==0?"subtitles":"python");
                if(i==6)p.description="Offline subtitle editor";
                if(i==4)p.topics.add("compiler");
                if(term.startsWith("stars:"))p.stars=1+i;
                result.projects.add(p);
            }
            result.more=page<3;
            return result;
        }
    }
    static void run()throws Exception{
        Platform h=new Platform();
        TestApi api=new TestApi();
        File folder=Files.createTempDirectory(Paths.get("build"),"modes").toFile();
        App a=new App(h,folder,api);
        a.launch();h.idle(a);
        Screen ui=new Screen(a);
        render(ui,null,390,825);
        Project original=a.current();
        a.state.cardOffset=18;
        a.openDaily();h.idle(a);
        check(a.state.feed.size()==10 && a.daily(),"daily ten");
        List<Project> daily=new ArrayList<>(a.state.feed);
        int calls=api.requests;
        a.openRandom();h.idle(a);
        check(a.state.feed.size()==20 && a.random() && a.state.feed.stream().allMatch(p->p.stars<85),"roam");
        check(api.terms.get(0).startsWith("stars:") && !api.terms.get(0).contains("python"),"unprofiled roam");
        a.openDaily();h.idle(a);
        check(a.state.feed.equals(daily) && calls==api.requests,"same day stable");
        a.append();h.idle(a);
        check(a.state.feed.size()==10 && calls==api.requests,"daily capped");
        a.home();h.idle(a);
        check(a.current()==original && a.state.cardOffset==18,"restore interest feed");

        Project source=explorer();source.topics.add("compiler");
        source.topics.addAll(Arrays.asList("hacktoberfest","haskell-language","assembly"));
        check(Browse.similar(source).terms.get(0).equals("#compiler"),"use function over language");
        a.state.saved.add(source);
        check(Browse.home().reason(project("other","compiler"),a.state).contains("收藏了 compiler-explorer"),"reason");
        a.search("pythno");h.idle(a);
        check(a.browse.correction.equals("python") && api.terms.contains("python"),"transposition correction");
        check(Browse.search("machin learning",a.state,null).correction.equals("machine-learning"),"partial phrase");
        check(Browse.search("机器学",a.state,null).correction.equals("machine-learning"),"Chinese keyword");
        Project search=a.current();
        a.similar(source);h.idle(a);
        check(!State.contains(a.state.feed,source) && a.current().topics.contains("compiler"),"similarity ranking");
        a.back();h.idle(a);
        check(a.current()==search && a.query.equals("pythno"),"nested search back");
        a.home();h.idle(a);
        a.state.prefetch=false;
        a.summaries.reset("sk-example");
        a.smart("给视频制作离线字幕");
        a.topicWorker.submit(()->{}).get();h.process();h.idle(a);
        check(a.browse.kind==Browse.Kind.SMART && a.browse.terms.size()==2 && api.plans==1 && a.current().description.contains("Offline"),"AI intent & ranking");
        a.append();h.idle(a);
        check(api.plans==1,"no repeat billing per page");
        a.summaries.reset("");
        a.smart("图片识别");a.topicWorker.submit(()->{}).get();h.process();h.idle(a);
        check(api.plans==1 && !a.browse.hint.isEmpty(),"keyless fallback");
        a.home();h.idle(a);
        a.setTheme(2);check(a.dark,"dark");
        a.setTheme(1);h.dark=true;a.refreshTheme();check(!a.dark,"light override");
        a.setTheme(0);check(a.dark,"system");
        a.setTheme(2);
        a.go(App.SETTINGS);
        render(ui,"settings-dark",390,835);
        a.togglePreviews();
        a.close();
        App resume=new App(h,folder,api);
        check(resume.dark && !resume.state.previews && resume.state.daily.size()==10,"durable appearance and picks");
        resume.openDaily();h.idle(resume);
        check(resume.current().name.equals(daily.get(0).name) && api.requests==calls,"cached next launch");
        resume.state.dailyKey="yesterday";
        resume.openDaily();h.idle(resume);
        check(resume.state.feed.size()==10 && resume.state.feed.stream().noneMatch(p->State.contains(daily,p)),"renew daily");
        resume.close();

        List<URI> images=PreviewCache.candidates(source,"![Build](https://img.shields.io/badge/build.svg)\n"+
            "<img alt='preview' src='./docs/screenshot.png'>\n![Demo](https://github.com/user-attachments/assets/ab-123)\n"+
            "![Bad](http://example.org/tracking.gif)\n![icon](./icons/info.png)\n![demo](https://github.com/user/repo/blob/main/live.gif)");
        check(images.size()==3 && images.get(0).toString().endsWith("/HEAD/docs/screenshot.png") &&
                images.get(2).toString().equals("https://raw.githubusercontent.com/user/repo/main/live.gif"),"media parsing and allowlist");
        check(!PreviewCache.trusted(URI.create("https://raw.githubusercontent.com.bad.invalid/path")) &&
                !PreviewCache.trusted(URI.create("https://localhost/private")) && !PreviewCache.dimensions(90000,500,true),"image safety");
        check(PreviewCache.candidates(source,"![效果][video]\n[video]: ./demo.gif").get(0).getPath().endsWith("/demo.gif"),"reference images");
        check(PreviewCache.candidates(source,"![Logo](header.png)\n![ad](job-ad.jpg)\n![演示](screen.png)").size()==1,"filter branding");
        check(PreviewCache.candidates(source,"<img src='docs/wechat-group-qr.jpg' width='280' alt='WeChat QR'>\n![扫码](docs/QRcode.png)").isEmpty(),"skip group QR codes");
        check(Guide.passages("You can download the binary release manually.\n\nYou might want to create an alias, for example:").isEmpty(),"skip setup sentences");
        check(Guide.extract(project("demo","docker"),"A simple terminal UI for both docker and docker-compose.\n- viewing logs for a container\n- restarting/removing/rebuilding containers","",s->"").contains("容器"),"concrete terminal capabilities");
        TestApi reused=new TestApi();
        reused.readme(source);reused.evidence(source);reused.readme(source);
        check(reused.docs==1,"one README per version");
        System.out.println("PASS: daily picks, random, fuzzy, AI intent, related projects, reasons, appearance, media filtering");
    }
}

