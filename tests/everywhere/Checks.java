package everywhere;

import com.google.gson.*;
import java.awt.*;
import java.awt.image.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

public final class Checks {
    static final String LONG_SUMMARY="这个项目用 Python 实现常见算法，适合想把课本上的伪代码变成可运行程序的学习者。你可以按主题查找排序、搜索、图论、动态规划等示例，也可以查看栈、队列、链表等数据结构的具体实现。读者既能单独运行感兴趣的代码，也能把它与自己的解法逐步对照，找出差异。比如学习排序时，可以把同一组含有重复数字的列表分别交给不同的排序函数，检查返回结果，再沿着循环和递归的执行顺序追踪每一步的数据变化。遇到边界情况，还可以改用空列表或已排好序的数据，观察各个实现如何处理特殊输入，理解不同算法各自适合的场景。";
    static final String WITH_EXAMPLE=LONG_SUMMARY.replace("比如学习排序时","\n学习排序时");
    static void check(boolean ok,String reason){ if(!ok)throw new AssertionError(reason); }
    static Project project(String name,String tag){
        Project p=new Project();
        p.name="sample/"+name;p.language="Java";p.description="A public project";p.stars=12030;
        p.forks=883;p.pushed="2026-10-24";p.license="MIT";p.topics.add(tag);
        return p;
    }
    static final String DEEPSEEK="https://api.deepseek.com/chat/completions";
    static AIProvider official(Api api)throws IOException{
        return api.provider(new ModelProfile(ModelProfile.Kind.DEEPSEEK),"sk-example");
    }
    static class Fake extends Api {
        @Override AIProvider provider(ModelProfile profile,String secret)throws IOException{
            return new ChatProvider(profile,secret,(url,key,body,timeout,session)->
                    request(url,"application/json",key,body,timeout));
        }
        @Override String request(String url,String accept,int limit)throws IOException{
            return request(url,accept,null,null,limit);
        }
        int requests,summaryCalls;
        boolean failRewrite;
        String document="Jupiter documents ![badge](https://example.org/logo) example";
        @Override Page channel(String tag,int band,long after,int page)throws IOException{
            if(after>0)return repositories(tag,"",after,page);
            Page result=search(tag,page);
            for(Project p:result.projects){
                p.name+="-b"+band;
                p.stars=band==0?35:band==1?702:band==3?270:14600;
            }
            return result;
        }
        Page search(String topic,int page){
            Page result=new Page();
            requests++;
            String key=topic.isEmpty()?"science":topic;
            for(int i=0;i<40;i++)result.projects.add(project(key+page+"-"+i,key));
            result.more=true;
            return result;
        }
        String request(String url,String type,String key,String body,int max) throws IOException{
            if(url.startsWith(GITHUB+"/repos/")){
                check(key==null,"secret sent to GitHub");
                throw new Problem("limit",403);
            }
            if(url.startsWith("https://raw.githubusercontent.com/")){
                check(key==null,"secret sent to raw host");
                return document;
            }
            check(url.equals(DEEPSEEK) && key.equals("sk-example"),"key routing");
            check(!body.contains(key) && body.contains("Jupiter documents") && !body.contains("example.org"),"payload");
            check(JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("messages").size()==2,"messages");
            check(body.contains("json_object") && body.contains("240至280") && body.contains("example") && body.contains("输入"),"expanded summary request");
            synchronized(this){summaryCalls++;}
            if(body.contains("旧摘要") && failRewrite)throw new Problem("暂时不可用",503);
            JsonObject content=new JsonObject();
            content.addProperty("summary",WITH_EXAMPLE.split("\n")[0]);
            content.addProperty("example","比如，"+WITH_EXAMPLE.split("\n")[1]);
            content.addProperty("intro","这是一个公开项目。");
            return "{\"choices\":[{\"message\":{\"content\":"+State.GSON.toJson(content.toString())+"}}]}";
        }
    }

    static class Context implements Host {
        String copied="";
        final Queue<Runnable> events=new ConcurrentLinkedQueue<>();
        final Queue<Runnable> delayed=new ConcurrentLinkedQueue<>();
        public void post(Runnable job,int ms){if(ms<2000)(ms==0?events:delayed).add(job);}
        public void draw(){}
        public void copy(String url){copied=url;}
        public void open(String url){}
        public void prompt(String title,String hint,boolean secret,Consumer<String> accept){accept.accept("sk-example");}
        public void confirm(String text,Runnable task){task.run();}
        public String seal(String key)throws Exception{return WindowsVault.seal(key);}
        public String unseal(String value)throws Exception{return WindowsVault.unseal(value);}
        void process() {
            Runnable job;
            while((job=events.poll())!=null)job.run();
        }
        void idle(App app)throws Exception{
            for(int i=0;i<4;i++){
                app.feeds.submit(()->{}).get(5,TimeUnit.SECONDS);
                long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
                while(!app.summaries.idle()){
                    process();
                    check(System.nanoTime()<deadline,"queue did not drain");
                    Thread.sleep(2);
                }
                app.documents.submit(()->{}).get(5,TimeUnit.SECONDS);
                app.local.submit(()->{}).get(10,TimeUnit.SECONDS);
                events.addAll(delayed);delayed.clear();
                process();
            }
        }
    }

    static void render(Screen ui, String name,int w,int h)throws IOException{
        BufferedImage img=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=img.createGraphics();
        ui.paint(new AwtInk(g),w,h);
        g.dispose();
        if(name!=null)ImageIO.write(img,"png",new File("build/"+name+".png"));
    }

    static Project explorer(){
        Project p=project("compiler-explorer","c-plus-plus");
        p.name="compiler-explorer/compiler-explorer";
        p.description="Run compilers interactively from your web browser and interact with the assembly";
        p.language="TypeScript";p.license="BSD-2-Clause";p.stars=19000;p.forks=2245;
        p.topics.addAll(Arrays.asList("c","go","haskell","python"));
        return p;
    }
    static void guideChecks()throws Exception{
        Context h=new Context();
        Fake api=new Fake();
        File folder=Files.createTempDirectory(Paths.get("build"),"guides").toFile();
        App app=new App(h,folder,api);
        Project ce=explorer();
        app.state.translations.put(ce.translationId(),"从您的网络浏览器中交互运行编译器并与组件互动。");
        String card=app.display(ce);
        check(card.contains("汇编") && card.contains("\n") && card.contains("x + x") && !card.contains("组件")
                && !app.state.intro(ce).contains("组件"),"compiler example overrides stale translation");
        check(Guide.explain("Cannot convert Markdown to HTML").isEmpty(),"don't invent unsupported features");
        Project p=project("photos","images");
        api.document="# 功能\n这是一款可以查找重复照片的工具，能按内容对比照片。\n\n## 安装\n安装依赖后运行命令。\n"
                +"## 使用示例\n例如，拖入两张内容相同但文件名不同的照片，就能看到它们被分为一组。";
        app.state.feed.add(p);app.end=1;app.launch();h.idle(app);
        String guide=app.display(p);
        check(guide.contains("重复照片") && guide.contains("\n拖入") && !guide.contains("安装") && api.summaryCalls==0,"keyless guide from README");
        check(Guide.extract(p,"## Installation\nRun npm install to get started.\n## Examples\nThe server should reload automatically.",s->"").isEmpty(),"skip installation and filler");
        check(Guide.extract(p,"## Features\nIt walks you through each step and provides a prompt you can paste.","原来的中文简介。",s->"这句话不能单独当作功能说明。").isEmpty(),"no context-free setup lead");
        check(Guide.extract(p,"## Overview\nPhotoKit is a tool for finding duplicate images.\n\n## Usage\nUpload two photos to see if they match.",s->s.startsWith("PhotoKit")?"这是一款查找重复照片的工具。":"上传两张照片，就能看到它们是否相同。").contains("\n上传"),"English usage translation");
        app.close();
        check(State.read(folder).guide(p).equals(guide),"offline cache with example");
        p.pushed="new-push";
        check(State.read(folder).guide(p).isEmpty(),"refresh after project updates");
    }
    static void screenshots()throws Exception{
        App app=new App(new Context(),Files.createTempDirectory(Paths.get("build"),"preview").toFile(),new Fake());
        File live=new File("build/live");
        if(live.isDirectory())app.state.feed.addAll(State.read(live).feed);
        if(app.state.feed.isEmpty())app.state.feed.add(project("test","python"));
        app.end=Math.min(app.state.feed.size(),20);
        Screen screen=new Screen(app);
        try(Translator translator=new Translator(new File("lib/translation"))){
            String output=translator.translate("This tool converts PDF documents to Markdown files.");
            System.out.println("Local EN-ZH: "+output);
            check(Chinese.readable(output),"local translation");
            String branded=translator.translate("Firecrawl is a command line tool that analyzes Python repositories.","firecrawl");
            check(branded.contains("Firecrawl") && Chinese.readable(branded),"preserve repository name");
            for(Project active:app.state.feed.subList(0,Math.min(3,app.end)))
                app.state.saveTranslation(active,translator.translate(active.description,active.title()));
        }
        render(screen,"windows",1120,809);
        render(screen,"mobile-feed",390,825);
        app.state.position=Math.min(2,app.end-1);
        for(int i=0;i<app.end;i++)if(app.state.feed.get(i).name.equals("TheAlgorithms/Python"))app.state.position=i;
        Project p=app.current();
        app.state.firstCard=app.state.position;
        app.state.summaries.put(p.summaryId(),WITH_EXAMPLE);
        render(screen,"summary",1120,809);
        render(screen,"phone",390,825);
        render(screen,"small",320,580);
        render(screen,"compact",800,572);
        app.show(p);
        render(screen,"detail",380,750);
        app.go(App.TAGS);
        render(screen,"tags",1040,699);
        app.go(App.SETTINGS);
        render(screen,"options",1040,699);
        app.state.feed.add(0,explorer());
        app.state.tags.clear();app.state.tags.add("c-plus-plus");
        app.state.position=app.state.firstCard=app.state.cardOffset=0;
        app.go(App.HOME);app.updateBounds();
        render(screen,"guide",1120,809);
        render(screen,"guide-phone",390,825);
        check(!screen.rows(0).example.isEmpty(),"independent example block");
        app.show(app.current());
        render(screen,"guide-detail",390,825);
        app.go(App.HOME);
        ModelProfile profile=new ModelProfile(ModelProfile.Kind.DEEPSEEK);
        profile.protect(app.host,"sk-example");
        app.state.models.add(profile);app.state.defaultModel=profile.id;
        app.models.restore();
        for(int i=0;i<Math.min(app.end,8);i++){
            Project item=app.state.feed.get(i);
            String guide=app.state.guide(item);
            app.state.summaries.putIfAbsent(item.summaryId(),guide.isEmpty()?"这是一个公开项目。":guide);
        }
        render(screen,"prefetch",1120,809);
        render(screen,"prefetch-phone",390,825);
        app.setTheme(2);
        render(screen,"night",1120,809);
        render(screen,"night-phone",390,825);
        app.setTheme(1);
        app.go(App.SETTINGS);
        render(screen,"prefetch-settings",390,825);
        app.close();
    }

    public static void main(String[] args)throws Exception{
        ProviderChecks.run();
        ModelChecks.run();
        guideChecks();
        BatchChecks.run();
        FeatureChecks.run();
        ModeChecks.run();
        UpgradeChecks.run();
        ViewChecks.run();
        Fake api=new Fake();
        State s=new State();
        s.tags.clear();s.tags.add("python");
        HashSet<String> seen=new HashSet<>();
        Set<Integer> mixes=new HashSet<>(),positions=new HashSet<>();
        int small=0;
        for(int i=0;i<12;i++){
            Feed f=new Feed(api,s,false);
            f.random.setSeed(700+i);f.outside=2+f.random.nextInt(6);
            f.load();
            int matches=f.countMatches(f.batch);
            check(f.batch.size()==20 && matches>=13 && matches<=18,"batch range");
            mixes.add(matches);
            for(int j=0;j<f.batch.size();j++){
                if(f.batch.get(j).stars<100)small++;
                if(!f.batch.get(j).matches(s.tags))positions.add(j);
            }
            for(Project p:f.batch)check(seen.add(p.name),"duplicate");
            s.feed.addAll(f.batch);
            s.cursor=f.cursor;
        }
        check(mixes.size()>=3 && positions.size()>10 && small>=20,"varied exploration and small projects");
        System.out.println("12 batches: matched counts "+mixes+", exploration slots "+positions.size()+", <100 stars "+small);
        s.history.add(project("old","test"));
        Feed f=new Feed(api,s,false);
        check(f.score(project("related","test"))>f.score(project("other","off")),"history ranking");
        check(LONG_SUMMARY.length()>230 && api.summarize(s.history.get(0),official(api),null,api.evidence(s.history.get(0))).summary.equals(WITH_EXAMPLE),"full summary with separate example");
        check(Chinese.slug("机器学习").equals("machine-learning") && Chinese.topic("developer-tools").equals("开发工具"),"tag mapping");
        check(!Chinese.readable("This is an English paragraph.") && !Chinese.readable("开源项目。This is an English paragraph."),"foreign text guard");
        check(Chinese.nativeIntro("使用 Python 开发。This tool uses Python.").equals("使用 Python 开发。"),"bilingual text");
        check(Screen.number(15320).equals("1.5万"),"number display");

        File folder=Files.createTempDirectory(Paths.get("build"),"checks").toFile();
        Context h=new Context();
        App app=new App(h,folder,api);
        app.launch();h.idle(app);
        check(app.state.feed.size()==20 && app.state.history.size()==1,"first page");
        check(Chinese.readable(app.display(app.current())) && !app.display(app.current()).contains("A public project"),"no English before configuration");
        app.favorite(app.current());
        app.models.edit(new ModelProfile(ModelProfile.Kind.DEEPSEEK));
        app.models.key();app.models.save();h.idle(app);
        check(!app.models.active().sealed.isEmpty() && app.state.summaries.size()==20 && app.summaryCount()==20,"encryption/batch");
        check(app.state.intro(app.current()).equals("这是一个公开项目。"),"Chinese detail");
        app.focus();h.idle(app);
        check(api.summaryCalls==21 && app.state.history.size()==1,"summary cache, no artificial history");
        String saved=app.current().name;
        Screen ui=new Screen(app);
        render(ui,null,390,842);
        check(ui.rows(0).lines.size()+ui.rows(0).example.size()>9 && !String.join("",ui.rows(0).example).endsWith("…"),"full text in stream");
        app.scrollBy(57);render(ui,null,390,842);
        check(app.state.firstCard==0 && app.state.cardOffset==57,"partial scroll");
        app.scrollBy(ui.step(0)-57+31);render(ui,null,390,842);
        check(app.state.firstCard==1 && app.state.cardOffset==31,"continuous crossing");
        Project second=app.state.feed.get(1);
        float rowBottom=ui.y-31+ui.rows(1).height;
        ui.hit(ui.x+ui.cw-152,rowBottom-33).run();
        check(h.copied.equals(second.url()),"copy scrolled card");
        ui.hit(ui.x+ui.cw-68,rowBottom-33).run();
        check(app.saved(second),"save scrolled card");
        app.favorite(second);
        app.scrollBy(140);render(ui,null,390,842);
        rowBottom-=140;
        check(rowBottom+ui.gap+33<ui.bottom,"next project in viewport");
        ui.hit(ui.x+42,rowBottom+ui.gap+33).run();
        check(app.detail==app.state.feed.get(2),"open next visible card");
        app.back();render(ui,null,390,842);
        check(app.state.firstCard==1 && app.state.cardOffset==171,"restore after detail");
        app.scrollBy(50000);render(ui,null,390,842);
        int anchor=app.state.firstCard,offset=app.state.cardOffset;
        check(app.loading,"loading at tail");
        app.feeds.submit(()->{}).get(5,TimeUnit.SECONDS);h.process();
        render(ui,null,390,842);
        check(app.state.feed.size()==40 && app.state.firstCard==anchor && app.state.cardOffset==offset,"append without jumping");
        int distance=0;
        for(int i=anchor;i<20;i++)distance+=ui.step(i);
        app.scrollBy(distance-offset+41);
        render(ui,null,390,842);
        check(app.state.position==20 && app.start==20,"cross batch");
        h.idle(app);
        check(api.summaryCalls==41 && app.summaryCount()==20,"append prefetch");
        app.close();
        check(!Files.readString(folder.toPath().resolve("everywhere.json")).contains("sk-example"),"secret in state file");
        App again=new App(h,folder,api);
        again.launch();h.idle(again);
        check(again.configured() && again.state.saved.get(0).name.equals(saved),"restart");
        check(again.state.intro(again.state.saved.get(0)).equals("这是一个公开项目。"),"offline translation cache");
        check(again.state.position==20 && again.state.firstCard==20 && again.state.cardOffset==41 && api.summaryCalls==41,"cached resume");
        Project before=again.current();
        String original="这个项目可以帮助你解决一些问题。";
        again.state.summaries.put(before.summaryId(),original);
        api.failRewrite=true;
        again.explainAgain(before);h.idle(again);
        check(api.summaryCalls==42 && again.display(before).equals(original),"keep existing summary on rewrite error");
        api.failRewrite=false;
        again.explainAgain(before);h.idle(again);
        check(api.summaryCalls==43 && again.display(before).equals(WITH_EXAMPLE),"manual rewrite with example");
        again.models.edit(again.models.active());again.models.delete();
        again.go(App.TAGS);again.draft.clear();again.toggleTag("rust");again.applyTags();h.idle(again);
        check(again.state.feed.stream().filter(p->p.topics.contains("rust")).count()>=12 && !again.configured(),"tags and key deletion");
        again.favorite(again.state.saved.get(0));
        again.clearHistory();again.close();
        State stored=State.read(folder);
        check(stored.history.isEmpty() && stored.saved.isEmpty() && stored.sealedKey.isEmpty() && stored.models.isEmpty(),"local cleanup");
        screenshots();
        System.out.println("PASS: ratio, de-duplication, history ranking, README fallback, DeepSeek mock, DPAPI, paging, persistence, rendering");
    }
}
