package everywhere;

import java.util.List;

// The canvas, typography and hit testing are shared by Windows and Android.
final class AISettingsPanel {
    private final Screen ui;
    private final App app;
    private final ModelSettings models;
    private final Ink ink;
    private final float x,w,pad,left,inner,right;

    AISettingsPanel(Screen ui){
        this.ui=ui;app=ui.a;models=app.models;ink=ui.d;
        x=ui.x;w=ui.cw;pad=ui.phone?18:28;
        left=x+pad;inner=w-2*pad;right=left+inner;
    }
    private float lines(List<String> lines,float y,int color){
        for(String s:lines){ink.text(s,left,y,13,false,color);y+=21;}
        return y;
    }
    private String text(String s,float width,int size,boolean bold){return ink.fit(s,width,size,bold);}

    float overview(float top){
        ModelProfile active=models.active();
        boolean running=app.summaries.enabled();
        String state=running?"已启用":active==null?"未启用":"已暂停";
        List<String> help=ink.wrap(app.state.prefetch?
                "优先处理当前卡片。每批约 20 项，未读项目也可能计费。已有摘要直接复用。":
                "停留约 0.65 秒后请求当前项目。切换模式前已发送的请求仍可能计费。",inner,13,8);
        List<String> warning=ink.wrap(app.summaries.blocked,inner,13,5);
        float height=220+21*(help.size()+warning.size());
        ui.panel(x,top,w,height,19);
        ink.icon("ai",left,top+19,22,ui.PURPLE);
        ink.text("AI 模型与摘要",left+31,top+37,17,true,ui.TEXT);
        ink.right(state,right,top+36,13,true,running?ui.PURPLE:active==null?ui.SOFT:ui.RED);
        String label=active==null?"使用本机翻译和文档提取":active.label();
        ink.text(text(label,inner,14,false),left,top+66,14,false,ui.SOFT);
        float y=lines(warning,top+89,ui.RED)-5;
        float half=(inner-8)/2;
        for(int i=0;i<2;i++){
            boolean batch=i==0,chosen=batch==app.state.prefetch;
            float pos=left+i*(half+8);
            boolean hover=ui.area(pos,y,half,40,()->app.prefetch(batch));
            ink.box(pos,y,half,40,11,chosen?ui.TINT:hover?ui.EDGE:ui.BG);
            ink.mid(batch?"整批预生成":"停留时生成",pos+half/2,y+25,14,true,chosen?ui.PURPLE:ui.SOFT);
            if(chosen && half>135)ink.icon("check",pos+half/2-62,y+12,16,ui.PURPLE);
        }
        y=lines(help,y+65,ui.SOFT);
        ui.button(left,y+3,inner,44,"管理模型","sliders",true,()->app.go(App.MODELS));
        return top+height+18;
    }

    float paint(){
        float top=ui.y-app.scroll;
        if(models.choices!=null)return choices(top);
        return models.draft==null?profiles(top):editor(top);
    }
    private float profiles(float top){
        ModelProfile active=models.active();
        List<String> help=ink.wrap("默认模型用于摘要、搜索和标签联想。使用时会发送公开项目资料或你提交的需求。密钥由本机系统加密保存。",inner,13,9);
        float height=250+help.size()*21;
        ui.panel(x,top,w,height,18);
        ink.text("添加模型",left,top+35,17,true,ui.TEXT);
        if(active!=null)link("停用 AI",right,top+34,ui.PURPLE,models::disable);
        float y=lines(help,top+62,ui.SOFT)+3;
        for(ModelProfile.Kind kind:ModelProfile.Kind.values()){
            boolean hover=ui.area(left,y,inner,50,()->models.edit(new ModelProfile(kind)));
            ink.box(left,y,inner,50,12,hover?ui.HOVER:ui.TINT);
            ink.icon("plus",left+13,y+16,18,ui.PURPLE);
            ink.text(kind.title,left+40,y+31,15,true,ui.PURPLE);
            String hint=kind==ModelProfile.Kind.DEEPSEEK?"官方接口":kind==ModelProfile.Kind.OLLAMA?"本机服务":"自定义地址";
            ink.right(hint,right-14,y+30,12,false,ui.SOFT);
            y+=57;
        }
        top+=height+34;
        ink.text("已保存的配置",x+3,top,16,true,ui.TEXT);
        ink.right(app.state.models.size()+" 项",x+w-4,top,13,false,ui.SOFT);
        top+=16;
        if(app.state.models.isEmpty()){
            ink.mid("选择上方服务，添加第一个模型",x+w/2,top+35,14,false,ui.SOFT);
            return top+64;
        }
        for(ModelProfile p:app.state.models){
            boolean current=p==active;
            if(top+108>ui.y && top<ui.bottom){
                ui.panel(x,top,w,108,16);
                if(current)ink.box(x+1,top+18,4,72,2,ui.ACCENT);
                ink.text(text(p.model,inner-90,16,true),left,top+29,16,true,ui.TEXT);
                ink.text(text(p.kind.title+" · "+p.base,inner,12,false),left,top+52,12,false,ui.SOFT);
                ink.text(p.parallelism+" 并发  ·  "+p.timeout+" 秒",left,top+84,13,false,ui.SOFT);
                link("编辑",right,top+29,ui.PURPLE,()->models.edit(p));
                if(current && app.summaries.enabled()){
                    ink.icon("check",right-60,top+70,17,ui.PURPLE);
                    ink.right("默认",right,top+84,14,true,ui.PURPLE);
                }else ui.button(right-94,top+62,94,36,current?"重新启用":"设为默认","",false,()->models.activate(p));
            }
            top+=120;
        }
        return top;
    }
    private void link(String label,float end,float baseline,int c,Runnable task){
        float width=ink.width(label,14,true);
        boolean hover=ui.area(end-width-10,baseline-25,width+20,40,task);
        ink.right(label,end,baseline,14,true,hover?ui.TEXT:c);
    }
    private void field(float top,String caption,String value,Runnable edit){
        ink.text(caption,left,top+15,13,true,ui.SOFT);
        boolean hover=edit!=null && ui.area(left,top+24,inner,43,edit);
        ink.box(left,top+24,inner,43,11,hover?ui.TINT:ui.BG);
        ink.text(text(value,inner-(edit==null?24:49),14,false),left+12,top+51,14,false,ui.TEXT);
        if(edit!=null)ink.icon("edit",right-30,top+37,17,ui.PURPLE);
    }
    private float editor(float top){
        ModelProfile p=models.draft;
        boolean locked=p.kind==ModelProfile.Kind.DEEPSEEK;
        String note=locked?"官方地址固定。填写密钥后，可获取模型列表或手动输入名称。":
                p.kind==ModelProfile.Kind.OLLAMA?"本机可用 127.0.0.1，无需密钥。安卓上的本机指手机自身。远端须用 HTTPS，地址不含 /api。":
                "填写含版本路径的 HTTPS 地址，不含 /chat/completions。更换地址后需重新填写密钥。";
        List<String> help=ink.wrap(note,inner,13,8);
        List<String> status=ink.wrap(models.status,inner,13,6);
        float height=444+21*(help.size()+status.size())+(p.local()?0:78);
        ui.panel(x,top,w,height,18);
        ink.icon("ai",left,top+17,22,ui.PURPLE);
        ink.text(p.kind.title,left+31,top+35,17,true,ui.TEXT);
        if(models.existing())link("删除",right,top+34,ui.RED,models::delete);
        float y=lines(help,top+61,ui.SOFT)+3;
        field(y,"基础地址",p.base,locked?null:models::address);
        y+=78;
        if(!p.local()){
            field(y,p.kind==ModelProfile.Kind.OLLAMA?"API 密钥（可选）":"API 密钥",
                    p.sealed.isEmpty()?"点击填写密钥":"已加密 · 点击更换",models::key);
            if(p.kind==ModelProfile.Kind.OLLAMA && !p.sealed.isEmpty())link("清除",right,y+15,ui.RED,models::removeKey);
            y+=78;
        }
        field(y,"模型名称",p.model.isEmpty()?"点击手动填写":p.model,models::model);
        link(models.busy()?"请求中…":"获取列表",right,y+15,ui.PURPLE,()->models.check(true));
        y+=82;
        float half=(inner-10)/2;
        for(int i=0;i<2;i++){
            boolean parallel=i==0;
            float pos=left+i*(half+10);
            ink.text(parallel?"摘要并发数":"请求超时",pos,y+14,13,true,ui.SOFT);
            boolean over=ui.area(pos,y+23,half,42,()->models.number(parallel));
            ink.box(pos,y+23,half,42,11,over?ui.TINT:ui.BG);
            ink.text(parallel?p.parallelism+" 个":p.timeout+" 秒",pos+12,y+50,14,true,ui.TEXT);
            ink.icon("edit",pos+half-30,y+35,17,ui.PURPLE);
        }
        y+=86;
        if(!status.isEmpty())y=lines(status,y+10,models.failed?ui.RED:ui.PURPLE)-4;
        ui.button(left,y,half,44,models.busy()?"请求中…":"测试连接","",false,()->models.check(false));
        ui.button(left+half+10,y,half,44,app.state.models.isEmpty()?"保存并启用":"保存配置","",true,models::save);
        ink.mid("返回将放弃未保存的更改",x+w/2,y+73,12,false,ui.SOFT);
        return Math.max(top+height,y+90);
    }
    private float choices(float y){
        ink.text(text(models.status,w-10,13,false),x+4,y+20,13,false,ui.SOFT);
        y+=36;
        for(String name:models.choices){
            if(y+49>ui.y && y<ui.bottom){
                boolean over=ui.area(x,y,w,49,()->models.choose(name));
                boolean selected=name.equals(models.draft.model);
                ink.box(x,y,w,49,10,over || selected?ui.TINT:ui.PANEL);
                ink.text(text(name,w-60,14,selected),x+15,y+30,14,selected,selected?ui.PURPLE:ui.TEXT);
                ink.icon(selected?"check":"right",x+w-32,y+15,18,ui.PURPLE);
            }
            y+=55;
        }
        return y;
    }
}
