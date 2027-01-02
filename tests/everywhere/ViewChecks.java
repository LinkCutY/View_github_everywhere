package everywhere;

import java.util.*;
import java.nio.file.*;
import java.io.File;
import com.google.gson.*;
import static everywhere.Checks.*;
import static everywhere.App.*;

final class ViewChecks {
    static void responsive()throws Exception{
        Context host=new Context();
        App a=new App(host,Files.createTempDirectory(Paths.get("build"),"layout").toFile(),new Fake());
        try{
            Screen ui=new Screen(a);
            State s=a.state;
            s.previews=s.prefetch=false;
            a.error="未能读取项目，请检查网络连接后重试。";
            render(ui,"layout-empty",320,540);
            a.error="";
            Project p=explorer();
            s.feed.add(p);
            s.feed.add(project("test","java"));
            a.updateBounds();
            s.options.view=1;
            render(ui,"story-start",390,845);
            check(a.reader.sheets==2,"project description and example on separate pages");
            ui.hit(ui.x+ui.cw-30,ui.bottom-120).run();
            check(host.copied.equals(p.url()) && a.page==HOME,"portrait copy on right rail");
            host.copied="";
            ui.hit(ui.x+ui.cw-30,ui.bottom-339).run();
            check(a.saved(p) && a.page==HOME,"portrait bookmark on right rail");
            a.favorite(p);
            a.toast="";
            s.previews=true;
            java.awt.image.BufferedImage sample=new java.awt.image.BufferedImage(640,360,java.awt.image.BufferedImage.TYPE_INT_RGB);
            PreviewCache.Picture picture=new PreviewCache.Picture(640,360,sample,false);
            a.previews.remember(p.version(),picture);
            render(ui,null,390,845);
            ui.hit(170,240).run();
            check(a.zoom==picture && a.reader.sheets==2,"inline preview opens without changing pagination");
            a.back();
            s.options.font=3;
            render(ui,"layout-landscape",640,310);
            check(ui.landscape && a.reader.sheets>1,"compact reader paginates large text");
            s.sheet=a.reader.sheets-1;
            render(ui,null,640,310);
            ui.hit(320,150).run();
            check(a.zoom==picture,"compact preview has a separate page");
            a.back();s.sheet=0;
            render(ui,null,640,310);
            ui.hit(ui.x+ui.cw-139,ui.bottom-33).run();
            check(host.copied.equals(p.url()),"compact copy");
            ui.hit(ui.x+ui.cw-96,ui.bottom-33).run();
            check(a.saved(p) && a.page==HOME,"compact bookmark");
            a.toast="";
            ui.hit(22,26).run();
            check(a.reader.menu,"landscape menu");
            render(ui,null,640,310);
            check(a.back(),"close landscape menu");
            a.reader.select(2);
            render(ui,"layout-grid",320,568);
            Screen.Hit tile=ui.cards.get(p);
            ui.hit(tile.x+tile.w-20,tile.y+22).run();
            check(!a.saved(p) && a.page==HOME,"bookmark takes priority over opening tile");
            a.favorite(p);
            a.go(SAVED);
            render(ui,null,320,568);
            ui.hit(ui.x+ui.cw/12,ui.y+35).run();
            check(a.page==FOLDERS,"folder toolbar");
            a.back();
            render(ui,null,1200,780);
            ui.hit(ui.x+ui.cw*3.5f/6,ui.y+25).run();
            check(a.page==CLOUD,"desktop library toolbar");
            a.go(SETTINGS);
            render(ui,null,320,568);
            ui.hit(ui.x+ui.cw-45,ui.y+124).run();
            check(a.dark,"theme selection");
        }finally{a.close();}
    }

    static void run()throws Exception{
        responsive();
        Context h=new Context();
        File dir=Files.createTempDirectory(Paths.get("build"),"view").toFile();
        App a=new App(h,dir,new Fake());
        State s=a.state;
        try{
            Screen ui=new Screen(a);
            s.prefetch=false;s.previews=false;
            String[] names={"compiler-explorer","LocalSend","pandas","Obsidian-Importer","WezTerm","DrawDB","ripgrep","yt-dlp","FFmpeg","Joplin"};
            String[] owners={"compiler-explorer","localsend","pandas-dev","obsidianmd","wezterm","drawdb-io","BurntSushi","yt-dlp","FFmpeg","laurent22"};
            String[] languages={"TypeScript","Dart","Python","TypeScript","Rust","JavaScript","Rust","Python","C","TypeScript"};
            String[] sentences={"对照源码和汇编，观察编译器如何处理代码。","在同一网络内传输文件。","用 Python 分析表格数据。","将其他笔记应用的内容导入本地知识库。","支持多窗口的跨平台终端。","可视化设计数据库表和关系。","从项目目录中快速查找文本。","通过命令行下载视频。","转换视频和音频格式。","在多个设备上整理笔记。"};
            for(int i=0;i<20;i++){
                Project p=project(names[i%10],"python");
                p.name=(i<10?owners[i]:"owner"+i)+"/"+p.title();
                p.language=languages[i%10];p.stars=(i*8243+19000)%43000;p.forks=260+15*i;
                p.description=sentences[i%10];s.feed.add(p);
            }
            a.updateBounds();
            Project p=s.feed.get(1);p.name="TheAlgorithms/Python";p.language="Python";s.summaries.put(p.summaryId(),WITH_EXAMPLE);
            ReaderMode r=a.reader;
            s.options.view=2;
            a.dark=true;
            render(ui,"grid-start",390,845);
            Screen.Hit first=ui.cards.get(s.feed.get(0)),second=ui.cards.get(p),third=ui.cards.get(s.feed.get(2));
            check(first.x<second.x && first.y==second.y && first.h<second.h,"two staggered columns");
            check(third.x==first.x && third.y<second.y+second.h,"next project fills shorter column");
            render(ui,"grid-desktop",1260,900);
            s.options.view=0;
            a.dark=false;
            render(ui,null,390,845);
            ui.hit(22,26).run();
            check(r.menu,"menu");
            render(ui,"menu22",390,845);
            ui.hit(ui.x+ui.cw/2,ui.y+74).run();
            check(r.single(),"single mode");
            render(ui,"single22",390,845);
            check(r.sheets==1,"short text needs no extra pages");
            ui.views.start(200,510);ui.views.move(202,348);ui.views.move(210,271);
            check(ui.views.release(212,250,false)&&a.current()==p,"one gesture one project");
            render(ui,null,390,845);a.go(SETTINGS);a.go(HOME);
            ui.views.start(210,396);render(ui,"story22",390,845);
            check(r.sheets>1,"text pagination");
            int pages=r.sheets;
            ui.views.start(280,412);ui.views.move(110,430);
            ui.views.release(70,431,false);ui.views.start(200,513);
            check(s.sheet==1 && a.current()==p,"horizontal turn");
            render(ui,"next22",390,845);
            while(r.turn(1,true)){}
            check(s.sheet==pages-1 && a.current()==p,"stay on last text sheet");
            a.toast="";
            a.show(p);a.back();check(s.sheet==pages-1,"retain sheet on back");
            r.turn(1,false);check(s.position==2&&s.sheet==0,"reset text page for next project");
            a.extra.reading(0,3);
            render(ui,"tiny22",320,580);
            a.extra.reading(0,1);
            r.select(2);
            render(ui,"tiles22",390,845);
            check(ui.cards.size()>=6 && s.position==2,"multi-card grid");
            ui.hit(ui.x+48,ui.y+65).run();check(a.page==DETAIL && a.detail==s.feed.get(2),"tap tile");
            a.back();
            a.scrollBy(335);
            render(ui,null,390,845);
            check(s.firstCard>2,"grid scroll");
            Project current=a.current();r.select(0);
            render(ui,null,390,845);
            check(a.current()==current,"preserve current across views");
            r.select(2);a.setTheme(2);
            render(ui,"tiles22desk",1140,832);
            render(ui,"tiles22night",390,845);
            a.scrollBy(25000);render(ui,null,390,845);
            check(a.loading,"grid append");
            h.idle(a);check(s.feed.size()==40,"grid pagination");
            r.select(1);a.reading(36);r.turn(1,false);
            check(a.loading,"prefetch before last project");
            h.idle(a);check(s.position==37&&s.feed.size()==60,"prefetch preserves position");
            a.go(SETTINGS);a.extra.preferences();
            render(ui,"prefs22",390,845);
            a.scroll=a.maxScroll;render(ui,"reading22",390,845);
            String field="{\"score\":8,\"reason\":\"附有可复现的运行示例。\"}";
            JsonObject json=JsonParser.parseString("{\"use\":"+field+",\"ease\":"+field+",\"docs\":"+field+",\"risk\":\"先确认兼容性。\"}").getAsJsonObject();
            Review out=Review.from(Review.checked(json,false),p,p.timestamp()+1);
            check(out.points[2]==-1&&out.total==87,"missing evidence excluded");
            json.getAsJsonObject("ease").add("score",JsonNull.INSTANCE);
            out=Review.from(Review.checked(json,false),p,p.timestamp()+1);
            check(out.total==-1,"insufficient data");
            json.getAsJsonObject("use").addProperty("score",11);
            boolean invalid=false;
            try{Review.checked(json,true);}catch(java.io.IOException ex){invalid=true;}
            check(invalid,"invalid score rejected");
            check(Review.from("原有文字评价。",p,0)==null,"legacy report");
            check(s.options.view==1,"reading preferences");
        }finally{a.close();}
        check(State.read(dir).options.view==1,"saved layout");
        System.out.println("PASS: view switching, touch navigation, content pagination, grid loading, score validation");
    }
}
