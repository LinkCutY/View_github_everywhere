package everywhere;

import java.util.*;
import static everywhere.App.*;

final class FeedViews {
    final Screen u;
    final App a;
    final State s;
    final ReaderMode r;
    Ink d;
    float x,y,w,h;
    float originX,originY,offset;
    boolean started,dragging,horizontal;
    int anim;
    long wheelTime;
    FeedViews(Screen ui){
        u=ui;a=u.a;s=a.state;r=a.reader;
    }
    void start(float px,float py){
        started=r.single() && a.current()!=null && px>=u.x && px<u.x+u.cw && py>=u.y && py<u.bottom;
        dragging=false;
        originX=px;originY=py;
        offset=0;anim++;
    }
    boolean move(float px,float py){
        if(!started || !r.single())return false;
        float dx=px-originX,dy=py-originY;
        if(!dragging){
            if(Math.max(Math.abs(dx),Math.abs(dy))<6)return true;
            dragging=true;horizontal=Math.abs(dx)>Math.abs(dy);
        }
        float dist=horizontal?dx:dy;
        float span=horizontal?w:h;
        offset=Math.max(-span,Math.min(span,dist));
        if(!r.canTurn(dist<0?1:-1,horizontal))offset*=.22f;
        a.host.draw();
        return true;
    }
    boolean release(float px,float py,boolean cancel){
        boolean active=dragging&&started&&r.single();
        started=dragging=false;
        if(!active){offset=0;return false;}
        float dist=horizontal?px-originX:py-originY;
        float span=horizontal?w:h;
        int direction=dist<0?1:-1;
        if(!cancel && Math.abs(dist)>=Math.min(40,span*.115f) && r.turn(direction,horizontal)){
            offset=direction*Math.min(span*.38f,Math.max(0,span-Math.abs(offset)));
        }
        settle(++anim,offset,1);
        return true;
    }
    private void settle(int token,float from,int frame){
        if(token!=anim)return;
        float t=1-frame/9f;
        offset=r.single()?from*t*t*t:0;
        if(frame<9 && !a.closed && Math.abs(offset)>.3f)a.host.post(()->settle(token,from,frame+1),15);
        else offset=0;
        a.host.draw();
    }
    void step(int direction,boolean across){
        if(r.turn(direction,across)){
            horizontal=across;
            settle(++anim,direction*(across?w:h)*.16f,1);
        }
    }
    void wheel(double rotation,boolean across){
        long now=System.nanoTime();
        if(rotation!=0 && (wheelTime==0 || now-wheelTime>175000000L)){wheelTime=now;step(rotation<0?-1:1,across);}
    }
    void menu(){
        Ink ink=u.d;
        u.hits.clear();
        u.area(0,0,u.w,u.h,()->{r.menu=false;a.host.draw();});
        ink.box(0,0,u.w,u.h,0,0x71090a11);
        boolean phone=u.phone;
        float width=phone?u.w:310,left=phone?0:u.x+u.cw-width;
        float top=phone?u.y:u.y-52;
        ink.box(left,top,width,phone?188:114,0,u.PANEL);
        ink.text("浏览视图",left+18,top+29,15,true,u.TEXT);
        String count=u.progress();
        if(a.summaries.enabled() && s.prefetch && a.current()!=null)
            count="摘要 "+a.summaryCount()+"/"+(a.end-a.start)+"    "+count;
        ink.right(count,left+width-18,top+29,13,false,u.SOFT);
        float cell=width/3;
        for(int i=0;i<3;i++){
            int id=i;
            float cx=left+(i+.5f)*cell;
            boolean checked=s.options.view==i;
            boolean over=u.area(cx-cell/2,top+39,cell,68,()->r.select(id));
            int color=checked||over?u.PURPLE:u.SOFT;
            ink.icon(ReaderMode.ICONS[i],cx-11,top+48,22,color);
            ink.mid(ReaderMode.NAMES[i],cx,top+92,14,checked,color);
        }
        if(!phone)return;
        ink.box(16,top+107,width-32,1,0,u.EDGE);
        String[] icons={"calendar","sliders","ai","expand","refresh"};
        String[] labels={"时间","兴趣","AI 搜索","沉浸","换一批"};
        Runnable[] tasks={()->a.go(DATES),()->a.go(TAGS),a::promptSmart,a.extra::immersion,()->a.load(false)};
        int countTools=a.daily()?4:5;
        cell=width/countTools;
        for(int i=0;i<countTools;i++){
            Runnable action=tasks[i];
            u.area(i*cell,top+109,cell,78,()->{r.menu=false;a.host.draw();action.run();});
            int color=i==0&&s.after>0?u.PURPLE:u.BODY;
            float cx=(i+.5f)*cell;
            ink.icon(icons[i],cx-10,top+123,20,color);
            ink.mid(labels[i],cx,top+166,13,false,color);
        }
    }
    void render(){
        d=u.d;x=u.x;y=u.y;w=u.cw;h=u.bottom-y;
        u.scrollStart=y;u.scrollEnd=u.bottom;
        if(u.phone && s.options.view==1){y=0;h=u.bottom;}
        d.save();d.clip(x,y,w,h,0);
        if(s.options.view==2)grid();
        else{
            a.requestMore=false;
            s.firstCard=s.position;s.cardOffset=0;
            single(s.position,s.sheet,offset,true);
            if(offset!=0){
                int dir=offset<0?1:-1;
                if(r.canTurn(dir,horizontal)){
                    int hits=u.hits.size();
                    single(s.position+(horizontal?0:dir),horizontal?s.sheet+dir:0,offset+dir*(horizontal?w:h),false);
                    u.hits.subList(hits,u.hits.size()).clear();
                }
            }
        }
        d.restore();u.scrollStart=0;u.scrollEnd=u.h;
    }
    String sentence(Project p){
        String msg=a.display(p);
        int stop=msg.indexOf('。');
        if(stop>=0)msg=msg.substring(0,stop+1);
        return msg.split("\\n",2)[0];
    }
    // Heights are independent of asynchronous translations and screenshots. A
    // late image can replace its cover without moving the rest of the feed.
    private int[] tops=new int[0],lanes=new int[0],covers=new int[0];
    void grid(){
        int columns=u.phone?(w>=535?3:2):Math.max(2,(int)((w+12)/225));
        int count=s.feed.size(),density=s.options.density-1;
        int gap=(u.phone?5:12)+density*2;
        int body=(u.phone?15:16)+s.options.textDelta();
        int caption=2*(body+6)+46+density*6;
        float width=(w-gap*(columns-1))/columns;
        if(tops.length<count){
            int n=count+20;
            tops=new int[n];lanes=new int[n];covers=new int[n];
        }
        int[] next=new int[columns];
        int end=0;
        for(int i=0;i<count;i++){
            int lane=0;
            for(int j=1;j<columns;j++)if(next[j]<next[lane])lane=j;
            tops[i]=next[lane];lanes[i]=lane;
            int variant=(i*7+i/3)%4;
            covers[i]=s.options.picture==0?69:Math.round(width*(.77f+variant*.102f));
            next[lane]+=covers[i]+caption+gap;
            end=Math.max(end,next[lane]);
        }
        int limit=Math.max(0,end+44-(int)h);
        int pos=Math.max(0,Math.min(limit,tops[Math.min(Math.max(s.firstCard,0),count-1)]+s.cardOffset));
        int first=0;
        for(int i=1;i<count && tops[i]<=pos;i++)if(tops[i]>tops[first])first=i;
        boolean moved=s.firstCard!=first;
        s.firstCard=first;s.cardOffset=pos-tops[first];
        if(tops[s.position]>=pos+h || tops[s.position]+covers[s.position]+caption<=pos ||
                moved && pos<limit && tops[s.position]>pos)a.reading(first);
        r.visible=columns*(2+(int)(h/(width*.77f+caption)));
        if(moved)a.translateVisible();
        if(a.requestMore && pos+width+caption>=limit && !a.loading && !a.daily())a.append();
        a.requestMore=false;
        for(int i=0;i<count && tops[i]<pos+h;i++){
            if(tops[i]+covers[i]+caption<=pos)continue;
            float left=x+lanes[i]*(width+gap),top=y+tops[i]-pos;
            tile(i,left,top,width,covers[i],caption,body);
        }
        if(end-pos<h){
            String tip=a.daily()?"今日精选已读完":a.loading?"正在加载…":a.error.isEmpty()?"继续加载":"重试加载";
            d.mid(tip,x+w/2,y+end-pos+22,14,false,u.SOFT);
            if(!a.daily())u.area(x,y+end-pos,w,44,a::append);
        }
    }

    void tile(int index,float left,float top,float width,float art,float caption,int body){
        Project p=s.feed.get(index);
        boolean hover=u.area(left,top,width,art+caption,()->{a.reading(index);a.show(p);});
        u.cards.put(p,new Screen.Hit(left,top,width,art+caption,null));
        float margin=width<165?8:11,tx=left+margin,span=width-2*margin;
        float edge=top+art;
        PreviewCache.Picture photo=a.previews.get(p);
        if(s.options.picture==0)d.box(left,top,width,art,0,0xff272836);
        else if(photo==null)Sky.poster(d,left,top,width,art,p);
        else{
            float scale=Math.max(width/photo.width,art/photo.height);
            float pw=photo.width*scale,ph=photo.height*scale;
            d.save();d.clip(left,top,width,art,0);
            d.picture(photo,left+(width-pw)/2,top+(art-ph)/2,pw,ph);
            d.restore();
            if(photo.motion)a.previews.animate();
        }
        d.gradient(left,top,width,42,0x8a090c16,0x00090c16);
        d.gradient(left,edge-art*.46f,width,art*.46f,0x00070a16,0xdf070a16);
        int title=u.phone?19:22;
        while(title>14 && d.width(p.title(),title,true)>span)title--;
        d.text(d.fit(p.title(),span,title,true),tx,edge-12,title,true,Screen.WHITE);
        boolean saved=a.saved(p);
        boolean mark=u.area(left+width-44,top,44,44,()->a.favorite(p));
        d.icon(saved?"marked":"saved",left+width-32,top+11,21,saved||mark?0xffffd167:Screen.WHITE);
        if(!p.language.isEmpty()){
            d.dot(tx+4,top+21,4,Screen.languageColor(p.language));
            d.text(d.fit(p.language,span-44,12,false),tx+13,top+25,12,false,Screen.WHITE);
        }
        float baseline=edge+body+8;
        for(String part:d.wrap(sentence(p),span,body,2)){
            d.text(part,tx,baseline,body,false,hover?u.PURPLE:u.TEXT);
            baseline+=body+6;
        }
        float footer=edge+caption-13;
        String stars=Screen.number(p.stars);
        float starX=tx+span-d.width(stars,12,false)-18;
        d.icon("star",starX,footer-12,14,u.FAINT);
        d.right(stars,tx+span,footer,12,false,u.SOFT);
        d.text(d.fit("@"+p.owner(),starX-tx-5,12,false),tx,footer,12,false,u.SOFT);
        if(hover||!u.phone && index==s.position)d.box(left,edge-3,width,3,0,u.ACCENT);
    }

    private static final int WHITE=Screen.WHITE,MUTED=0xffd4d4dc,BASE=0xff0e0e14;
    private void single(int index,int sheet,float shift,boolean current){
        Project p=s.feed.get(index);
        float left=x+(horizontal?shift:0),top=y+(horizontal?0:shift),bottom=top+h;
        if(current)u.cards.put(p,new Screen.Hit(x,u.y,w,u.bottom-u.y,null));
        d.save();d.clip(left,top,w,h,0);
        float inset=u.phone?u.y:0,space=h-inset;
        boolean compact=space<300;
        float pad=u.phone?17:32,tx=left+pad,rail=left+w-(u.phone?30:40);
        float width=compact?w-2*pad:rail-tx-(u.phone?39:54);
        int fs=(u.phone?16:18)+s.options.textDelta();
        int step=fs+(compact?6:9)+2*(s.options.density-1);
        int title=compact?19:u.phone?28:36;
        float titleWidth=compact?width-84:width;
        while(title>18 && d.width(p.title(),title,true)>titleWidth)title--;
        int reserved=compact?99:151+title;
        int capacity=Math.max(1,Math.min(u.phone?5:8,(int)((space-reserved)/step)));
        List<String> lines=new ArrayList<>();
        int example=-1;
        for(String paragraph:a.display(p).split("\\n")){
            if(!lines.isEmpty()){example=lines.size();paragraph="例如，"+paragraph;}
            lines.addAll(d.wrap(paragraph,width,fs,1000));
        }
        int textPages=Math.max(1,(lines.size()+capacity-1)/capacity);
        int split=(lines.size()+textPages-1)/textPages;
        if(textPages==2 && example>0 && example<=capacity && lines.size()-example<=capacity)split=example;
        PreviewCache.Picture picture=a.previews.get(p);
        int longest=Math.max(split,lines.size()-(textPages-1)*split);
        float spare=space-reserved-longest*step;
        boolean inline=!compact && picture!=null && spare>116;
        int pages=textPages+(picture!=null&&!inline?1:0);
        sheet=Math.max(0,Math.min(sheet,pages-1));
        if(current){r.sheets=pages;s.sheet=sheet;}
        boolean imagePage=sheet>=textPages;
        int from=sheet*split,to=sheet==textPages-1?lines.size():(sheet+1)*split;
        float pager=bottom-26;
        float headline=compact?top+inset+31:bottom-93-(imagePage?0:to-from)*step;
        float ownerY=headline-title-7;
        float pitch=Math.min(73,(space-18)/5),last=bottom-47;

        d.box(left,top,w,h,0,BASE);
        if(s.options.picture!=0 && !imagePage && !inline && !compact){
            float art=Math.min(h,Math.max(h*.59f,headline-top+22));
            Sky.poster(d,left,top,w,art,p);
            float fade=Math.min(art*.58f,Math.max(0,ownerY-top-100));
            d.gradient(left,top+fade,w,art-fade+1,0x000e0e14,BASE);
            d.horizontalGradient(rail-48,top,left+w-rail+48,h,0x00090a10,0x50090a10);
        }
        if(u.phone)d.gradient(left,top,w,inset+22,0xb507080e,0x0007080e);
        if(compact){
            d.text(d.fit(p.title(),titleWidth,title,true),tx,headline,title,true,WHITE);
            u.area(tx,top+inset,titleWidth,42,()->a.show(p));
            action("search","相似",left+w-49,top+inset+22,40,()->a.similar(p));
        }else{
            d.text(d.fit("@"+p.owner(),width,15,false),tx,ownerY,15,false,MUTED);
            d.text(d.fit(p.title(),titleWidth,title,true),tx,headline,title,true,WHITE);
            u.area(tx,ownerY-23,width,pager-ownerY-1,()->a.show(p));
        }
        if(imagePage||inline){
            float start=compact?headline+9:top+inset+12;
            float end=compact?pager-22:ownerY-38;
            float areaWidth=compact || end<=last-4.5f*pitch?w:rail-left-34;
            float limit=s.options.picture==2?115:s.options.picture==3?h*.75f:h*.58f;
            float ph=Math.min(end-start,Math.min(limit,areaWidth*picture.height/picture.width));
            if(ph>0)u.media(p,left,start+(end-start-ph)/2,areaWidth,ph);
        }
        if(!imagePage){
            float line=compact?headline+fs+8:headline+fs+13;
            for(int i=from;i<to;i++){
                d.text(lines.get(i),tx,line,fs,false,0xfff3f3f6);
                line+=step;
            }
            if(compact)u.area(tx,headline+8,width,pager-headline-28,()->a.show(p));
        }
        if(!compact){
            metrics(p,tx,bottom-63,width);
            boolean saved=a.saved(p);
            action(saved?"marked":"saved",saved?"已收藏":"收藏",rail,last-4*pitch,pitch,()->a.favorite(p));
            action("search","相似",rail,last-3*pitch,pitch,()->a.similar(p));
            action("feedback","反馈",rail,last-2*pitch,pitch,()->a.extra.pick(p,FEEDBACK));
            action("copy","复制",rail,last-pitch,pitch,()->a.host.copy(p.url()));
            action("open","GitHub",rail,last,pitch,()->a.host.open(p.url()));
            d.box(left,bottom-2,w,2,0,0x44ffffff);
            float progress=(s.position-a.start+1f)/Math.max(1,a.end-a.start);
            d.box(left,bottom-2,w*progress,2,0,0xe0ffffff);
        }
        pageControls(p,tx,width,pager,pages,sheet,compact);
        d.restore();
    }

    private void metrics(Project p,float left,float baseline,float width){
        String stars=Screen.number(p.stars),forks=Screen.number(p.forks);
        d.icon("star",left,baseline-13,16,0xffffce64);
        d.text(stars,left+21,baseline,14,false,WHITE);
        float pos=left+37+d.width(stars,14,false);
        d.icon("fork",pos,baseline-13,16,MUTED);
        d.text(forks,pos+20,baseline,14,false,WHITE);
        pos+=36+d.width(forks,14,false);
        if(!p.language.isEmpty() && left+width-pos>42){
            d.dot(pos+4,baseline-5,4,Screen.languageColor(p.language));
            d.text(d.fit(p.language,left+width-pos-15,14,false),pos+15,baseline,14,false,MUTED);
        }
    }

    private void action(String icon,String label,float cx,float cy,float pitch,Runnable task){
        boolean small=pitch<50;
        float hit=small?42:54;
        boolean over=u.area(cx-hit/2,cy-pitch/2,hit,pitch,task);
        int color=icon.equals("marked")?0xffffd165:over?0xffd0c7ff:WHITE;
        float size=small?20:26;
        d.icon(icon,cx-size/2,cy-size/2-7,size,color);
        d.mid(label,cx,cy+(small?15:21),small?11:12,false,color);
    }

    private void pageControls(Project p,float tx,float width,float cy,int pages,int sheet,boolean compact){
        int detail=u.area(tx-6,cy-22,64,44,()->a.show(p))?WHITE:MUTED;
        d.text("详情",tx,cy+5,14,true,detail);
        d.icon("right",tx+30,cy-8,15,detail);
        if(compact){
            float right=tx+width;
            u.area(right-53,cy-22,56,44,()->a.extra.pick(p,FEEDBACK));
            d.right("反馈",right,cy+5,14,false,MUTED);
            action("open","GitHub",tx+78,cy,40,()->a.host.open(p.url()));
            action("copy","复制",right-119,cy,40,()->a.host.copy(p.url()));
            action(a.saved(p)?"marked":"saved","收藏",right-76,cy,40,()->a.favorite(p));
        }
        if(pages>1){
            float mid=tx+width/2,dx=Math.min(53,(width-120)/2);
            d.mid((sheet+1)+" / "+pages,mid,cy+5,14,false,WHITE);
            for(int dir:new int[]{-1,1}){
                boolean on=sheet+dir>=0&&sheet+dir<pages;
                float cx=mid+dir*dx;
                d.icon(dir<0?"left":"right",cx-9,cy-9,18,on?WHITE:0xff63636b);
                if(on)u.area(cx-21,cy-22,42,44,()->step(dir,true));
            }
        }else if(!compact){
            String reason=a.extra.resurfaced.contains(p)?"重温":a.browse.reason(p,s);
            d.text(d.fit(reason,width-60,13,false),tx+59,cy+5,13,false,MUTED);
        }
    }
}
