package everywhere;

import java.util.*;
import java.util.function.IntConsumer;
import static everywhere.App.*;

final class FeaturePages {
    final Screen ui;
    final App a;
    final Extras e;
    final State s;
    final Ink d;
    final float x,w,y,bottom;
    final int text,muted,accent,tint,border;
    FeaturePages(Screen ui){
        this.ui=ui;a=ui.a;e=a.extra;s=a.state;d=ui.d;
        x=ui.x;w=ui.cw;y=ui.y-a.scroll;bottom=ui.bottom;
        text=ui.TEXT;muted=ui.SOFT;accent=ui.PURPLE;tint=ui.TINT;border=ui.EDGE;
    }
    float render(){
        switch(a.page){
            case PREFS:return preferences();
            case FOLDERS:case PICK:return folders();
            case CLASSIFY:return classify();
            case GRAPH:return graph();
            case RISING:return board();
            case FEEDBACK:return feedback();
            default:return y;
        }
    }
    void btn(float left,float top,float width,String title,boolean solid,Runnable action){
        ui.button(left,top,width,40,title,"",solid,action);
    }
    float description(String value,float top){
        for(String line:d.wrap(value,w-10,13,10)){
            d.text(line,x+4,top+18,13,false,muted);top+=21;
        }
        return top+12;
    }
    float section(String title,float top){
        d.text(title,x+3,top+23,17,true,text);return top+37;
    }
    float choices(String[] labels,int selected,float top,IntConsumer action){
        String[] icons=labels==ReaderMode.NAMES?ReaderMode.ICONS:null;
        ui.segments(x,top,w,labels,icons,selected,action);
        return top+56;
    }
    float preferences(){
        State.Options o=s.options;
        float ty=ui.group(y,"推荐偏好");
        String[] names={"个性化程度","探索其他领域","低星项目（少于 100 星）","减少相似内容","重看历史项目"};
        int[] numbers={o.personal,o.exploration,o.small,o.diversity,o.revisit};
        for(int i=0;i<5;i++){
            int value=numbers[i],index=i,limit=i==4?40:100;
            d.text(names[i],x,ty+24,15,false,text);
            d.right(value+"%",x+w,ty+24,15,true,accent);
            float left=x+43,length=w-86,center=ty+46;
            ui.sliders.add(new Screen.Hit(left,center-17,length,34,null));
            float mark=left+length*value/limit;
            d.box(left,center-2,length,4,2,border);
            d.box(left,center-2,mark-left,4,2,accent);
            d.dot(mark,center,8,ui.ACCENT);d.dot(mark,center,3,Screen.WHITE);
            for(int j=0;j<=limit;j+=5){
                int v=j;
                float segment=length*5/limit;
                ui.area(left+length*j/limit-segment/2,center-16,segment,32,()->e.parameter(index,v));
            }
            for(int k:new int[]{-1,1}){
                float mx=k<0?x+15:x+w-15;
                ui.area(mx-19,center-18,38,36,()->e.parameter(index,value+k*5));
                d.mid(k<0?"−":"+",mx,center+6,20,false,muted);
            }
            ty+=65;
        }
        btn(x,ty,w/2,"恢复默认",false,e::defaults);
        btn(x+w/2,ty,w/2,"反馈管理",false,()->a.go(HIDDEN));
        ty=ui.group(ty+48,"阅读");
        ty=choices(ReaderMode.NAMES,o.view,ty,a.reader::select);
        ty=ui.choiceRow(ty,"字号",new String[]{"小","标准","大","特大"},o.font,v->e.reading(0,v));
        ty=ui.choiceRow(ty,"间距",new String[]{"紧凑","标准","宽松"},o.density,v->e.reading(1,v));
        ty=ui.choiceRow(ty,"图片",new String[]{"无图","标准","小图","大图"},s.previews?o.picture:0,v->e.reading(2,v));
        ty=ui.setting(ty,e.immersive?"退出沉浸模式":"沉浸模式","",e::immersion);
        ty=ui.toggle(ty,"AI 项目评价",o.evaluate,e::evaluation);
        return ty+18;
    }
    void rowBackground(float top,float height,boolean highlighted){
        if(highlighted)d.box(x,top,w,height,0,tint);
        d.box(x,top+height-1,w,1,0,border);
    }
    float row(float top,String title,String detail,Runnable action,int color){
        boolean hover=ui.area(x,top,w,77,action);
        rowBackground(top,77,hover);
        d.text(d.fit(title,w-55,15,true),x+17,top+29,15,true,color);
        d.text(d.fit(detail,w-54,13,false),x+17,top+55,13,false,muted);
        d.icon("right",x+w-32,top+29,17,muted);
        return top+77;
    }
    float feedback(){
        Project p=e.target;
        float top=description(p.name,y+4);
        top=row(top,"不感兴趣","从推荐和精选移除，仍可主动搜索",()->e.feedback(0),text);
        top=row(top,"减少此类推荐","减少相同标签或编程语言的推荐",()->e.feedback(1),text);
        boolean blocked=State.contains(s.blocked,p);
        top=row(top,blocked?"解除项目屏蔽":"屏蔽项目",blocked?"允许再次出现在搜索中":"从推荐、榜单和搜索中隐藏",()->e.feedback(2),ui.RED);
        boolean author=s.mutedOwners.contains(p.owner().toLowerCase(Locale.ROOT));
        top=row(top,(author?"恢复作者 · ":"屏蔽作者 · ")+p.owner(),"对这个作者的全部仓库生效",()->e.feedback(3),ui.RED);
        return description("保留收藏与历史，可在反馈管理中撤销。",top+6);
    }
    float hidden(float top){
        int count=s.blocked.size()+s.dismissed.size()+s.less.size()+s.mutedOwners.size();
        if(count==0)return description("暂无反馈",top+30);
        for(String name:s.mutedOwners){
            top=row(top,"屏蔽作者 · "+name,"点击恢复该作者",()->{s.mutedOwners.remove(name);e.save();a.say("已恢复作者");},text);
        }
        for(List<Project> group:Arrays.asList(s.dismissed,s.less,s.blocked)){
            String type=group==s.dismissed?"不感兴趣":group==s.less?"减少此类":"屏蔽项目";
            for(Project p:group){
                if(top+78>ui.y && top<bottom){
                    rowBackground(top,72,false);
                    d.text(d.fit(p.name,w-118,15,true),x+15,top+29,15,true,text);
                    d.text(type,x+15,top+52,13,false,muted);
                    btn(x+w-90,top+16,76,"撤销",false,()->{group.remove(p);e.save();a.say("已撤销反馈");});
                }
                top+=72;
            }
        }
        return top;
    }
    float board(){
        float top=choices(new String[]{"近 7 天","近 30 天","近 90 天"},e.period==7?0:e.period==30?1:2,y,i->e.openBoard(new int[]{7,30,90}[i],true));
        top=description("新建仓库按日均获星、更新活跃度和派生情况排序。",top+2);
        if(e.ranking)return description("正在获取 GitHub 项目…",top+32);
        if(!e.rankError.isEmpty())return description(e.rankError+"，点击右上角刷新",top+24);
        int rank=0;
        for(Rising.Entry item:e.board){
            Project p=item.project;
            if(s.hidden(p))continue;
            rank++;
            if(top+100>ui.y && top<bottom){
                boolean hover=ui.area(x,top,w,98,()->a.show(p));
                int color=rank<=3?accent:muted;
                rowBackground(top,98,hover);
                d.mid(""+rank,x+29,top+35,15,true,color);
                d.text(d.fit(p.name,w-114,15,true),x+56,top+32,15,true,text);
                ui.bookmark(p,x+w-28,top+27);
                String rate=item.rate<.05?"日均 <0.1 星":String.format(Locale.ROOT,"日均 +%.1f 星",item.rate);
                d.text(rate,x+16,top+62,15,true,accent);
                d.right("累计 "+Screen.number(p.stars)+" 星",x+w-15,top+62,13,false,muted);
                d.box(x+16,top+76,w-132,5,3,border);
                d.box(x+16,top+76,(float)((w-132)*Math.min(1,Math.sqrt(item.score/e.board.get(0).score))),5,3,ui.ACCENT);
                d.right("创建 "+item.age+" 天",x+w-15,top+83,12,false,muted);
            }
            top+=98;
            if(rank==20)break;
        }
        return rank==0?description("暂时没有符合当前筛选的项目",top+35):top;
    }

    float folders(){
        boolean picking=a.page==PICK;
        float top=y;
        if(picking)top=description(e.target.name+"  ·  可多选，自动保存",top);
        float half=(w-9)/2;
        btn(x,top,half,"＋ 新建收藏夹",true,()->e.newFolder(picking));
        btn(x+half+9,top,half,picking?"完成":"AI 自动分类",false,picking?a::back:e::classify);
        top+=54;
        if(!picking){
            int pending=0;
            for(Project p:s.saved)if(s.memberships(p).isEmpty())pending++;
            top=row(top,"全部收藏","共 "+s.saved.size()+" 个项目",()->e.filterFolder(""),text);
            top=row(top,"未分类",pending+" 个项目",()->e.filterFolder(Extras.NONE),text);
        }
        if(s.folders.isEmpty())return description("暂无收藏夹",top+16);
        for(String name:s.folders.keySet()){
            Set<String> projects=s.folders.get(name);
            if(top+72>ui.y && top<bottom){
                boolean selected=picking&&projects.contains(Feed.key(e.target));
                boolean hover=ui.area(x,top,w,72,()->{if(picking)e.assign(name);else e.filterFolder(name);});
                rowBackground(top,72,selected||hover);
                d.text(d.fit(name,w-(picking?70:140),16,true),x+16,top+29,16,true,selected?accent:text);
                d.text(projects.size()+" 个项目",x+16,top+52,13,false,muted);
                if(picking)d.icon(selected?"check":"plus",x+w-41,top+24,22,accent);
                else{
                    ui.area(x+w-118,top+11,60,49,()->e.rename(name));
                    d.mid("改名",x+w-86,top+41,13,true,accent);
                    ui.area(x+w-58,top+11,56,49,()->e.deleteFolder(name));
                    d.mid("删除",x+w-32,top+41,13,false,ui.RED);
                }
            }
            top+=72;
        }
        return top;
    }
    float classify(){
        float top=description(e.classMessage,y);
        if(!e.classifying){
            int count=e.suggestions.size()-e.omitted.size();
            float half=(w-10)/2;
            btn(x,top,half,e.omitted.isEmpty()?"全部取消":"全部选中",false,()->{
                if(!e.omitted.isEmpty())e.omitted.clear();
                else for(Project project:e.suggestions.keySet())e.omitted.add(Feed.key(project));
                e.draw();
            });
            btn(x+half+10,top,half,"应用 "+count+" 项",true,()->{if(count>0)e.applyClassification();else a.say("请先选择项目");});
            top+=51;
        }
        for(Map.Entry<Project,String> entry:e.suggestions.entrySet()){
            Project p=entry.getKey();
            String key=Feed.key(p);
            if(top+57>=ui.y && top<bottom){
                boolean omit=e.omitted.contains(key);
                ui.area(x,top,w,55,()->{if(!e.omitted.remove(key))e.omitted.add(key);e.draw();});
                rowBackground(top,55,false);
                d.box(x+12,top+17,21,21,6,omit?border:ui.ACCENT);
                if(!omit)d.icon("check",x+15,top+20,15,Screen.WHITE);
                float right=Math.min(w*.39f,144);
                d.text(d.fit(p.name,w-60-right,14,true),x+44,top+33,14,true,omit?muted:text);
                d.right(d.fit(entry.getValue(),right,13,true),x+w-14,top+33,13,true,omit?muted:accent);
            }
            top+=62;
        }
        return top;
    }
    float graph(){
        if(s.saved.isEmpty())return description("先收藏项目，再查看它们之间的联系。",y+30);
        if(e.connections==null){
            Project center=s.saved.get(0);
            if(e.graphFocus!=null)for(Project p:s.saved)if(p.name.equalsIgnoreCase(e.graphFocus.name)){center=p;break;}
            e.graphFocus=center;
            e.connections=new Connections(s,center);
        }
        Connections map=e.connections;
        float top=y;
        int fg=a.dark?0xfff4f4ee:0xff212926,dim=a.dark?0xffa4b1b1:0xff60726d;
        int paper=a.dark?0xff1a2024:0xffffffff;
        int focus=a.dark?0xfff2ab80:0xffb95328;
        int leaf=a.dark?0xff9bc6b7:0xff307161;
        int n=Math.min(6,map.links.size());
        int rowHeight=ui.phone?66:70;
        float body=top+71,span=Math.max(134,n*rowHeight);
        d.box(x,top,w,span+93,0,paper);
        ui.area(x,top,w,62,()->a.show(map.center));
        d.text(d.fit(map.center.name,w-96,16,true),x+17,top+35,16,true,fg);
        d.right("详情",x+w-35,top+34,13,false,dim);
        d.icon("right",x+w-32,top+20,18,dim);
        d.box(x+16,top+55,w-32,1,0,border);
        float start=x+w*.23f,end=x+w*.46f,midY=body+span/2;
        if(n>0){
            for(int j=0;j<n;j++){
                Connections.Link link=map.links.get(j);
                float strength=(float)Math.sqrt(link.strength/map.links.get(0).strength);
                float cy=body+span*(j+.5f)/n;
                float[] path=new float[66];
                for(int k=0;k<=32;k++){
                    float t=k/32f;
                    path[k*2]=start+(end-start)*t;
                    path[k*2+1]=midY+(cy-midY)*t*t*(3-2*t);
                }
                int alpha=(int)(45+85*strength);
                d.path(1+4*strength,(leaf&0xffffff)|(alpha<<24),path);
                boolean over=ui.area(end-15,cy-rowHeight/2,x+w-end+15,rowHeight,()->e.neighbor(link.to));
                d.dot(end,cy,4+3*strength,paper);d.dot(end,cy,2+3*strength,leaf);
                float pos=end+15,space=x+w-14-pos;
                int size=w<335?14:15;
                d.text(d.fit(link.to.title(),space,size,true),pos,cy-3,size,true,over?leaf:fg);
                String common=String.join(" · ",link.shared);
                if(d.width(common,12,false)>space && link.shared.size()>1){
                    String more=" +"+(link.shared.size()-1);
                    common=d.fit(link.shared.get(0),space-d.width(more,12,false),12,false)+more;
                }
                d.text(d.fit(common,space,12,false),pos,cy+17,12,false,dim);
            }
            d.dot(start,midY,10,paper);d.dot(start,midY,7,focus);
            float cx=x+(start-x)/2+1;
            d.mid(d.fit(map.center.title(),start-x-12,14,true),cx,midY-21,14,true,fg);
            d.mid(map.links.size()+" 项关联",cx,midY+25,11,false,dim);
            d.line(x+15,midY,start-12,midY,1.5f,focus);
            ui.area(x,midY-45,start-x+14,90,()->a.show(map.center));
        }else{
            d.mid("还没找到相同标签、收藏夹或语言",x+w/2,midY+5,14,false,dim);
        }
        top+=span+103;
        if(n<map.links.size())top=section("更多关联",top+4);
        for(int j=n;j<map.links.size();j++){
            Connections.Link link=map.links.get(j);
            if(top+80>ui.y&&top<bottom)row(top,link.to.name,String.join(" · ",link.shared),()->e.neighbor(link.to),text);
            top+=87;
        }
        if(map.links.size()<s.saved.size()-1){
            top=section("其他收藏",top);
            Set<String> linked=new HashSet<>();
            for(Connections.Link link:map.links)linked.add(Feed.key(link.to));
            for(Project p:s.saved){
                if(linked.contains(Feed.key(p))||p==map.center)continue;
                if(top+55>ui.y && top<bottom){
                    rowBackground(top,48,ui.area(x,top,w,48,()->e.neighbor(p)));
                    d.text(d.fit(p.name,w-56,14,true),x+14,top+30,14,true,text);
                    d.icon("right",x+w-29,top+16,16,muted);
                }
                top+=56;
            }
        }
        return top;
    }
    float review(Project p,float top){
        if(!s.options.evaluate)return top;
        String report=s.reviews.get(p.version());
        Review result=Review.from(report,p,System.currentTimeMillis());
        int fs=14+s.options.textDelta(),lh=fs+8;
        float left=x+18,right=x+w-18,width=w-36;
        int green=a.dark?0xff93cdbb:0xff23725e;
        if(result==null){
            boolean pending=e.pendingReview.equals(p.version());
            boolean allowed=a.summaries.enabled() && p.stars>=0 && !pending;
            List<String> lines=new ArrayList<>();
            if(report!=null && !report.startsWith("{")){
                String[] parts=report.split("\n"),labels={"适合谁","上手门槛","注意事项"};
                for(int i=0;i<Math.min(3,parts.length);i++)lines.addAll(d.wrap(labels[i]+"　"+parts[i],width,fs,40));
            }
            String prompt=p.stars<0?"请先在收藏里补全项目资料":pending?"正在阅读项目资料…":
                    !a.summaries.enabled()?"在设置中启用 AI 模型后可生成评分":
                    !e.reviewError.isEmpty()?e.reviewError+" · 点击重试":report==null?"点击生成项目评价":"为旧评价补充评分";
            List<String> status=d.wrap(prompt,width,14,5);
            int height=86+lines.size()*lh+status.size()*21;
            d.box(x,top,w,1,0,border);
            d.text("项目评价",left,top+31,17,true,text);
            float pos=top+60;
            for(String line:lines){d.text(line,left,pos,fs,false,text);pos+=lh;}
            if(allowed)ui.area(x,pos-22,w,42+status.size()*21,()->{
                if(report==null)e.evaluate(p);
                else{
                    AIProvider model=a.summaries.providerFor(AIProvider.Task.REVIEW);
                    if(model!=null)a.host.confirm("将重新调用 "+model.label()+" 评分，可能计费。成功后会更新旧评价。继续吗？",()->{
                        if(model==a.summaries.providerFor(AIProvider.Task.REVIEW))e.evaluate(p,true);
                    });
                }
            });
            for(String line:status){d.text(line,left,pos+6,14,true,allowed?green:muted);pos+=21;}
            return top+height+8;
        }
        List<List<String>> reasons=new ArrayList<>();
        int height=96;
        for(String reason:result.reasons){
            List<String> wrapped=d.wrap(reason,width,fs,30);
            reasons.add(wrapped);height+=46+lh*wrapped.size();
        }
        List<String> caution=d.wrap(result.risk,width,fs,30);
        List<String> foot=d.wrap("前三项由模型根据项目资料估计，更新按推送时间计算。有效项等权，缺项不计。",width,12,8);
        height+=77+caution.size()*lh+foot.size()*19;
        d.box(x,top,w,1,0,border);
        d.text("项目评价",left,top+34,18,true,text);
        d.text(d.fit(result.source.isEmpty()?"基于公开资料":result.source,width-116,12,false),left,top+57,12,false,muted);
        if(result.total>=0){
            d.right(""+result.total,right-44,top+53,37,true,green);
            d.right("/ 100",right,top+52,14,false,muted);
        }else d.right("评分资料不足",right,top+43,13,true,muted);
        d.box(left,top+77,width,1,0,border);
        float pos=top+105;
        for(int i=0;i<4;i++){
            int value=result.points[i];
            d.text(Review.DIMENSIONS[i],left,pos,14,true,text);
            float track=left+87,step=(width-137)/10;
            for(int j=0;j<10;j++)d.box(track+j*step,pos-9,step-2,7,1.6f,j<value?green:border);
            d.right(value<0?"缺项":value+" / 10",right,pos,12,true,value<0?muted:text);
            pos+=24;
            for(String line:reasons.get(i)){d.text(line,left,pos,fs,false,muted);pos+=lh;}
            pos+=22;
        }
        d.box(left,pos-20,width,1,0,border);
        d.text("使用前留意",left,pos+7,14,true,a.dark?0xffecac86:0xffa64824);
        pos+=33;
        for(String line:caution){d.text(line,left,pos,fs,false,text);pos+=lh;}
        pos+=10;
        for(String line:foot){d.text(line,left,pos,12,false,muted);pos+=19;}
        return top+height+8;
    }
}
