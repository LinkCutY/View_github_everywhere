package everywhere;

import java.util.*;
import static everywhere.App.*;

final class Screen {
    static final int WHITE=0xffffffff,LIGHT_BG=0xfff6f6f8,DARK_BG=0xff121216,DARK_PANEL=0xff1b1b20;
    int BG,TEXT,BODY,SOFT,FAINT,EDGE,PURPLE,TINT,RED,PANEL,ACCENT,HOVER;
    void palette(){
        boolean dark=a.dark;
        BG=dark?DARK_BG:LIGHT_BG;
        PANEL=dark?DARK_PANEL:WHITE;
        TEXT=dark?0xfffafafc:0xff19191f;
        BODY=dark?0xffe8e8ee:0xff303039;
        SOFT=dark?0xffb6b6c0:0xff61616e;
        FAINT=dark?0xff9999a6:0xff747481;
        EDGE=dark?0xff303036:0xffe7e7eb;
        PURPLE=dark?0xffb5a9ff:0xff5941ce;
        ACCENT=dark?0xff8068ed:0xff6246df;
        TINT=dark?0xff302d43:0xfff1efff;
        HOVER=dark?0xff413961:0xffe6e2ff;
        RED=dark?0xffff8795:0xffc2384f;
    }
    static final String[] NAMES={"为你推荐","我的收藏","浏览历史","设置","兴趣标签","项目详情","收藏词云","反馈管理","更新时间","推荐与阅读","收藏夹","整理收藏","自动分类","收藏关系图谱","潜力股榜单","推荐反馈"};
    static final String[] ICONS={"home","saved","history","settings"};
    final App a;
    final FeedViews views;
    Ink d;
    boolean phone, tight, landscape;
    float w,h,x,y,cw,bottom,nav,hoverX=-1,hoverY=-1;
    float scrollStart,scrollEnd;
    final ArrayList<Hit> hits = new ArrayList<>();
    static class Hit {
        float x,y,w,h;
        Runnable task;
        Hit(float x,float y,float w,float h,Runnable task){ this.x=x;this.y=y;this.w=w;this.h=h;this.task=task; }
        boolean at(float px,float py){return px>=x && py>=y && px<x+w && py<y+h;}
    }
    final Map<Project,Hit> cards=new LinkedHashMap<>();
    final List<Hit> sliders=new ArrayList<>();
    private int slider=-1;
    private float downX,downY;
    private boolean adjusting;
    void beginSlide(float px,float py){
        slider=-1;adjusting=false;
        if(a.page!=PREFS || py<y || py>=bottom)return;
        for(int i=0;i<sliders.size();i++)if(sliders.get(i).at(px,py)){
            slider=i;downX=px;downY=py;break;
        }
    }
    boolean slide(float px,float py){
        if(a.page!=PREFS || slider<0 || slider>=sliders.size())return false;
        if(!adjusting){
            if(Math.abs(py-downY)>Math.abs(px-downX)){slider=-1;return false;}
            if(Math.abs(px-downX)<4)return false;
            adjusting=true;
        }
        Hit track=sliders.get(slider);
        int steps=slider==4?8:20;
        a.extra.parameter(slider,5*Math.round((px-track.x)*steps/track.w));
        return true;
    }
    void feedbackAt(float px,float py){
        if(a.zoom!=null || a.reader.menu || a.page!=HOME || py<y || py>=bottom)return;
        for(Map.Entry<Project,Hit> entry:cards.entrySet())if(entry.getValue().at(px,py)){
            a.extra.pick(entry.getKey(),FEEDBACK);return;
        }
    }
    Screen(App app){ a=app;views=new FeedViews(this); }
    Runnable hit(float px,float py) {
        for(int i=hits.size()-1;i>=0;i--) if(hits.get(i).at(px,py))return hits.get(i).task;
        return null;
    }
    boolean area(float left,float top,float width,float height,Runnable action){
        float y0=Math.max(scrollStart,top), y1=Math.min(scrollEnd,top+height);
        if(y1<=y0 || width<=0)return false;
        Hit t=new Hit(left,y0,width,y1-y0,action);
        hits.add(t);
        return !phone && t.at(hoverX,hoverY);
    }
    void paint(Ink ink,float width,float height){
        d=ink; w=width;h=height;palette();
        cards.clear();sliders.clear();hits.clear();scrollStart=0;scrollEnd=h;
        landscape=h<480 && w>=500;
        phone=w<780 || landscape;
        tight=phone?h<690:h<680;
        boolean home=a.page==HOME,quiet=home && a.extra.immersive;
        boolean grid=home && a.state.options.view==2;
        boolean story=home && a.state.options.view==1 && a.current()!=null;
        nav=phone||quiet?0:Math.min(236,Math.max(192,w*.195f));
        float gutter=phone?(home?grid?4:0:17):Math.min(40,w*.032f);
        cw=Math.min(phone?(home?w:680):grid?1120:800,w-nav-gutter*2);
        x=nav+(w-nav-cw)/2;
        bottom=quiet?h:phone?h-(landscape?44:52):h-(home?0:22);
        y=phone?56:(tight?62:76);
        d.box(0,0,w,h,0,PANEL);
        if(a.zoom!=null){expanded();return;}
        if(!quiet){
            if(phone)bar(story);else sidebar();
        }
        if(home) {
            y=quiet?42:phone?52:tight?106:120;
            if(a.current()==null)emptyFeed();
            else if(a.state.options.view==0)feed();
            else views.render();
            if(quiet){
                int color=story && phone?WHITE:SOFT;
                if(a.current()!=null)d.text((a.state.position+1)+" / "+a.state.feed.size(),x+16,27,14,false,color);
                area(x+cw-85,0,85,42,a.extra::immersion);
                d.right("退出",x+cw-15,27,14,false,color);
                d.icon("expand",x+cw-65,13,18,color);
            }else if(phone)mobileHeader(story);
            else desktopHeader();
            if(a.reader.menu)views.menu();
        } else {
            header();
            scrollStart=y;scrollEnd=bottom-(a.page==TAGS?66:0);
            d.save();d.clip(x-8,y,cw+16,scrollEnd-y,0);
            float content;
            switch(a.page) {
                case TAGS: content=tags();break;
                case SETTINGS: content=settings();break;
                case MODELS: content=new AISettingsPanel(this).paint();break;
                case DETAIL: content=detail();break;
                case CLOUD: content=cloud();break;
                case HIDDEN: content=hidden();break;
                case DATES: content=dates();break;
                case SAVED: case HISTORY:content=library();break;
                default:content=new FeaturePages(this).render();
            }
            d.restore();
            a.maxScroll=Math.max(0,(int)Math.ceil(content+a.scroll-scrollEnd+4));
            if(a.scroll>a.maxScroll){ a.scroll=a.maxScroll; a.host.draw(); }
            if(a.maxScroll>0) {
                float sh=(scrollEnd-y)*(scrollEnd-y)/(a.maxScroll+scrollEnd-y);
                d.box(x+cw+5,y+(scrollEnd-y-sh)*a.scroll/a.maxScroll,3,sh,1.5f,a.dark?EDGE:0xffc6c9de);
            }
            scrollStart=0;scrollEnd=h;
            if(a.page==TAGS) button(x,bottom-52,cw,48,"保存兴趣  ("+a.draft.size()+")","check",true,a::applyTags);
        }
        if(!a.toast.isEmpty()){
            float sz=phone?13:14;
            String msg=d.fit(a.toast,cw-20,sz,false);
            float tw=d.width(msg,sz,false)+32, tx=x+(cw-tw)/2,ty=bottom-60;
            d.box(tx,ty,tw,42,6,0xf224242d);
            d.mid(msg,tx+tw/2,ty+26,sz,false,WHITE);
        }
    }

    int activeTab(){
        int page=a.page==FEEDBACK||a.page==PICK?a.extra.returnPage:a.page;
        if(page==DETAIL)page=a.parent;
        if(page==CLOUD || page>=FOLDERS && page<=GRAPH)return SAVED;
        if(page==TAGS||page==PREFS||page==HIDDEN||page==MODELS)return SETTINGS;
        return page==RISING||page==DATES?HOME:page;
    }

    void sidebar(){
        d.box(0,0,nav,h,0,PANEL);
        d.box(nav-1,0,1,h,0,EDGE);
        d.logo(22,23,40);
        d.text("GitHub",74,39,17,true,TEXT);
        d.text("Everywhere",74,59,16,true,PURPLE);
        float start=tight?81:96;
        for(int i=0;i<4;i++){
            int tab=i;
            float by=i==SETTINGS?h-65:start+i*53;
            boolean selected=activeTab()==i;
            boolean over=area(14,by,nav-28,45,()->a.go(tab));
            if(over)d.box(0,by,nav-1,45,0,BG);
            if(selected)d.box(0,by+9,3,27,0,ACCENT);
            int color=selected?PURPLE:SOFT;
            d.icon(ICONS[i],29,by+12,21,color);
            d.text(i==HOME?"发现项目":NAMES[i],63,by+28,15,selected,selected?color:BODY);
            int count=i==SAVED?a.state.saved.size():i==HISTORY?a.state.history.size():0;
            if(count>0){
                String label=count>999?"999+":String.valueOf(count);
                d.right(label,nav-24,by+28,13,false,SOFT);
            }
        }
        float rule=start+173,limit=h-160;
        d.box(23,rule,nav-46,1,0,EDGE);
        if(rule+58<limit){
            d.text("兴趣标签",26,rule+36,13,true,SOFT);
            smallIcon(nav-54,rule+11,36,"edit",()->a.go(TAGS));
            float ty=rule+51;
            for(String t:a.state.tags){
                if(ty+36>limit)break;
                boolean over=area(22,ty,nav-44,36,()->a.go(TAGS));
                d.text("#",30,ty+23,16,false,FAINT);
                d.text(d.fit(a.state.topic(t),nav-72,14,false),52,ty+23,14,false,over?PURPLE:BODY);
                ty+=36;
            }
            if(ty+36<limit){
                area(21,ty,118,36,()->a.go(TAGS));
                d.icon("plus",26,ty+9,18,PURPLE);
                d.text("管理标签",52,ty+23,14,false,PURPLE);
            }
        }
        boolean active=a.summaries.enabled();
        ModelProfile model=a.models.active();
        boolean over=area(15,h-146,nav-30,66,()->a.go(MODELS));
        d.box(23,h-146,nav-46,1,0,EDGE);
        d.icon("ai",28,h-124,23,PURPLE);
        String service=model==null?"AI 模型":model.kind.title;
        String status=model==null?"管理模型":active?model.model:"已暂停";
        d.text(d.fit(service,nav-106,15,true),63,h-118,15,true,over?PURPLE:TEXT);
        d.text(d.fit(status,nav-106,13,false),63,h-97,13,false,SOFT);
        d.icon("right",nav-42,h-121,16,FAINT);
    }

    void bar(boolean story){
        float center=(bottom+h)/2;
        if(story)d.box(0,bottom,w,h-bottom,0,DARK_BG);
        else d.box(0,bottom,w,1,0,EDGE);
        String[] labels={"发现","收藏","历史","设置"};
        for(int i=0;i<4;i++){
            int tab=i;
            boolean active=activeTab()==i;
            area(w*i/4,bottom,w/4,h-bottom,()->a.go(tab));
            int color=story?(active?WHITE:0xffaaaab4):(active?TEXT:SOFT);
            d.mid(labels[i],w*(i+.5f)/4,center+6,16,active,color);
        }
    }

    void viewMenu(){
        a.reader.menu=true;
        a.host.draw();
    }

    String progress(){
        return a.current()==null?"":(a.state.position-a.start+1)+" / "+(a.end-a.start);
    }

    void mobileHeader(boolean story){
        int normal=story?WHITE:TEXT;
        float cy=y/2;
        boolean result=a.browse.kind==Browse.Kind.SEARCH || a.browse.kind==Browse.Kind.SMART || a.browse.kind==Browse.Kind.SIMILAR;
        boolean back=!a.query.isEmpty();
        float left=0;
        if(back){
            area(0,0,42,y,a::back);
            d.icon("back",11,cy-11,22,normal);
            left+=40;
        }
        area(left,0,46,y,this::viewMenu);
        d.icon(ReaderMode.ICONS[a.state.options.view],left+13,cy-10.5f,21,normal);
        if(a.state.after>0)d.dot(left+36,cy-10,3.5f,story?0xfff4ce63:ACCENT);
        left+=46;
        boolean smart=a.browse.kind==Browse.Kind.SMART;
        area(w-46,0,46,y,smart?a::promptSmart:a::promptSearch);
        d.icon("search",w-36,cy-12,24,normal);
        boolean ai=w-left>302 || result;
        float end=w-(ai?88:46);
        if(ai){
            area(end,0,42,y,a::promptSmart);
            d.icon("ai",end+11,cy-10,20,story?WHITE:PURPLE);
        }
        if(result){
            area(left,0,end-left,y,smart?a::promptSmart:a::promptSearch);
            d.mid(d.fit(a.query,end-left-10,16,true),(left+end)/2,cy+6,16,true,normal);
        }else channels(left,cy,end-left,story);
    }

    void desktopHeader(){
        float cy=tight?30:37,left=x,right=x+cw;
        if(!a.query.isEmpty()){smallIcon(left-8,cy-21,42,"back",a::back);left+=40;}
        smallIcon(right-36,cy-20,40,"expand",a.extra::immersion);
        right-=45;
        boolean expanded=cw>610;
        float vw=expanded?94:42;
        boolean hover=area(right-vw,cy-22,vw,44,this::viewMenu);
        d.icon(ReaderMode.ICONS[a.state.options.view],right-vw+11,cy-10,20,hover?PURPLE:TEXT);
        if(expanded){
            d.text(ReaderMode.NAMES[a.state.options.view],right-vw+39,cy+5,14,false,TEXT);
            d.icon("down",right-21,cy-7,14,SOFT);
        }
        right-=vw+6;
        boolean active=a.state.after>0;
        float fw=expanded?(active?140:108):44;
        boolean filter=area(right-fw,cy-22,fw,44,()->a.go(DATES));
        int c=active||filter?PURPLE:BODY;
        d.icon("calendar",right-fw+12,cy-10,20,c);
        if(expanded)d.text(active?Updates.local(a.state.after).substring(0,10)+" 后":"更新时间",right-fw+39,cy+5,14,false,c);
        right-=fw+6;
        area(right-94,cy-22,94,44,a::promptSmart);
        d.icon("ai",right-84,cy-10,20,PURPLE);
        d.text("AI 搜索",right-57,cy+5,14,true,PURPLE);
        right-=100;
        boolean smart=a.browse.kind==Browse.Kind.SMART;
        boolean over=area(left,cy-22,right-left,44,smart?a::promptSmart:a::promptSearch);
        d.box(left,cy-20,right-left,40,4,BG);
        d.icon("search",left+12,cy-10,20,over?PURPLE:SOFT);
        boolean query=!a.query.isEmpty() && !a.random() && !a.daily();
        String placeholder=right-left<320?"搜索项目":"搜索项目、作者或 #话题";
        boolean shortcut=!smart && right-left>330;
        d.text(d.fit(query?a.query:placeholder,right-left-(shortcut?104:48),15,false),left+41,cy+6,15,false,query?TEXT:SOFT);
        if(shortcut)d.right("Ctrl + F",right-14,cy+5,13,false,FAINT);
        float line=y-27;
        right=x+cw;
        if(!a.daily()){
            boolean refresh=area(right-88,line-22,88,44,()->a.load(false));
            d.icon("refresh",right-75,line-9,18,refresh?PURPLE:SOFT);
            d.right(a.loading?"加载中":"换一批",right-5,line+5,14,false,refresh?PURPLE:BODY);
            right-=96;
        }
        d.right(progress(),right,line+5,14,false,SOFT);
        right-=68;
        if(a.state.prefetch && a.summaries.enabled() && a.current()!=null && right-x>500){
            d.right("摘要 "+a.summaryCount()+"/"+(a.end-a.start),right,line+5,13,false,PURPLE);
            right-=94;
        }
        channels(x-12,line,Math.min(right-x+12,398),false);
    }

    void channels(float left,float cy,float width,boolean story){
        String[] labels=phone || width<340?new String[]{"推荐","精选","潜力榜","漫游"}:
                new String[]{"推荐","每日精选","潜力榜","随机漫游"};
        float size=phone?(width<228?15:16):17;
        float free=width;
        for(String label:labels)free-=d.width(label,size,true);
        for(int i=0;i<labels.length;i++){
            boolean active=i==0?a.browse.kind==Browse.Kind.HOME:i==1?a.daily():i==3 && a.random();
            float cell=d.width(labels[i],size,true)+free/4;
            Runnable action=i==0?a::home:i==1?a::openDaily:i==2?()->a.extra.openBoard(a.extra.period,false):a::openRandom;
            boolean hover=area(left,cy-23,cell,46,action);
            int color=story?(active?WHITE:0xffd4d3dc):active?TEXT:hover?PURPLE:SOFT;
            d.mid(labels[i],left+cell/2,cy+6,size,active,color);
            if(active)d.box(left+cell/2-13,cy+17,26,3,0,story?WHITE:ACCENT);
            left+=cell;
        }
    }

    void header(){
        float mid=y/2,tx=x;
        if(a.page>=TAGS){
            smallIcon(tx-7,mid-21,42,"back",a::back);tx+=40;
        }
        d.text(a.page==MODELS?a.models.title():NAMES[a.page],tx,mid+(phone?7:9),phone?20:25,true,TEXT);
        if(a.page==RISING)smallIcon(x+cw-39,mid-20,38,"refresh",()->a.extra.openBoard(a.extra.period,true));
        if(a.page==GRAPH)smallIcon(x+cw-39,mid-20,38,"search",a.extra::chooseCenter);
        if(a.page==PREFS)button(x+cw-91,mid-17,91,34,"立即推荐","",true,a.extra::reroll);
        if(a.page==DETAIL)button(x+cw-96,mid-18,96,36,"找相似","search",false,()->a.similar(a.detail));
        if(a.page==HISTORY && !a.state.history.isEmpty()){
            boolean over=area(x+cw-96,mid-20,96,40,a::clearHistory);
            d.right("清空历史",x+cw-5,mid+5,14,false,over?RED:SOFT);
        }
        if(a.page==TAGS){
            area(x+cw-78,mid-20,78,40,()->{a.draft.clear();a.host.draw();});
            d.right("清空选择",x+cw-5,mid+5,14,false,PURPLE);
        }
    }

    void smallIcon(float left,float top,float size,String icon,Runnable action) {
        boolean over=area(left,top,size,size,action);
        if(over)d.box(left,top,size,size,10,TINT);
        d.icon(icon,left+size*.22f,top+size*.22f,size*.56f,over?PURPLE:SOFT);
    }

    void button(float left,float top,float width,float height,String text,String icon,boolean primary,Runnable action) {
        boolean over=area(left,top,width,height,action);
        int c=primary?WHITE:over?PURPLE:BODY;
        if(primary)d.box(left,top,width,height,4,over?0xff5237cd:ACCENT);
        else if(over)d.box(left,top,width,height,3,TINT);
        float sz=phone?14:15;
        float extra=icon.isEmpty()?0:text.isEmpty()?19:25;
        while(sz>12 && d.width(text,sz,true)+extra>width-12)sz--;
        String label=d.fit(text,width-extra-8,sz,true);
        float xx=left+(width-d.width(label,sz,true)-extra)/2;
        if(!icon.isEmpty())d.icon(icon,xx,top+(height-19)/2,19,primary?WHITE:PURPLE);
        if(!label.isEmpty())d.text(label,xx+extra,top+height/2+sz*.35f,sz,true,c);
    }

    void emptyFeed(){
        float cx=x+cw/2,cy=(bottom+y)/2;
        boolean failed=!a.loading && !a.error.isEmpty();
        String title=a.planning?"正在分析需求":a.loading?"正在从 GitHub 挑选项目":failed?"暂时无法加载项目":"发现更多开源项目";
        String hint=failed?a.error:a.loading?"首次加载可能需要几秒钟":"按兴趣浏览 GitHub 上的公开仓库";
        float free=bottom-y;
        boolean compact=free<285;
        int limit=Math.max(1,Math.min(4,(int)((free-110)/22)));
        List<String> lines=d.wrap(hint,Math.min(cw-40,420),14,limit);
        float height=(compact?47:130)+lines.size()*22+(a.loading?0:62);
        float top=cy-height/2;
        if(!compact){
            if(failed){
                d.dot(cx,top+47,23,TINT);
                d.icon("refresh",cx-12,top+35,24,PURPLE);
            }else d.logo(cx-22,top+25,44);
        }
        float titleY=top+(compact?23:100);
        d.mid(title,cx,titleY,phone?16:18,true,TEXT);
        float line=titleY+27;
        for(String part:lines){d.mid(part,cx,line,14,false,SOFT);line+=22;}
        if(!a.loading)button(cx-76,line+2,152,42,"重新加载","refresh",true,()->a.load(false));
    }

    // Layout follows the first visible repository, not an absolute height for all loaded
    // pages. New translations above the viewport therefore cannot move the current card.
    static class CardRows {
        String text;
        float width;
        List<String> lines;
        List<String> example=Collections.emptyList();
        boolean hasTopics;
        int paragraph, height, media, metadata;
    }
    List<String> exampleLines(String message,float width){
        int split=message.indexOf('\n');
        return split<0?Collections.emptyList():d.wrap(message.substring(split+1).trim(),width-14,exampleFont(),60);
    }
    int exampleFont(){return (phone?14:15)+a.state.options.textDelta();}
    int exampleLine(){return (phone?22:24)+a.state.options.textDelta();}
    int exampleHeight(List<String> lines){
        return lines.isEmpty()?0:20+lines.size()*exampleLine();
    }
    void example(float left,float top,List<String> lines){
        if(lines.isEmpty())return;
        d.box(left,top+3,2,lines.size()*exampleLine()-1,0,PURPLE);
        for(int i=0;i<lines.size();i++)
            d.text(lines.get(i),left+14,top+exampleFont()+4+i*exampleLine(),exampleFont(),false,SOFT);
    }
    final Map<Project,CardRows> measured=new WeakHashMap<>();
    int hero, gap, pad, line, bodyStart, footer, font;
    void cardMetrics(){
        int density=a.state.options.density-1,delta=a.state.options.textDelta();
        int size=(phone && w<360?15:16)+delta;
        int width=(phone?17:26)+density*3;
        if(size!=font || pad!=width)measured.clear();
        hero=(phone?128:146)+density*26;
        gap=(phone?7:14)+density*6;
        pad=width;
        line=(phone?25:27)+delta+density*2;
        font=size;
        footer=(phone?67:72)+density*9;
        bodyStart=hero+(phone?87:96)+delta;
    }

    boolean hasTags(Project p){
        for(String t:p.topics)
            if(Chinese.known(t)||a.state.translatedTags.containsKey(t)||a.state.tags.contains(t))return true;
        return false;
    }

    CardRows rows(int index){
        Project p=a.state.feed.get(index);
        String text=a.display(p);
        float width=cw-pad*2;
        CardRows row=measured.get(p);
        boolean tags=hasTags(p);
        int media=mediaHeight(p,width);
        if(row!=null && width==row.width && text.equals(row.text) && tags==row.hasTopics && row.media==media)return row;
        row=new CardRows();
        row.media=media;
        row.text=text;
        row.width=width;
        row.hasTopics=tags;
        row.example=exampleLines(text,width);
        if(!row.example.isEmpty())text=text.substring(0,text.indexOf('\n'));
        if(a.state.summary(p)!=null && text.length()>155){
            int split=0;
            for(int i=text.length()/4;i<text.length()*3/4;i++){
                if(text.charAt(i)=='。' && (split==0 || Math.abs(i-text.length()/2)<Math.abs(split-text.length()/2)))split=i+1;
            }
            if(split>0){
                row.lines=d.wrap(text.substring(0,split),width,font,100);
                row.paragraph=row.lines.size();
                row.lines.addAll(d.wrap(text.substring(split).trim(),width,font,100));
            }
        }
        if(row.lines==null)row.lines=d.wrap(text,width,font,100);
        row.metadata=tags && width<620?68:34;
        row.height=bodyStart+media+(row.lines.size()-1)*line+(row.paragraph>0?8:0)
                +18+exampleHeight(row.example)+row.metadata+footer;
        measured.put(p,row);
        return row;
    }

    int step(int index){return rows(index).height+gap;}

    void feed(){
        cardMetrics();
        State state=a.state;
        int count=state.feed.size();
        int first=Math.min(count-1,Math.max(0,state.firstCard)),offset=state.cardOffset;
        int view=(int)(bottom-y);
        while(first>0 && offset<0)offset+=step(--first);
        offset=Math.max(0,offset);
        while(first<count-1 && offset>=step(first))offset-=step(first++);

        // Measure just enough cards to cover the viewport plus the next loading threshold.
        int filled=-offset, after=first;
        while(after<count && filled<view+168)filled+=step(after++);
        boolean atEnd=after==count && filled<=view+144;
        int tail=54;
        if(after==count && filled+tail<view){
            offset-=view-filled-tail;
            while(first>0 && offset<0)offset+=step(--first);
            offset=Math.max(offset,0);
        }
        boolean changed=state.firstCard!=first;
        state.firstCard=first;
        state.cardOffset=offset;
        int reading=first;
        int remaining=rows(first).height-offset;
        if(first+1<count && remaining<Math.min(200,view*.34f))reading++;
        if(first+2==count && remaining+gap+rows(count-1).height<=view)reading=count-1;
        a.reading(reading);
        if(changed)a.translateVisible();
        if(a.requestMore && atEnd && !a.loading && a.error.isEmpty())a.append();
        a.requestMore=false;

        scrollStart=y;scrollEnd=bottom;
        d.save();d.clip(x-8,y,cw+16,bottom-y,0);
        float top=y-offset;
        int index=first;
        for(;index<count && top<bottom;index++){
            CardRows row=rows(index);
            if(top+row.height>y)card(state.feed.get(index),index,top,row);
            top+=row.height+gap;
        }
        if(index==count && top<bottom){
            String hint=a.daily()?"今日精选已看完，明天再来":a.loading?"正在加载更多项目…":a.error.isEmpty()?"继续加载更多项目":a.error+" · 点击重试";
            d.mid(d.fit(hint,cw-12,13,false),x+cw/2,top+21,13,false,a.loading?SOFT:PURPLE);
            if(!a.loading && !a.daily())area(x,top-6,cw,48,a::append);
        }
        d.restore();
        scrollStart=0;scrollEnd=h;
        if(!phone){
            float barH=Math.min(view,Math.max(32,(bottom-y)*view/(count*410f+54)));
            float ratio=(first+offset/(float)step(first))/Math.max(1,count-view/410f);
            if(barH<view)d.box(x+cw+16,y+(bottom-y-barH)*Math.min(1,ratio),4,barH,2,a.dark?EDGE:0xffc9cce2);
        }
    }

    void card(Project p,int index,float top,CardRows row){
        cards.put(p,new Hit(x,top,cw,row.height,null));
        float left=x+pad, inner=cw-2*pad;
        d.save();d.clip(x,top,cw,row.height,0);
        if(top+hero>y){
            Sky.draw(d,x,top,cw,hero,p.name.hashCode(),index);
            float reasonY=top+(phone?25:30);
            String label=a.browse.kind==Browse.Kind.HOME && a.extra.resurfaced.contains(p)?"重温看过的项目":a.browse.reason(p,a.state);
            d.text(d.fit(label,inner-90,13,false),left,reasonY+4,13,false,WHITE);
            float nameY=top+hero-(phone?16:20);
            int size=phone?24:31;
            while(size>18 && d.width(p.title(),size,true)>inner)size--;
            float ownerY=nameY-size-5;
            d.icon("box",left,ownerY-13,16,0xffe8e7ff);
            d.text(d.fit(p.owner(),inner*.62f,13,true),left+22,ownerY,13,true,0xfff6f4ff);
            d.text(d.fit(p.title(),inner,size,true),left,nameY,size,true,WHITE);
            area(x,top,cw,hero,()->a.show(p));
            similar(p,left+inner,reasonY);
        }

        float base=top+hero;
        stats(p,left,base+(phone?24:27),inner);
        float first=top+bodyStart,label=first-font-12;
        summaryLabel(p,left,label,inner);
        for(int i=0;i<row.lines.size();i++){
            float baseline=first+i*line+(row.paragraph>0 && i>=row.paragraph?8:0);
            if(baseline>=y-5 && baseline<bottom+font)
                d.text(row.lines.get(i),left,baseline,font,false,BODY);
        }
        float endLine=top+row.height-footer,meta=endLine-row.metadata;
        float exampleY=meta-row.media-exampleHeight(row.example)-3;
        example(left,exampleY,row.example);
        area(left,label+10,inner,meta-row.media-label-10,()->a.show(p));
        if(row.media>0)media(p,left,meta-row.media-3,inner,row.media-11);
        boolean inline=row.hasTopics && row.metadata==34;
        if(row.hasTopics)chips(p,left,meta-5,inline?inner-275:inner);
        float stampWidth=inline?270:inner;
        updated(p,left+inner-stampWidth,endLine-21,stampWidth);
        d.box(left,endLine,inner,1,0,EDGE);
        float bh=phone?42:44;
        actions(p,left,endLine+(footer-bh)/2,inner,bh);
        d.restore();
    }

    void similar(Project p,float right,float cy){
        boolean over=area(right-86,cy-21,90,42,()->a.similar(p));
        d.icon("search",right-63,cy-8,16,WHITE);
        d.right("找相似",right,cy+5,13,over,WHITE);
    }

    void bookmark(Project p,float cx,float cy){
        boolean saved=a.saved(p);
        boolean hover=area(cx-21,cy-21,42,42,()->a.favorite(p));
        if(hover)d.box(cx-15,cy-15,30,30,9,TINT);
        d.icon(saved?"marked":"saved",cx-9.5f,cy-9.5f,19,saved||hover?PURPLE:FAINT);
    }

    int mediaHeight(Project p,float width){
        PreviewCache.Picture image=a.previews.get(p);
        if(image==null)return 0;
        float limit=a.state.options.picture==2?115:a.state.options.picture==3?Math.min(780,h*.75f):phone?214:286;
        return 11+(int)Math.max(94,Math.min(limit,width*image.height/image.width));
    }
    void photo(PreviewCache.Picture picture,float left,float top,float width,float height){
        float scale=Math.min(width/picture.width,height/picture.height);
        float pw=scale*picture.width,ph=scale*picture.height;
        d.picture(picture,left+(width-pw)/2,top+(height-ph)/2,pw,ph);
        if(picture.motion)a.previews.animate();
    }
    void media(Project p,float left,float top,float width,float height){
        PreviewCache.Picture image=a.previews.get(p);
        if(image==null || top>bottom || top+height<y)return;
        area(left,top,width,height,()->{a.zoom=image;a.zoomProject=p;a.host.draw();});
        if(a.page!=HOME || a.state.options.view!=1)d.box(left,top,width,height,0,BG);
        d.save();d.clip(left,top,width,height,0);
        photo(image,left,top,width,height);
        d.restore();
        float right=left+width-9;
        String text=image.motion?"GIF · 放大":"放大";
        float sw=d.width(text,12,true)+36;
        d.box(right-sw,top+height-34,sw,25,3,0xb6181d31);
        d.icon("expand",right-sw+9,top+height-29,15,WHITE);
        d.right(text,right-8,top+height-17,12,true,WHITE);
    }
    void expanded(){
        d.box(0,0,w,h,0,0xff0d1019);
        d.text(d.fit(a.zoomProject.name,w-96,16,true),21,36,16,true,WHITE);
        d.right("关闭",w-20,36,14,true,WHITE);
        photo(a.zoom,4,60,w-8,h-115);
        d.mid("来自项目 README  ·  点击返回",w/2,h-22,13,false,0xffafb6c8);
        area(0,0,w,h,a::back);
    }

    void updated(Project p,float left,float baseline,float inner){
        d.icon("history",left,baseline-13,16,SOFT);
        String time=p.timestamp()==0?"暂无更新记录":"更新于 "+p.updated();
        d.text(d.fit(time,inner-85,13,false),left+22,baseline,13,false,SOFT);
        boolean blocked=State.contains(a.state.blocked,p);
        boolean hover=area(left+inner-74,baseline-22,74,32,()->a.extra.pick(p,FEEDBACK));
        int color=hover?RED:SOFT;
        if(!blocked)d.icon("feedback",left+inner-48,baseline-13,16,color);
        d.right(blocked?"已屏蔽":"反馈",left+inner,baseline,13,false,color);
    }

    void summaryLabel(Project p,float left,float baseline,float inner){
        boolean has=a.state.summary(p)!=null;
        boolean explained=!has && !a.state.guide(p).isEmpty();
        boolean fetching=a.readingDoc.equals(p.translationId());
        String label=has?"AI 摘要":explained?"文档解读":a.factsOnly(p)?"项目信息":a.state.translations.containsKey(p.translationId())?"简介译文":"项目简介";
        boolean rewrite=has && a.configured();
        String progress=a.summaries.status(p),blocked=a.summaries.blocked;
        boolean paused=!blocked.isEmpty();
        String hint=p.stars<0?"补全资料":!progress.isEmpty()?progress:paused?"已暂停 · 查看原因":
                rewrite?"讲具体点":has?"已缓存":fetching?"正在读文档…":!a.configured()?"启用智能摘要":
                a.summaries.failures.containsKey(p.summaryId())?"生成失败 · 重试":"生成摘要";
        d.text(label,left,baseline,16,true,TEXT);
        float right=left+inner;
        if(a.page==HOME) {
            boolean over=area(right-55,baseline-24,55,40,()->a.show(p));
            d.right("详情",right-16,baseline,13,over,over?PURPLE:SOFT);
            d.icon("right",right-14,baseline-12,14,over?PURPLE:SOFT);
            right-=58;
        }
        boolean busy=!progress.isEmpty() || !paused && (fetching || has && !rewrite);
        if(right-left<150)return;
        float pos=left+74;
        String tip=d.fit(hint,right-pos-33,12,false);
        float width=d.width(tip,12,false)+33;
        boolean over=false;
        if(!busy){
            Runnable action=p.stars<0?a::hydrateMissing:paused?()->a.go(MODELS):rewrite?()->a.explainAgain(p):()->a.retry(p);
            over=area(pos-4,baseline-22,width+8,34,action);
        }
        if(over)d.box(pos,baseline+3,width,1,0,PURPLE);
        d.icon("ai",pos+7,baseline-13,15,busy?SOFT:PURPLE);
        d.text(tip,pos+25,baseline-1,12,false,busy?SOFT:PURPLE);
    }

    static String number(int n){
        if(n<0)return "—";
        if(n<10000)return ""+n;
        return String.format(Locale.ROOT,"%.1f万",n/10000.0).replace(".0万","万");
    }
    static int languageColor(String s){
        switch(s){
            case "Python":return 0xff3976a8;
            case "Go":return 0xff15b9ca;
            case "JavaScript":return 0xffffcc35;
            case "Java":return 0xffc57639;
            case "Rust":return 0xffe59871;
            case "C++":return 0xfff36c9c;
            case "TypeScript":return 0xff3684da;
            default:return 0xff8d71e8;
        }
    }
    void stats(Project p,float left,float cy,float inner){
        boolean wide=inner>493;
        float sz=wide?16:14;
        d.icon("star",left,cy-11,21,0xfff6ae27);
        String stars=number(p.stars)+(wide?"  星标":"");
        d.text(stars,left+27,cy+5,sz,true,TEXT);
        float tx=left+27+d.width(stars,sz,true)+(wide?32:20);
        d.icon("fork",tx,cy-10,20,SOFT);
        String forks=number(p.forks)+(wide?"  派生":"");
        d.text(forks,tx+25,cy+5,sz,true,TEXT);
        tx+=25+d.width(forks,sz,true)+(wide?32:18);
        if(!p.language.isEmpty() && left+inner-tx>30){
            d.dot(tx+6,cy,5.5f,languageColor(p.language));
            d.text(d.fit(p.language,left+inner-tx-20,sz-1,true),tx+19,cy+5,sz-1,true,SOFT);
            tx+=d.width(p.language,sz-1,true)+28;
        }
        if(wide && tx+16+d.width(p.license,13,false)<left+inner)d.right(p.license,left+inner,cy+5,13,false,SOFT);
    }

    void chips(Project p,float left,float top,float inner){
        float pos=left;
        ArrayList<String> topics=new ArrayList<>(p.topics);
        topics.sort(Comparator.comparing(t -> !a.state.tags.contains(t)));
        int shown=0;
        Set<String> seen=new HashSet<>();
        for(String s:topics){
            String label=a.state.topic(s);
            if(!seen.add(label) || (!Chinese.known(s) && label.equals(s) && !a.state.tags.contains(s)))continue;
            String tag=d.fit("#"+label,inner,14,false);
            float tw=d.width(tag,14,false);
            if(pos+tw>left+inner || shown++==5) break;
            boolean match=a.state.tags.contains(s);
            d.text(tag,pos,top+18,14,false,match?PURPLE:SOFT);
            pos+=tw+14;
        }
    }

    void actions(Project p,float left,float top,float inner,float bh){
        boolean saved=a.saved(p);
        float saveW=phone?Math.min(102,inner*.34f):115;
        float copyW=phone?46:inner>=555?115:48;
        float linkW=inner-saveW-copyW-20;
        if(phone){
            button(left,top,linkW,bh,linkW<118?"GitHub":"打开 GitHub","open",false,()->a.host.open(p.url()));
        }else{
            boolean over=area(left,top,linkW,bh,()->a.host.open(p.url()));
            int color=over?PURPLE:SOFT;
            d.icon("open",left,top+(bh-19)/2,19,color);
            d.text(d.fit("github.com/"+p.name,linkW-32,14,false),left+26,top+bh/2+5,14,false,color);
        }
        button(left+inner-saveW-10-copyW,top,copyW,bh,copyW>60?"复制链接":"","copy",false,()->a.host.copy(p.url()));
        button(left+inner-saveW,top,saveW,bh,saved?"已收藏":"收藏",saved?"marked":"saved",false,()->a.favorite(p));
    }

    float libraryTools(float by,List<Project> items){
        String[] labels={"收藏夹","AI 分类","关系图","词云",a.importing?"读取中":"导入","导出"};
        String[] icons={"folder","ai","graph","cloud","import","export"};
        Runnable[] tasks={()->a.go(FOLDERS),a.extra::classify,()->a.extra.graph(items.isEmpty()?null:items.get(0)),
                ()->a.go(CLOUD),a::importSaved,a::exportSaved};
        boolean compact=cw<580;
        float cell=cw/labels.length,height=compact?70:55;
        for(int i=0;i<labels.length;i++){
            float left=x+cell*i,cx=left+cell/2;
            boolean hover=area(left,by,cell,height,tasks[i]);
            if(hover)d.box(left+4,by+5,cell-8,height-10,10,TINT);
            if(i==4)d.box(left,by+14,1,height-28,0,EDGE);
            if(compact){
                d.icon(icons[i],cx-10,by+13,20,PURPLE);
                d.mid(labels[i],cx,by+54,12,true,hover?PURPLE:BODY);
            }else{
                float start=cx-(d.width(labels[i],14,true)+26)/2;
                d.icon(icons[i],start,by+18,19,PURPLE);
                d.text(labels[i],start+26,by+33,14,true,hover?PURPLE:BODY);
            }
        }
        return by+height+15;
    }

    float library(){
        List<Project> items=a.page==SAVED?a.savedItems():a.state.history;
        float by=y-a.scroll;
        if(a.page==SAVED){
            by=libraryTools(by,items);
            if(!a.extra.folder.isEmpty()){
                d.text(d.fit(a.extra.folder+"  ·  "+items.size()+" 个",cw-104,15,true),x+4,by+21,15,true,PURPLE);
                d.right("全部收藏",x+cw-4,by+21,14,true,SOFT);
                area(x+cw-110,by,110,35,()->a.extra.filterFolder(""));by+=42;
            }
            int missing=a.missingMetadata();
            if(missing>0){
                area(x,by,cw,34,a::hydrateMissing);
                d.text(a.hydrating?"正在补全项目资料…":missing+" 个收藏只有链接，点击补全资料",x+5,by+19,13,true,PURPLE);
                by+=40;
            }
            if(!a.savedTag.isEmpty()){
                d.text(d.fit("# "+a.state.topic(a.savedTag)+"  ·  "+items.size()+" 个",cw-105,15,true),x+4,by+20,15,true,PURPLE);
                d.right("全部收藏",x+cw-4,by+20,14,true,SOFT);
                area(x+cw-100,by,100,34,()->a.filterSaved(""));
                by+=42;
            }
        }
        if(items.isEmpty()){
            float m=Math.max((y+bottom)/2,by+102);
            d.dot(x+cw/2,m-52,42,TINT);
            d.icon(a.page==SAVED?"saved":"history",x+cw/2-18,m-70,36,PURPLE);
            d.mid(a.page==SAVED?(!a.extra.folder.isEmpty()?"该收藏夹暂无项目":a.savedTag.isEmpty()?"还没有收藏的项目":"该标签下暂无项目"):"还没有浏览记录",x+cw/2,m+25,17,true,TEXT);
            button(x+cw/2-80,m+54,160,45,"去发现项目","home",true,()->a.go(HOME));
            return Math.max(bottom-5,m+105);
        }
        for(Project p:items){
            float row=(phone?114:123)+(a.page==SAVED?33:0);
            if(by+row>y && by<bottom){
                boolean over=area(x,by,cw,row-12,()->a.show(p));
                if(over)d.box(x,by,cw,row-12,0,BG);
                d.box(x,by+row-7,cw,1,0,EDGE);
                float left=x+3,right=x+cw-3;
                float titleSize=phone?16:18;
                d.icon("box",left,by+15,18,PURPLE);
                float available=right-left-96;
                String name=d.fit(p.title(),available,titleSize,true);
                d.text(name,left+25,by+30,titleSize,true,TEXT);
                float owner=left+25+d.width(name,titleSize,true)+10;
                d.text(d.fit("@"+p.owner(),right-owner-32,13,false),owner,by+29,13,false,SOFT);
                bookmark(p,right-9,by+24);
                int introSize=14+a.state.options.textDelta();
                d.text(d.fit(a.display(p).replace('\n',' '),right-left,introSize,false),left,by+56,introSize,false,BODY);
                float baseline=by+row-30-(a.page==SAVED?33:0);
                String stamp=p.timestamp()==0?"暂无更新记录":(cw>430?"更新于 ":"")+p.updated().substring(0,10);
                d.right(stamp,right,baseline,12,false,SOFT);
                float end=right-d.width(stamp,12,false)-14;
                String stars=number(p.stars),forks=number(p.forks);
                d.icon("star",left,baseline-13,16,0xffefa323);
                d.text(stars,left+21,baseline,13,true,SOFT);
                float pos=left+40+d.width(stars,13,true);
                d.icon("fork",pos,baseline-13,16,SOFT);
                d.text(forks,pos+20,baseline,13,true,SOFT);
                pos+=40+d.width(forks,13,true);
                if(!p.language.isEmpty() && pos+44<end){
                    d.dot(pos+5,baseline-4,4.5f,languageColor(p.language));
                    d.text(d.fit(p.language,end-pos-16,13,false),pos+16,baseline,13,false,SOFT);
                }
                if(a.page==SAVED){
                    List<String> names=a.state.memberships(p);
                    d.icon("folder",left,baseline+21,16,SOFT);
                    d.text(d.fit(names.isEmpty()?"未分类":String.join(" · ",names),right-left-122,13,false),left+22,baseline+34,13,false,SOFT);
                    area(right-112,baseline+12,121,39,()->a.extra.pick(p,PICK));
                    d.right("整理收藏夹",right-17,baseline+34,13,true,PURPLE);
                    d.icon("right",right-14,baseline+21,14,PURPLE);
                }
            }
            by+=row;
        }
        return by-12;
    }

    float tags(){
        float ty=y-a.scroll;
        d.text("已选 "+a.draft.size()+" / 30",x+2,ty+23,16,true,PURPLE);
        d.right(Topics.ALL.size()+" 个预选话题",x+cw-3,ty+22,13,false,SOFT);
        ty+=40;
        boolean opened=!a.tagText.isEmpty();
        boolean over=area(x,ty,cw-42,46,a::customTag);
        d.box(x,ty,cw,46,3,BG);
        if(over||opened)d.box(x,ty+44,cw,2,0,PURPLE);
        d.icon("ai",x+14,ty+12,22,PURPLE);
        String prompt=opened?a.tagText:a.summaries.enabled()?"输入兴趣，让 AI 推荐标签":"补充标签或描述兴趣";
        d.text(d.fit(prompt,cw-95,14,false),x+45,ty+29,14,false,opened?TEXT:SOFT);
        smallIcon(x+cw-40,ty+5,36,opened?"up":"down",opened?()->{a.clearSuggestions();a.host.draw();}:a::customTag);
        ty+=51;
        if(opened){
            d.text(d.fit(a.tagHint,cw-92,13,false),x+15,ty+26,13,false,SOFT);
            d.right("收起",x+cw-15,ty+26,13,true,PURPLE);
            area(x+cw-68,ty,68,36,()->{a.clearSuggestions();a.host.draw();});
            ty+=38;
            for(String t:a.suggestions){
                boolean selected=a.draft.contains(t);
                boolean hover=area(x+6,ty,cw-12,42,()->a.toggleTag(t));
                if(selected || hover)d.box(x+6,ty,cw-12,42,2,selected?TINT:BG);
                d.icon(selected?"check":"plus",x+16,ty+12,17,selected?PURPLE:SOFT);
                String label=a.state.topic(t);
                d.text(d.fit(label,cw*.46f,14,true),x+42,ty+26,14,true,selected?PURPLE:TEXT);
                if(!label.equalsIgnoreCase(t))d.right(d.fit("#"+t,cw*.36f,12,false),x+cw-17,ty+26,12,false,SOFT);
                ty+=44;
            }
            ty+=10;
        }
        Set<String> others=new LinkedHashSet<>(a.draft);
        others.removeAll(Topics.ALL);
        if(!others.isEmpty())ty=tagGroup("自定义",others,ty);
        for(Map.Entry<String,List<String>> group:Topics.GROUPS.entrySet())ty=tagGroup(group.getKey(),group.getValue(),ty);
        return ty;
    }
    float tagGroup(String title,Collection<String> all,float ty){
        if(ty+40>=y && ty<bottom)d.text(title,x+2,ty+28,15,true,TEXT);
        ty+=42;
        float left=x;
        for(String t:all){
            boolean active=a.draft.contains(t);
            String label=d.fit(a.state.topic(t),cw-66,14,true);
            float tw=d.width(label,14,true)+46;
            if(left+tw>x+cw){left=x;ty+=48;}
            if(ty+40>=y && ty<bottom){
                boolean over=area(left,ty,tw,39,()->a.toggleTag(t));
                if(active||over)d.box(left,ty,tw,39,3,active?TINT:BG);
                d.icon(active?"check":"plus",left+11,ty+11,16,active||over?PURPLE:FAINT);
                d.text(label,left+33,ty+25,14,active,active||over?PURPLE:BODY);
            }
            left+=tw+9;
        }
        return ty+49;
    }

    float hidden(){
        float ty=y-a.scroll;
        return new FeaturePages(this).hidden(ty);
    }

    float dates(){
        float ty=y-a.scroll;
        d.text("当前范围　"+(a.state.after==0?"不限":Updates.local(a.state.after)+" 之后"),x+2,ty+25,14,true,PURPLE);
        ty+=43;
        String[] names={"不限时间","近 7 天","近 30 天","近 90 天","近一年","自定义日期与时间"};
        int[] days={0,7,30,90,365,-1};
        for(int j=0;j<days.length;j++){
            int n=days[j];
            boolean over=area(x,ty,cw,51,()->{
                if(n==-1)a.customDate();
                else a.setAfter(n==0?0:System.currentTimeMillis()-n*86400000L);
            });
            if(over)d.box(x,ty,cw,51,0,TINT);
            d.box(x,ty+50,cw,1,0,EDGE);
            d.icon(n<0?"edit":"calendar",x+15,ty+15,20,PURPLE);
            d.text(names[j],x+47,ty+32,15,true,TEXT);
            d.icon("right",x+cw-36,ty+16,18,SOFT);
            ty+=51;
        }
        return ty;
    }

    private WordCloud layout;
    float cloud(){
        float ty=y-a.scroll;
        Map<String,Integer> counts=Topics.counts(a.state.saved);
        if(counts.isEmpty()){
            d.mid("收藏带标签的项目后，这里会出现词云",x+cw/2,ty+100,14,false,SOFT);
            return ty+140;
        }
        int paper=a.dark?0xff1c2025:0xfffffcf5;
        int ink=a.dark?0xfff3f1eb:0xff20262a;
        int dim=a.dark?0xffa6afb4:0xff66726f;
        float height=phone?Math.min(320,cw*.86f):330;
        if(counts.size()<10)height=counts.size()<4?128:200;
        if(layout==null || !layout.matches(counts,cw,height,a.state))layout=new WordCloud(d,counts,cw,height,a.state);
        d.box(x,ty,cw,height+51,0,paper);
        d.text(a.state.saved.size()+" 个收藏",x+18,ty+29,13,true,ink);
        d.right(counts.size()+" 个标签",x+cw-18,ty+29,13,false,dim);
        d.box(x+18,ty+44,cw-36,1,0,a.dark?0xff343b40:0xffe9e4d9);
        for(WordCloud.Word word:layout.words){
            float left=x+word.x,top=ty+45+word.y;
            boolean over=area(left-4,top-3,word.w+8,word.h+6,()->a.filterSaved(word.slug));
            int color=WordCloud.color(word.rank,a.dark);
            float base=top+word.h*.5f+word.font*.34f;
            d.text(word.label,left,base,word.font,word.rank<4,color);
            d.right(""+counts.get(word.slug),left+word.w,base-word.font*.52f,11,false,dim);
            if(over)d.box(left,base+4,word.w,1,0,color);
        }
        ty+=height+92;
        d.text("标签排行",x+2,ty,16,true,TEXT);
        ty+=16;
        int index=0,peak=counts.values().iterator().next();
        float span=cw*(phone?.32f:.40f);
        for(Map.Entry<String,Integer> entry:counts.entrySet()){
            String slug=entry.getKey();
            int value=entry.getValue(),bar=index==0?WordCloud.color(0,a.dark):a.dark?0xff81928e:0xff78918c;
            index++;
            if(ty+55>=y && ty<bottom){
                boolean hover=area(x,ty,cw,55,()->a.filterSaved(slug));
                if(hover)d.box(x,ty,cw,55,12,TINT);
                float right=x+cw-50,begin=right-span;
                d.mid((index<10?"0":"")+index,x+25,ty+33,12,true,index<4?bar:FAINT);
                String label=a.state.topic(slug);
                d.text(d.fit(label,begin-x-56,14,true),x+47,ty+33,14,true,TEXT);
                d.box(begin,ty+25,span,5,2,EDGE);
                d.box(begin,ty+25,Math.max(6,span*value/peak),5,2,bar);
                d.right(""+value,x+cw-15,ty+33,14,true,TEXT);
                if(index<counts.size())d.box(x+46,ty+54,cw-62,1,0,EDGE);
            }
            ty+=55;
        }
        return ty+12;
    }

    void segments(float left,float top,float width,String[] labels,String[] icons,int selected,
                  java.util.function.IntConsumer change){
        float cell=width/labels.length;
        for(int i=0;i<labels.length;i++){
            int choice=i;
            boolean active=i==selected;
            float start=left+i*cell;
            boolean over=area(start,top,cell,46,()->change.accept(choice));
            int color=active||over?PURPLE:SOFT;
            boolean icon=icons!=null && cell>=78;
            float text=d.width(labels[i],14,active);
            if(icon)d.icon(icons[i],start+(cell-text-23)/2,top+13,18,color);
            d.mid(labels[i],start+cell/2+(icon?11:0),top+27,14,active,color);
            if(active)d.box(start+cell/2-11,top+37,22,2,0,PURPLE);
        }
    }

    float group(float top,String name){
        d.text(name,x,top+27,14,true,SOFT);
        return top+36;
    }

    float setting(float top,String label,String note,Runnable task){
        boolean over=area(x,top,cw,50,task);
        d.text(label,x,top+31,16,false,over?PURPLE:TEXT);
        d.right(d.fit(note,cw-d.width(label,16,false)-52,14,false),x+cw-26,top+30,14,false,SOFT);
        d.icon("right",x+cw-17,top+16,17,FAINT);
        d.box(x,top+49,cw,1,0,EDGE);
        return top+50;
    }

    float toggle(float top,String label,boolean on,Runnable action){
        area(x,top,cw,50,action);
        d.text(label,x,top+31,16,false,TEXT);
        d.box(x+cw-43,top+13,43,24,12,on?ACCENT:FAINT);
        d.dot(x+cw-(on?12:31),top+25,9,WHITE);
        d.box(x,top+49,cw,1,0,EDGE);
        return top+50;
    }

    float choiceRow(float top,String name,String[] labels,int selection,java.util.function.IntConsumer change){
        float width=Math.min(cw-79,Math.max(166,labels.length*70));
        d.text(name,x,top+29,15,false,TEXT);
        segments(x+cw-width,top,width,labels,null,selection,change);
        d.box(x,top+46,cw,1,0,EDGE);
        return top+47;
    }

    float settings(){
        float top=y-a.scroll;
        State state=a.state;
        top=setting(top,"推荐与阅读",ReaderMode.NAMES[state.options.view],a.extra::preferences);
        top=setting(top,"兴趣标签",state.tags.size()+" 个",()->a.go(TAGS));
        top=choiceRow(top,"外观",new String[]{"跟随系统","浅色","深色"},state.theme,a::setTheme);
        top=toggle(top,"自动加载截图与 GIF",state.previews,a::togglePreviews);

        top=new AISettingsPanel(this).overview(top+6);
        top=group(top+15,"GitHub 访问加速");
        GitHubAccess access=a.api.access;
        Map<String,String> routes=access.current();
        String statusText=routes.isEmpty() && access.status.startsWith("已导入") && !a.checking?"已过期，使用系统网络":
                a.networkMessage.isEmpty()?access.status:a.networkMessage;
        for(String line:d.wrap(statusText,cw,14,4)){
            d.text(line,x,top+20,14,false,BODY);top+=21;
        }
        for(Map.Entry<String,String> entry:routes.entrySet()){
            Integer ms=access.latency.get(entry.getKey());
            String value=entry.getValue()+(ms==null?"":" · "+ms+" ms");
            d.text(d.fit(entry.getKey(),cw-d.width(value,12,false)-9,12,false),x,top+19,12,false,SOFT);
            d.right(value,x+cw,top+19,12,false,TEXT);top+=24;
        }
        top+=8;
        button(x,top,cw/2,44,a.checking?"测速中…":"测速并导入","refresh",false,()->a.network(0));
        button(x+cw/2,top,cw/2,44,"清除应用地址","",false,()->a.network(1));
        top+=44;
        if(a.host.supportsSystemHosts()){
            top=setting(top,"写入系统 hosts","需管理员授权",()->a.network(2));
            top=setting(top,"撤销系统修改","",()->a.network(3));
        }
        top=group(top+5,"记录与反馈");
        top=setting(top,"反馈管理","",()->a.go(HIDDEN));
        top=setting(top,"清空浏览记录",state.history.size()+" 条",a::clearHistory);
        d.mid("GitHubEverywhere  2.2.2",x+cw/2,top+40,13,false,FAINT);
        return top+66;
    }

    void detailsStats(Project p,float left,float top,float width){
        String[] captions={"星标","派生","主要语言"};
        String[] values={p.stars<0?"—":String.format(Locale.ROOT,"%,d",p.stars),
                p.forks<0?"—":String.format(Locale.ROOT,"%,d",p.forks),p.language.isEmpty()?"未注明":p.language};
        d.box(left,top,width,1,0,EDGE);
        d.box(left,top+67,width,1,0,EDGE);
        float cell=width/3;
        for(int i=0;i<3;i++){
            float cx=left+cell*(i+.5f);
            if(i>0)d.box(left+cell*i,top+15,1,38,0,EDGE);
            if(i<2)d.icon(i==0?"star":"fork",cx-23,top+11,15,i==0?0xffefa323:SOFT);
            else d.dot(cx-30,top+18,4.5f,p.language.isEmpty()?FAINT:languageColor(p.language));
            d.mid(captions[i],cx+(i==2?8:10),top+23,12,false,SOFT);
            int size=phone?15:17;
            while(size>12 && d.width(values[i],size,true)>cell-8)size--;
            d.mid(d.fit(values[i],cell-8,size,true),cx,top+50,size,true,TEXT);
        }
    }

    float detail(){
        Project p=a.detail;
        float top=y-a.scroll, pad=phone?18:30, left=x+pad, inner=cw-2*pad;
        String ai=a.state.summary(p);
        String message=a.display(p);
        List<String> examples=exampleLines(message,inner);
        int delta=a.state.options.textDelta(),title=phone?22:26;
        List<String> body=d.wrap(message.split("\\n",2)[0],inner,16+delta,100);
        List<String> names=d.wrap(p.title(),inner,title,12,true);
        List<String> owners=d.wrap(p.owner(),inner-23,14,4);
        boolean fromDocs=ai==null && a.state.guides.containsKey(p.translationId());
        List<String> original=ai==null && !fromDocs?Collections.emptyList():d.wrap(a.state.intro(p),inner,15+delta,100);
        Set<String> labels=new LinkedHashSet<>();
        for(String tag:p.topics)if(Chinese.known(tag) || a.state.translatedTags.containsKey(tag) || a.state.tags.contains(tag))
            labels.add(a.state.topic(tag));
        List<String> topics=d.wrap(String.join("  ·  ",labels),inner,14,60);
        int picture=mediaHeight(p,inner);
        float statsTop=top+30+owners.size()*21+names.size()*(title+8);
        float summaryTop=statsTop+116;
        int credit=ai==null?0:23;
        float afterText=summaryTop+32+delta+credit+body.size()*(27+delta)+exampleHeight(examples);
        float afterOriginal=afterText+(original.isEmpty()?0:40+original.size()*(25+delta));
        float metadata=afterOriginal+picture+topics.size()*23;
        float size=metadata+126-top;

        float content=top+31;
        d.icon("box",left,content-14,17,PURPLE);
        for(String owner:owners){d.text(owner,left+23,content,14,false,SOFT);content+=21;}
        content+=title-12;
        for(String part:names){d.text(part,left,content,title,true,TEXT);content+=title+8;}
        detailsStats(p,left,statsTop,inner);
        updated(p,left,statsTop+94,inner);
        d.box(left,summaryTop-4,inner,1,0,EDGE);
        summaryLabel(p,left,summaryTop+26,inner);
        if(ai!=null){
            String source=a.state.summarySources.getOrDefault(p.summaryId(),"旧版或导入的摘要");
            d.text(d.fit("摘要来源  "+source,inner,12,false),left,summaryTop+49,12,false,SOFT);
        }
        content=summaryTop+56+delta+credit;
        for(String part:body){d.text(part,left,content,16+delta,false,BODY);content+=27+delta;}
        example(left,content-6,examples);
        content=afterText;
        if(!original.isEmpty()){
            d.text("作者简介（中文）",left,content+28,15,true,TEXT);content+=56;
            for(String part:original){d.text(part,left,content,15+delta,false,BODY);content+=25+delta;}
        }
        if(picture>0)media(p,left,afterOriginal+15,inner,picture-11);
        content=afterOriginal+picture;
        for(String part:topics){d.text(part,left,content+27,14,false,PURPLE);content+=23;}
        String license=p.stars<0?"暂未获取项目数据":"许可协议  "+(p.license.isEmpty()?"未注明":p.license);
        d.text(d.fit(license,inner,13,false),left,metadata+32,13,false,SOFT);
        d.box(left,metadata+52,inner,1,0,EDGE);
        actions(p,left,metadata+67,inner,44);
        float next=top+size+14;
        if(a.saved(p)){
            button(x,next,(cw-10)/2,42,"整理收藏夹","saved",false,()->a.extra.pick(p,PICK));
            button(x+(cw+10)/2,next,(cw-10)/2,42,"关系图谱","",false,()->a.extra.graph(p));
            next+=56;
        }
        return new FeaturePages(this).review(p,next);
    }
}
