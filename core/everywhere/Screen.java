package everywhere;

import java.util.*;
import static everywhere.App.*;

final class Screen {
    static final int WHITE=0xffffffff,LIGHT_BG=0xfff5f6fb;
    int BG,TEXT,SOFT,FAINT,EDGE,PURPLE,TINT,RED,PANEL,ACCENT,HOVER;
    void palette(){
        boolean dark=a.dark;
        BG=dark?0xff10121e:LIGHT_BG;
        PANEL=dark?0xff1b1e2e:WHITE;
        TEXT=dark?0xfff0f1ff:0xff191d32;
        SOFT=dark?0xffb4bbd1:0xff677089;
        FAINT=dark?0xff949db9:0xff858ea5;
        EDGE=dark?0xff30364b:0xffe9ebf3;
        PURPLE=dark?0xffb1a2ff:0xff644be2;
        ACCENT=dark?0xff7056df:PURPLE;
        TINT=dark?0xff312e53:0xffeeebff;
        HOVER=dark?0xff3c3962:0xffe2dcff;
        RED=dark?0xffff93a3:0xffc34355;
    }
    static final String[] NAMES={"为你推荐","我的收藏","浏览历史","设置","兴趣标签","项目详情","收藏词云","屏蔽管理","更新时间"};
    static final String[] ICONS={"home","saved","history","settings"};
    final App a;
    Ink d;
    boolean phone, tight;
    float w,h,x,y,cw,bottom,nav,hoverX=-1,hoverY=-1;
    float scrollStart,scrollEnd;
    final ArrayList<Hit> hits = new ArrayList<>();
    static class Hit {
        float x,y,w,h;
        Runnable task;
        Hit(float x,float y,float w,float h,Runnable task){ this.x=x;this.y=y;this.w=w;this.h=h;this.task=task; }
        boolean at(float px,float py){return px>=x && py>=y && px<x+w && py<y+h;}
    }
    Screen(App app){ a=app; }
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
        hits.clear();scrollStart=0;scrollEnd=h;
        phone=w<780;
        tight=phone?h<690:h<680;
        nav=phone?0:Math.min(232,Math.max(186,w*.205f));
        float gutter=phone?14:36;
        cw=Math.min(phone?640:756,w-nav-gutter*2);
        x=nav+(w-nav-cw)/2;
        bottom=phone?h-(a.page==HOME?62:72):h-(a.page==HOME?0:32);
        y=phone?62:(tight?69:82);
        d.box(0,0,w,h,0,BG);
        if(a.zoom!=null){expanded();return;}
        if(phone) bar(); else sidebar();
        if(a.page==HOME) {
            y+=98;
            if(a.current()==null) emptyFeed(); else feed();
            header();
        } else {
            header();
            scrollStart=y;scrollEnd=bottom-(a.page==TAGS?66:0);
            d.save();d.clip(x-8,y,cw+16,scrollEnd-y,0);
            float content;
            switch(a.page) {
                case TAGS: content=tags();break;
                case SETTINGS: content=settings();break;
                case DETAIL: content=detail();break;
                case CLOUD: content=cloud();break;
                case HIDDEN: content=hidden();break;
                case DATES: content=dates();break;
                default: content=library();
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
            d.box(tx,ty,tw,42,21,0xf224263d);
            d.mid(msg,tx+tw/2,ty+26,sz,false,WHITE);
        }
    }

    void sidebar(){
        d.box(0,0,nav,h,0,PANEL);d.box(nav-1,0,1,h,0,EDGE);
        d.logo(21,26,42);
        d.text("GitHub",74,43,17,true,TEXT);
        d.text("Everywhere",74,62,16,true,PURPLE);
        for(int i=0;i<4;i++){
            int tab=i;
            float by= i==3?h-73:100+i*56;
            boolean selected=a.page==i || a.page==DETAIL && a.parent==i;
            boolean over=area(14,by,nav-28,47,()->a.go(tab));
            if(selected||over)d.box(14,by,nav-28,47,13,selected?TINT:BG);
            int color=selected?PURPLE:SOFT;
            d.icon(ICONS[i],30,by+13,21,color);
            d.text(NAMES[i],64,by+29,15,selected,color);
            if(i==SAVED && !a.state.saved.isEmpty())
                d.right(""+a.state.saved.size(),nav-29,by+28,12,true,SOFT);
        }
        d.box(24,284,nav-48,1,0,EDGE);
        d.text("兴趣标签",27,325,13,true,FAINT);
        smallIcon(nav-57,301,32,"edit",()->a.go(TAGS));
        float tx=25,ty=343;
        for(String t:a.state.tags){
            String label=d.fit("# "+a.state.topic(t),nav-66,12,true);
            float tw=d.width(label,12,true)+18;
            if(tx+tw>nav-16){tx=25;ty+=38;}
            if(ty+32>h-180)break;
            boolean over=area(tx,ty,tw,29,()->a.go(TAGS));
            d.box(tx,ty,tw,29,9,over?TINT:BG);
            d.text(label,tx+9,ty+19,12,true,over?PURPLE:SOFT);
            tx+=tw+7;
        }
        if(ty+74<h-155){
            boolean over=area(21,ty+36,130,36,()->a.go(TAGS));
            d.icon("plus",27,ty+46,16,PURPLE);
            d.text("管理标签",49,ty+59,13,over,PURPLE);
        }
        boolean active=a.summaries.enabled();
        area(16,h-150,nav-32,64,()->a.go(SETTINGS));
        d.box(16,h-150,nav-32,64,14,a.dark?TINT:0xfff6f5ff);
        d.icon("ai",29,h-131,22,PURPLE);
        d.text("DeepSeek",59,h-124,14,true,TEXT);
        d.dot(63,h-106,3.5f,active?0xff25ad89:0xffac9fcf);
        d.text(active?"已配置密钥":a.configured()?"请检查密钥":"配置接口密钥",73,h-102,12,false,SOFT);
    }

    void bar(){
        d.box(0,h-62,w,62,0,PANEL);d.box(0,h-62,w,1,0,EDGE);
        String[] labels={"发现","收藏","历史","设置"};
        for(int i=0;i<4;i++){
            int tab=i;
            float mx=w*(i+.5f)/4;
            boolean active=a.page==i || (a.page==DETAIL && a.parent==i) || (a.page==TAGS && i==3);
            area(mx-w/8,h-62,w/4,62,()->a.go(tab));
            d.icon(ICONS[i],mx-11,h-54,22,active?PURPLE:FAINT);
            d.mid(labels[i],mx,h-12,12,active,active?PURPLE:SOFT);
        }
    }

    void header(){
        float mid=y-(phone?32:tight?35:43)-(a.page==HOME?98:0);
        boolean searching=a.page==HOME && !a.query.isEmpty();
        float tx=x;
        if(a.page>=TAGS || searching){
            smallIcon(tx-6,mid-19,38,"back",a::back);tx+=40;
        } else if(phone && a.page==HOME){
            d.logo(tx,mid-16,32);tx+=42;
        }
        String heading=searching?(a.daily()?"每日精选":a.random()?"随机漫游":a.browse.kind==Browse.Kind.SIMILAR?"相似项目":
                a.browse.kind==Browse.Kind.SMART?"需求匹配":phone?"搜索":"搜索结果"):phone && a.page==HOME?"GitHubEverywhere":NAMES[a.page];
        boolean brand=phone && a.page==HOME && !searching;
        if(brand){
            float sz=Math.min(16,(cw-(cw>320?152:115))/d.width(heading,16,true)*16);
            d.text(heading,tx,mid+5,Math.max(11,sz),true,TEXT);
        }else d.text(heading,tx,mid+(phone?7:8),phone?20:24,true,TEXT);
        if(a.page==HOME) {
            float rx=x+cw;
            if(phone){smallIcon(rx-36,mid-18,36,"sliders",()->a.go(TAGS));rx-=39;}
            else if(!a.daily()){
                boolean over=area(rx-104,mid-20,104,40,()->a.load(false));
                d.box(rx-104,mid-20,104,40,12,over?TINT:PANEL);
                d.icon("refresh",rx-89,mid-9,18,PURPLE);
                d.text(a.loading?"加载中":"换一批",rx-62,mid+5,14,true,PURPLE);
                rx-=128;
            }
            if(a.current()!=null){
                String str=String.format(Locale.ROOT,"%02d",a.state.position-a.start+1);
                String total="/ "+(a.end-a.start);
                d.right(total,rx,mid+5,14,false,SOFT);
                float k=rx-d.width(total,14,false)-9;
                d.right(str,k,mid+6,17,true,PURPLE);
                if(!phone && cw>585){
                    d.box(k-128,mid-2,88,5,3,a.dark?EDGE:0xffe1e3f2);
                    d.box(k-128,mid-2,88f*(a.state.position-a.start+1)/Math.max(1,a.end-a.start),5,3,PURPLE);
                }
                if(a.state.prefetch && a.summaries.enabled()){
                    int ready=a.summaryCount(),size=a.end-a.start;
                    String label="摘要 "+ready+"/"+size;
                    float left=tx+d.width(heading,phone?20:24,true)+(phone?10:16);
                    float limit=rx-(phone?(cw>320?108:66):cw>585?180:66);
                    float width=d.width(label,12,true)+20;
                    if(left+width<=limit){
                        boolean done=ready==size;
                        d.box(left,mid-12,width,25,12,done?(a.dark?0xff133d37:0xffe2f6ee):TINT);
                        d.mid(label,left+width/2,mid+5,12,true,done?(a.dark?0xff70e5c2:0xff197a5b):PURPLE);
                    }
                }
            }
            if(phone && cw>320 && !a.daily()) smallIcon(rx-103,mid-18,36,"refresh",()->a.load(false));
        }
        if(a.page==HOME){
            float top=y-96;
            float fw=a.state.after==0?105:Math.min(cw*.47f,162),sw=cw-fw-10;
            boolean smart=a.browse.kind==Browse.Kind.SMART;
            boolean over=area(x,top,sw,40,smart?a::promptSmart:a::promptSearch);
            d.box(x-1,top-1,sw+2,42,14,over?PURPLE:EDGE);
            d.box(x,top,sw,40,13,PANEL);
            d.icon("search",x+13,top+10,20,SOFT);
            boolean showQuery=searching && !a.random() && !a.daily();
            String placeholder=phone?"搜索项目、作者或标签":"搜索项目、作者或 #话题";
            boolean shortcut=!phone && sw>320 && !smart;
            d.text(d.fit(showQuery?a.query:placeholder,sw-(shortcut?108:50),14,false),x+42,top+26,14,false,showQuery?TEXT:SOFT);
            if(shortcut){
                d.box(x+sw-64,top+8,54,24,7,BG);
                d.mid("Ctrl + F",x+sw-37,top+24,12,true,SOFT);
            }
            modes(top+46);
            float fx=x+sw+10;
            boolean filter=area(fx,top,fw,40,()->a.go(DATES));
            boolean active=a.state.after>0;
            String title=active?Updates.local(a.state.after).substring(0,10)+" 后":"更新时间";
            int color=active?PURPLE:SOFT;
            d.box(fx,top,fw,40,12,filter||active?TINT:PANEL);
            d.icon("calendar",fx+10,top+11,18,color);
            d.text(d.fit(title,fw-36,13,active),fx+34,top+25,13,active,color);
        }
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

    void modes(float top){
        String[] labels={"推荐","每日精选","随机漫游","AI 搜索"};
        float left=x;
        for(int i=0;i<4;i++){
            boolean chosen=i==0?a.browse.kind==Browse.Kind.HOME:i==1?a.daily():i==2?a.random():a.browse.kind==Browse.Kind.SMART;
            float size=phone?14:15;
            float width=phone?cw*(i==0?.17f:i==1?.28f:i==2?.28f:.27f):i==0?58:104;
            if(i==3)left=x+cw-width;
            Runnable action=i==0?a::home:i==1?a::openDaily:i==2?a::openRandom:a::promptSmart;
            boolean hovered=area(left,top,width,38,action);
            if(i==3){
                d.box(left,top+3,width,32,11,hovered?HOVER:TINT);
                float center=left+width/2;
                d.icon("ai",center-32,top+10,17,PURPLE);
                d.mid(labels[i],center+10,top+24,13,true,PURPLE);
            }else{
                d.mid(labels[i],left+width/2,top+24,size,chosen||hovered,chosen||hovered?PURPLE:SOFT);
                if(chosen)d.box(left+width/2-11,top+32,22,3,1.5f,ACCENT);
            }
            left+=width;
        }
    }

    void smallIcon(float left,float top,float size,String icon,Runnable action) {
        boolean over=area(left,top,size,size,action);
        if(over)d.box(left,top,size,size,10,TINT);
        d.icon(icon,left+size*.22f,top+size*.22f,size*.56f,over?PURPLE:SOFT);
    }

    void button(float left,float top,float width,float height,String text,String icon,boolean primary,Runnable action) {
        boolean over=area(left,top,width,height,action);
        int c=primary?WHITE:PURPLE;
        d.box(left,top,width,height,Math.min(13,height*.29f),primary?(over?0xff5137d3:ACCENT):(over?HOVER:TINT));
        float sz=phone?14:15;
        float labelWidth=d.width(text,sz,true);
        float group=labelWidth+(icon.isEmpty()?0:text.isEmpty()?19:26);
        float xx=left+(width-group)/2;
        if(!icon.isEmpty()){d.icon(icon,xx,top+(height-19)/2,19,c);xx+=26;}
        d.text(text,xx,top+height/2+sz*.35f,sz,true,c);
    }

    void panel(float left,float top,float width,float height,float radius){
        d.box(left-2,top+4,width+4,height+3,radius+3,0x06192148);
        d.box(left-1,top+1,width+2,height+2,radius+1,0x09192148);
        d.box(left,top,width,height,radius,PANEL);
    }

    void emptyFeed(){
        float my=(bottom+y)/2;
        panel(x,y,cw,bottom-y,22);
        d.logo(x+cw/2-30,my-102,60);
        d.mid(a.planning?"正在分析需求…":a.loading?"正在从 GitHub 挑选项目…":a.error.isEmpty()?"发现更多开源项目":a.error,x+cw/2,my+2,phone?14:17,true,TEXT);
        if(!a.loading)button(x+cw/2-75,my+35,150,44,"重新加载","refresh",true,()->a.load(false));
        else d.mid("首次加载可能需要几秒钟",x+cw/2,my+36,14,false,SOFT);
    }

    // Layout follows the first visible repository, not an absolute height for all loaded
    // pages. New translations above the viewport therefore cannot move the current card.
    static class CardRows {
        String text;
        float width;
        List<String> lines;
        List<String> example=Collections.emptyList();
        boolean hasTopics;
        int paragraph, height, media;
    }
    List<String> exampleLines(String message,float width){
        int split=message.indexOf('\n');
        return split<0?Collections.emptyList():d.wrap(message.substring(split+1).trim(),width-30,phone?14:15,60);
    }
    int exampleHeight(List<String> lines){
        return lines.isEmpty()?0:56+lines.size()*(phone?22:24);
    }
    void example(float left,float top,float inner,List<String> lines){
        if(lines.isEmpty())return;
        int height=exampleHeight(lines)-12;
        d.box(left,top,inner,height,12,a.dark?0xff272741:0xfff5f4ff);
        d.box(left+13,top+12,3,14,1.5f,PURPLE);
        d.text("举个例子",left+23,top+24,14,true,PURPLE);
        for(int i=0;i<lines.size();i++)
            d.text(lines.get(i),left+15,top+48+i*(phone?22:24),phone?14:15,false,a.dark?0xffdedefa:0xff393658);
    }
    final Map<Project,CardRows> measured=new WeakHashMap<>();
    int hero, gap, pad, line, bodyStart, footer, font;
    void cardMetrics(){
        hero=phone?128:146;
        gap=phone?16:22;
        pad=phone?17:26;
        line=phone?24:26;
        font=phone?15:16;
        footer=phone?67:72;
        bodyStart=hero+(phone?124:131);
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
        row.height=bodyStart+media+(tags?34:0)+(row.lines.size()-1)*line+(row.paragraph>0?8:0)+20+exampleHeight(row.example)+footer;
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
            float barH=Math.max(32,(bottom-y)*view/(count*410f+54));
            float ratio=(first+offset/(float)step(first))/Math.max(1,count-view/410f);
            d.box(x+cw+19,y+(bottom-y-barH)*Math.min(1,ratio),4,barH,2,a.dark?EDGE:0xffc9cce2);
        }
    }

    void card(Project p,int index,float top,CardRows row){
        float left=x+pad, inner=cw-2*pad;
        float radius=phone?18:21;
        panel(x,top,cw,row.height,radius);
        d.save();d.clip(x,top,cw,row.height,radius);
        if(top+hero>y){
            Sky.draw(d,x,top,cw,hero,p.name.hashCode(),index);
            float pillY=top+(phone?13:16);
            String badge=d.fit(a.browse.reason(p,a.state),inner-130,12,true);
            float pw=d.width(badge,12,true)+38;
            d.box(left,pillY,pw,25,13,0x3bffffff);
            d.icon("ai",left+9,pillY+5,15,0xffffdfa1);
            d.text(badge,left+29,pillY+17,12,true,WHITE);

            float ts=phone?24:30;
            while(ts>18 && d.width(p.title(),ts,true)>inner)ts-=1;
            float nameY=top+hero-(phone?15:18);
            float ownerY=nameY-ts-6;
            d.icon("box",left,ownerY-13,15,0xffedeaff);
            d.text(d.fit(p.owner(),inner*.72f,13,true),left+21,ownerY,13,true,0xfff6f4ff);
            d.text(d.fit(p.title(),inner,ts,true),left,nameY,ts,true,WHITE);
            area(x,top,cw,hero,()->a.show(p));
            float right=left+inner;
            boolean hovered=area(right-85,pillY-6,85,38,()->a.similar(p));
            d.box(right-80,pillY,80,26,13,hovered?0xeb38306f:0xb522204f);
            d.icon("search",right-70,pillY+6,15,WHITE);
            d.text("找相似",right-49,pillY+18,12,true,WHITE);
        }
        float base=top+hero;
        stats(p,left,base+(phone?24:27),inner);
        if(row.hasTopics)chips(p,left,base+(phone?44:48),inner);
        float first=top+bodyStart+(row.hasTopics?34:0)+row.media;
        float label=first-(phone?27:30);
        updated(p,left,label-33-row.media,inner);
        if(row.media>0)media(p,left,label-row.media-18,inner,row.media-11);
        summaryLabel(p,left,label,inner);
        float endLine=top+row.height-footer;
        for(int i=0;i<row.lines.size();i++){
            float baseline=first+i*line+(row.paragraph>0 && i>=row.paragraph?8:0);
            if(baseline>=y-5 && baseline<bottom+font)
                d.text(row.lines.get(i),left,baseline,font,false,a.dark?0xffd7dbed:0xff404961);
        }
        example(left,endLine-exampleHeight(row.example)-4,inner,row.example);
        area(left,label+9,inner,endLine-label-9,()->a.show(p));
        d.box(left,endLine,inner,1,0,EDGE);
        float bh=phone?42:44;
        actions(p,left,endLine+(footer-bh)/2,inner,bh);
        d.restore();
    }

    int mediaHeight(Project p,float width){
        PreviewCache.Picture image=a.previews.get(p);
        if(image==null)return 0;
        return 11+(int)Math.max(105,Math.min(phone?214:286,width*image.height/image.width));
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
        d.box(left,top,width,height,12,BG);
        d.save();d.clip(left,top,width,height,12);
        photo(image,left,top,width,height);
        d.restore();
        float right=left+width-9;
        String text=image.motion?"GIF · 放大":"放大";
        float sw=d.width(text,12,true)+36;
        d.box(right-sw,top+height-34,sw,25,11,0xb6181d31);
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
        d.text(d.fit("更新于 "+p.updated(),inner-94,13,false),left+22,baseline,13,false,SOFT);
        boolean blocked=State.contains(a.state.blocked,p);
        boolean hover=area(left+inner-74,baseline-22,74,32,()->a.block(p));
        int color=hover?RED:SOFT;
        if(!blocked)d.icon("hide",left+inner-51,baseline-13,16,color);
        d.right(blocked?"解除屏蔽":"屏蔽",left+inner,baseline,13,false,color);
    }

    void summaryLabel(Project p,float left,float baseline,float inner){
        boolean has=a.state.summary(p)!=null;
        boolean explained=has || !a.state.guide(p).isEmpty();
        boolean fetching=a.readingDoc.equals(p.translationId());
        String label=explained?"能做什么":a.factsOnly(p)?"项目信息":a.state.translations.containsKey(p.translationId())?"简介译文":"项目简介";
        boolean rewrite=has && a.configured();
        String progress=a.summaries.status(p),blocked=a.summaries.blocked;
        String hint=p.stars<0?"补全资料":!progress.isEmpty()?progress:rewrite?(!blocked.isEmpty()?"检查密钥":"讲具体点"):
                has?"DeepSeek":fetching?"正在读文档…":!a.configured()?"启用智能摘要":!blocked.isEmpty()?blocked:
                a.summaries.failures.containsKey(p.summaryId())?"重新生成":"生成摘要";
        d.icon("ai",left,baseline-16,20,PURPLE);
        d.text(label,left+27,baseline,15,true,TEXT);
        float right=left+inner;
        if(a.page==HOME) {
            area(right-54,baseline-24,54,34,()->a.show(p));
            d.right("详情",right-16,baseline,13,false,SOFT);
            d.icon("right",right-14,baseline-12,14,SOFT);
            right-=58;
        }
        String tip=d.fit(hint,right-left-104,12,false);
        if(right-left>=143){
            d.text(tip,left+100,baseline,12,false,(has && !rewrite)||fetching||!progress.isEmpty()?FAINT:PURPLE);
            if(!progress.isEmpty())return;
            if(p.stars<0)area(left+92,baseline-20,right-left-92,30,a::hydrateMissing);
            else if(rewrite)area(left+92,baseline-20,d.width(tip,12,false)+16,30,()->a.explainAgain(p));
            else if(!has && !fetching)area(left,baseline-20,right-left,30,()->a.retry(p));
        }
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
            String tag=d.fit("# "+label,inner-24,13,false);
            float tw=d.width(tag,13,false)+21;
            if(pos+tw>left+inner || shown++==5) break;
            boolean match=a.state.tags.contains(s);
            d.box(pos,top,tw,27,8,match?TINT:BG);
            d.text(tag,pos+10,top+18,13,false,match?PURPLE:SOFT);
            pos+=tw+8;
        }
    }

    void actions(Project p,float left,float top,float inner,float bh){
        boolean saved=a.saved(p);
        float saveW=phone?Math.min(102,inner*.34f):115;
        float copyW=phone?46:inner>=555?115:48;
        float linkW=inner-saveW-copyW-20;
        boolean over=area(left,top,linkW,bh,()->a.host.open(p.url()));
        int color=over?PURPLE:SOFT;
        if(phone){
            button(left,top,linkW,bh,linkW<110?"GitHub":"打开 GitHub","open",false,()->a.host.open(p.url()));
        } else {
            d.icon("open",left,top+(bh-19)/2,19,color);
            d.text(d.fit("github.com/"+p.name,linkW-32,14,false),left+26,top+bh/2+5,14,false,color);
        }
        button(left+inner-saveW-10-copyW,top,copyW,bh,copyW>60?"复制链接":"","copy",false,()->a.host.copy(p.url()));
        button(left+inner-saveW,top,saveW,bh,saved?"已收藏":"收藏",saved?"marked":"saved",true,()->a.favorite(p));
    }

    float library(){
        List<Project> items=a.page==SAVED?a.savedItems():a.state.history;
        float by=y-a.scroll;
        if(a.page==SAVED){
            float width=(cw-16)/3;
            button(x,by,width,40,a.importing?"读取中":"导入","import",false,a::importSaved);
            button(x+width+8,by,width,40,"导出","export",false,a::exportSaved);
            button(x+(width+8)*2,by,width,40,"词云","cloud",true,()->a.go(CLOUD));
            by+=58;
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
            float m=(y+bottom)/2;
            d.dot(x+cw/2,m-52,42,TINT);
            d.icon(a.page==SAVED?"saved":"history",x+cw/2-18,m-70,36,PURPLE);
            d.mid(a.page==SAVED?(a.savedTag.isEmpty()?"还没有收藏的项目":"该标签下暂无项目"):"还没有浏览记录",x+cw/2,m+25,17,true,TEXT);
            button(x+cw/2-80,m+54,160,45,"去发现项目","home",true,()->a.go(HOME));
            return bottom-5;
        }
        for(Project p:items){
            float row=phone?114:123;
            if(by+row>y && by<bottom){
                boolean over=area(x,by,cw,row-12,()->a.show(p));
                d.box(x,by,cw,row-12,16,over?TINT:PANEL);
                float left=x+18;
                String title=d.fit(p.name,cw-87,phone?16:18,true);
                d.text(title,left,by+30,phone?16:18,true,TEXT);
                d.text(d.fit(a.display(p).replace('\n',' '),cw-42,14,false),left,by+56,14,false,SOFT);
                d.icon("star",left,by+70,16,0xfff6ae27);d.text(number(p.stars),left+21,by+83,13,true,SOFT);
                d.icon("fork",left+86,by+70,16,SOFT);d.text(number(p.forks),left+106,by+83,13,true,SOFT);
                if(!p.language.isEmpty() && cw>450)d.text(d.fit(p.language,cw-335,13,false),left+178,by+83,13,false,SOFT);
                d.right(p.timestamp()==0?"暂无更新记录":(cw>343?"更新于 ":"")+p.updated().substring(0,10),x+cw-17,by+83,12,false,SOFT);
                area(x+cw-53,by+4,48,44,()->a.favorite(p));
                d.icon(a.saved(p)?"marked":"saved",x+cw-40,by+16,21,PURPLE);
            }
            by+=row;
        }
        return by-12;
    }

    float tags(){
        float ty=y-a.scroll;
        d.text("兴趣标签  "+a.draft.size()+" / 30",x+2,ty+23,17,true,TEXT);
        d.right(Topics.ALL.size()+" 个预选话题",x+cw-3,ty+22,13,false,SOFT);
        ty+=48;
        for(String s:d.wrap("兴趣决定大方向，也会穿插冷门项目和其他领域的新发现。",cw-8,14,4)){
            d.text(s,x+2,ty,14,false,SOFT);ty+=22;
        }
        ty+=7;
        boolean opened=!a.tagText.isEmpty();
        boolean over=area(x,ty,cw-42,46,a::customTag);
        d.box(x,ty,cw,46,12,over?TINT:PANEL);
        d.icon("ai",x+14,ty+12,22,PURPLE);
        String prompt=opened?a.tagText:a.summaries.enabled()?"输入兴趣，让 AI 推荐标签":"补充标签或描述兴趣";
        d.text(d.fit(prompt,cw-95,14,false),x+45,ty+29,14,false,opened?TEXT:SOFT);
        smallIcon(x+cw-40,ty+5,36,opened?"up":"down",opened?()->{a.clearSuggestions();a.host.draw();}:a::customTag);
        ty+=51;
        if(opened){
            float height=44+a.suggestions.size()*44;
            panel(x,ty,cw,height,13);
            d.text(d.fit(a.tagHint,cw-92,13,false),x+15,ty+26,13,false,SOFT);
            d.right("收起",x+cw-15,ty+26,13,true,PURPLE);
            area(x+cw-68,ty,68,36,()->{a.clearSuggestions();a.host.draw();});
            ty+=38;
            for(String t:a.suggestions){
                boolean selected=a.draft.contains(t);
                boolean hover=area(x+6,ty,cw-12,42,()->a.toggleTag(t));
                if(selected || hover)d.box(x+6,ty,cw-12,42,9,selected?TINT:BG);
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
                d.box(left,ty,tw,39,12,active?ACCENT:over?TINT:PANEL);
                d.icon(active?"check":"plus",left+11,ty+11,16,active?WHITE:FAINT);
                d.text(label,left+33,ty+25,14,true,active?WHITE:SOFT);
            }
            left+=tw+9;
        }
        return ty+49;
    }

    float hidden(){
        float ty=y-a.scroll;
        if(a.state.blocked.isEmpty()){
            d.mid("暂时没有屏蔽的项目",x+cw/2,ty+135,16,true,SOFT);return ty+160;
        }
        for(String s:d.wrap("这些项目不会再出现在推荐和搜索中，已收藏的项目仍会保留。",cw-8,14,5)){
            d.text(s,x+3,ty+18,14,false,SOFT);ty+=23;
        }
        ty+=14;
        for(Project p:a.state.blocked){
            if(ty+70>y && ty<bottom){
                d.box(x,ty,cw,70,13,PANEL);
                d.text(d.fit(p.name,cw-123,15,true),x+16,ty+29,15,true,TEXT);
                d.text("更新于 "+p.updated(),x+16,ty+51,12,false,SOFT);
                button(x+cw-95,ty+15,82,40,"恢复","",false,()->a.unblock(p));
            }
            ty+=81;
        }
        return ty;
    }

    float dates(){
        float ty=y-a.scroll;
        d.text("只看此时间之后推送过代码的项目",x+2,ty+22,16,true,TEXT);
        ty+=49;
        for(String s:d.wrap("按设备本地时间筛选推荐与搜索。仅输入日期时，从当天零点算起。",cw-6,14,6)){
            d.text(s,x+2,ty,14,false,SOFT);ty+=23;
        }
        d.text("当前范围　"+(a.state.after==0?"不限":Updates.local(a.state.after)+" 之后"),x+2,ty+10,14,true,PURPLE);
        ty+=32;
        String[] names={"不限时间","近 7 天","近 30 天","近 90 天","近一年","自定义日期与时间"};
        int[] days={0,7,30,90,365,-1};
        for(int j=0;j<days.length;j++){
            int n=days[j];
            boolean over=area(x,ty,cw,51,()->{
                if(n==-1)a.customDate();
                else a.setAfter(n==0?0:System.currentTimeMillis()-n*86400000L);
            });
            d.box(x,ty,cw,51,12,over?TINT:PANEL);
            d.icon(n<0?"edit":"calendar",x+15,ty+15,20,PURPLE);
            d.text(names[j],x+47,ty+32,15,true,TEXT);
            d.icon("right",x+cw-36,ty+16,18,SOFT);
            ty+=60;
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
        float height=phone?Math.min(320,cw*.85f):324;
        if(counts.size()<10)height=210;
        if(layout==null || !layout.matches(counts,cw,height,a.state))layout=new WordCloud(d,counts,cw,height,a.state);
        d.save();d.clip(x,ty,cw,height+48,22);
        d.gradient(x,ty,cw,height+48,a.dark?0xff20203a:0xffeae8ff,a.dark?0xff121b30:0xffe8f5ff);
        for(int i=0;i<20;i++){
            float t=i/20f;
            d.oval(x+cw*.49f,ty+height*.54f,cw*(.54f-.43f*t),height*(.52f-.4f*t),a.dark?0x048763ff:0x0dffffff);
        }
        for(float xx=x+13;xx<x+cw;xx+=18)for(float yy=ty+14;yy<ty+height;yy+=18)
            d.dot(xx,yy,.85f,a.dark?0x25bdb8ff:0x255464aa);
        for(WordCloud.Word word:layout.words){
            boolean over=area(x+word.x,ty+word.y,word.w,word.h,()->a.filterSaved(word.slug));
            int ink=WordCloud.color(word.rank,a.dark);
            if(over)d.box(x+word.x,ty+word.y,word.w,word.h,8,a.dark?0xff363660:WHITE);
            d.mid(word.label,x+word.x+word.w/2,ty+word.y+word.h/2+word.font*.35f,word.font,true,ink);
        }
        d.box(x+16,ty+height+2,cw-32,1,0,a.dark?0x2fadc1ff:0x2540379f);
        d.text(a.state.saved.size()+" 个收藏   ·   "+counts.size()+" 个标签",x+18,ty+height+31,13,true,SOFT);
        d.right("点标签筛选",x+cw-18,ty+height+31,12,false,SOFT);
        d.restore();
        ty+=height+88;
        d.text("高频标签",x+2,ty,17,true,TEXT);
        d.right("收藏项目数",x+cw-3,ty,13,false,SOFT);
        ty+=16;
        int index=0,peak=counts.values().iterator().next();
        float span=cw*(phone?.32f:.40f);
        d.box(x,ty,cw,counts.size()*55,17,PANEL);
        for(Map.Entry<String,Integer> entry:counts.entrySet()){
            String slug=entry.getKey();
            int value=entry.getValue(),ink=WordCloud.color(index,a.dark);
            index++;
            if(ty+55>=y && ty<bottom){
                boolean hover=area(x,ty,cw,55,()->a.filterSaved(slug));
                if(hover)d.box(x,ty,cw,55,12,TINT);
                float right=x+cw-50,begin=right-span;
                d.mid((index<10?"0":"")+index,x+25,ty+33,12,true,index<4?ink:FAINT);
                String label=a.state.topic(slug);
                d.text(d.fit(label,begin-x-56,14,true),x+47,ty+33,14,true,TEXT);
                d.box(begin,ty+25,span,6,3,EDGE);
                d.box(begin,ty+25,Math.max(6,span*value/peak),6,3,ink);
                d.right(""+value,x+cw-15,ty+33,14,true,TEXT);
                if(index<counts.size())d.box(x+46,ty+54,cw-62,1,0,EDGE);
            }
            ty+=55;
        }
        return ty+12;
    }

    float settings(){
        float top=y-a.scroll;
        float pad=phone?19:28,left=x+pad,inner=cw-pad*2;
        panel(x,top,cw,173,19);
        d.text("外观与预览",left,top+33,17,true,TEXT);
        String[] modes={"跟随系统","浅色","深色"};
        float cell=(inner-12)/3;
        for(int i=0;i<3;i++){
            int choice=i;
            boolean selected=a.state.theme==i;
            float pos=left+i*(cell+6);
            boolean over=area(pos,top+47,cell,39,()->a.setTheme(choice));
            d.box(pos,top+47,cell,39,11,selected?TINT:over?EDGE:BG);
            d.mid(modes[i],pos+cell/2,top+72,14,true,selected?PURPLE:SOFT);
        }
        d.box(left,top+101,inner,1,0,EDGE);
        d.text("自动加载项目截图和 GIF",left,top+141,14,true,TEXT);
        area(left,top+106,inner,59,a::togglePreviews);
        d.box(left+inner-45,top+122,45,25,13,a.state.previews?ACCENT:FAINT);
        d.dot(left+inner-(a.state.previews?13:32),top+134.5f,9.5f,WHITE);
        top+=191;
        List<String> info=d.wrap("配置密钥后，会将公开简介和文档节选发给 DeepSeek，生成中文说明和用法示例。密钥仅在本机加密保存。未配置时使用本机翻译。",inner,14,12);
        List<String> cost=d.wrap(a.state.prefetch?"每批约 20 个项目，优先生成正在看的卡片。未读项目也会计费，已有摘要直接复用。":
            "在卡片上停留约 0.65 秒后才生成摘要。已发出的请求仍会计费。",inner,13,10);
        float ph=219+info.size()*23+cost.size()*21;
        panel(x,top,cw,ph,19);
        d.icon("ai",left,top+24,23,PURPLE);d.text("DeepSeek 摘要",left+33,top+42,18,true,TEXT);
        String status=!a.summaries.blocked.isEmpty()?"已暂停":a.configured()?"已配置":"未配置";
        d.right(status,left+inner,top+41,13,true,!a.summaries.blocked.isEmpty()?RED:a.configured()?(a.dark?0xff6de0b6:0xff239574):SOFT);
        float ty=top+76;
        for(String s:info){d.text(s,left,ty,14,false,SOFT);ty+=23;}
        float half=(inner-8)/2;
        for(int i=0;i<2;i++){
            boolean batch=i==0,selected=batch==a.state.prefetch;
            float px=left+i*(half+8);
            boolean hover=area(px,ty,half,40,()->a.prefetch(batch));
            d.box(px,ty,half,40,11,selected?TINT:hover?EDGE:BG);
            d.mid(batch?"整批预生成":"停留时生成",px+half/2,ty+25,14,true,selected?PURPLE:SOFT);
            if(selected && half>124)d.icon("check",px+half/2-58,ty+12,16,PURPLE);
        }
        ty+=64;
        for(String s:cost){d.text(s,left,ty,13,false,SOFT);ty+=21;}
        button(left,ty+12,Math.min(176,inner-64),44,a.configured()?"更换密钥":"填写接口密钥","key",true,a::promptKey);
        if(a.configured()){
            area(left+inner-58,ty+12,58,44,a::clearKey);
            d.right("移除",left+inner,ty+39,14,true,RED);
        }
        top+=ph+18;
        boolean system=a.host.supportsSystemHosts();
        GitHubAccess access=a.api.access;
        Map<String,String> routes=access.current();
        List<String> lines=d.wrap("测速后优先直连 GitHub，失败时自动切回系统网络。应用内地址 6 小时后过期。",inner,13,6);
        float networkHeight=146+lines.size()*21+routes.size()*23+(system?77:0);
        panel(x,top,cw,networkHeight,18);
        d.text("GitHub 访问加速",left,top+33,17,true,TEXT);
        float sy=top+62;
        for(String s:lines){d.text(s,left,sy,13,false,SOFT);sy+=21;}
        String connectionStatus=routes.isEmpty() && access.status.startsWith("已导入") && !a.checking?"上次测速已过期，使用系统网络":a.networkMessage.isEmpty()?access.status:a.networkMessage;
        d.text(d.fit(connectionStatus,inner,13,true),left,sy+5,13,true,PURPLE);sy+=19;
        for(Map.Entry<String,String> entry:routes.entrySet()){
            Integer ms=access.latency.get(entry.getKey());
            String value=entry.getValue()+(ms==null?"":" · "+ms+" ms");
            d.text(d.fit(entry.getKey(),inner-d.width(value,12,false)-9,12,false),left,sy+13,12,false,SOFT);
            d.right(value,left+inner,sy+13,12,false,TEXT);sy+=23;
        }
        float cellWidth=(inner-8)/2;
        button(left,sy+5,cellWidth,39,a.checking?"处理中…":"测速并导入","",true,()->a.network(0));
        button(left+cellWidth+8,sy+5,cellWidth,39,"清除应用地址","",false,()->a.network(1));
        if(system){
            d.text("可选 · 系统 hosts 持续生效，需管理员授权",left,sy+70,13,false,SOFT);
            button(left,sy+82,cellWidth,39,"写入系统 hosts","",false,()->a.network(2));
            button(left+cellWidth+8,sy+82,cellWidth,39,"撤销系统修改","",false,()->a.network(3));
        }
        top+=networkHeight+18;
        for(int j=0;j<3;j++){
            boolean pref=j==0;
            boolean over=area(x,top,cw,89,pref?()->a.go(TAGS):j==1?()->a.go(HIDDEN):a::clearHistory);
            d.box(x,top,cw,89,18,over?TINT:PANEL);
            d.icon(pref?"sliders":j==1?"hide":"history",left,top+22,21,PURPLE);
            d.text(pref?"兴趣标签":j==1?"屏蔽管理":"清空浏览记录",left+31,top+39,16,true,TEXT);
            String hint=pref?(a.state.tags.isEmpty()?"按浏览偏好推荐":Chinese.labels(a.state.tags)):
                    j==1?"已屏蔽 "+a.state.blocked.size()+" 个项目，点击管理":"已记录 "+a.state.history.size()+" 个项目，仅保存在本机";
            d.text(d.fit(hint,inner-30,13,false),left,top+65,13,false,SOFT);
            d.icon("right",left+inner-17,top+34,18,SOFT);
            top+=102;
        }
        d.mid("GitHubEverywhere  2.0.0",x+cw/2,top+32,13,false,FAINT);
        return top+58;
    }

    float detail(){
        Project p=a.detail;
        float top=y-a.scroll, pad=phone?18:30, left=x+pad, inner=cw-2*pad;
        String ai=a.state.summary(p);
        String message=a.display(p);
        List<String> examples=exampleLines(message,inner);
        List<String> body=d.wrap(message.split("\n",2)[0],inner,16,100);
        List<String> names=d.wrap(p.name,inner,20,8);
        boolean fromDocs=ai==null && a.state.guides.containsKey(p.translationId());
        List<String> original=ai==null && !fromDocs?Collections.emptyList():d.wrap(a.state.intro(p),inner,15,100);
        Set<String> labels=new LinkedHashSet<>();
        for(String tag:p.topics)if(Chinese.known(tag) || a.state.translatedTags.containsKey(tag) || a.state.tags.contains(tag))
            labels.add(a.state.topic(tag));
        List<String> topics=d.wrap(String.join("  ·  ",labels),inner,14,60);
        float content=top+27;
        int picture=mediaHeight(p,inner);
        float size=334+picture+body.size()*27+names.size()*28+topics.size()*23+exampleHeight(examples)+(original.isEmpty()?0:50+original.size()*25);
        panel(x,top,cw,size,20);
        for(String line:names){d.text(line,left,content+16,20,false,TEXT);content+=28;}
        stats(p,left,content+25,inner);content+=58;
        String nums=p.stars<0?"暂未获取项目数据":String.format(Locale.ROOT,"%,d 星标   ·   %,d 派生   ·   %s",p.stars,p.forks,p.license);
        d.text(d.fit(nums,inner,13,false),left,content,13,false,SOFT);
        content+=33;
        updated(p,left,content,inner);content+=34;
        for(String line:topics){d.text(line,left,content,14,false,PURPLE);content+=23;}
        if(picture>0){media(p,left,content-7,inner,picture-11);content+=picture;}
        content+=20;
        summaryLabel(p,left,content,inner);content+=33;
        for(String line:body){d.text(line,left,content,16,false,TEXT);content+=27;}
        example(left,content-5,inner,examples);
        content+=exampleHeight(examples);
        if(!original.isEmpty()){
            d.text("作者简介（中文）",left,content+14,15,true,SOFT);content+=45;
            for(String line:original){d.text(line,left,content,15,false,SOFT);content+=25;}
        }
        area(left,content+2,inner,34,()->a.host.open(p.url()));
        d.text(d.fit(p.url(),inner,14,false),left,content+25,14,false,PURPLE);
        actions(p,left,content+49,inner,46);
        return top+size;
    }
}
