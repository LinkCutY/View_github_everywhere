package everywhere;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutorService;

// All edits are isolated until Save. Listing and probing never change the running model.
final class ModelSettings {
    private final App app;
    private final ExecutorService worker=App.worker();
    private AIProvider probe;
    ModelProfile draft;
    List<String> choices;
    String status="";
    boolean failed;

    ModelSettings(App app){this.app=app;}
    ModelProfile active(){
        for(ModelProfile p:app.state.models)if(p.id.equals(app.state.defaultModel))return p;
        return null;
    }
    private AIProvider connect(ModelProfile p,boolean needModel)throws IOException{
        p.validate(needModel);
        return app.api.provider(p,p.unlock(app.host));
    }
    void restore(){
        ModelProfile p=active();
        if(p==null)return;
        try{app.summaries.reset(connect(p,true));}
        catch(IOException e){app.summaries.blocked=e.getMessage();app.say(e.getMessage());}
    }
    String title(){
        if(choices!=null)return "选择模型";
        if(draft==null)return "AI 模型";
        return existing()?"编辑配置":"添加配置";
    }
    boolean existing(){
        for(ModelProfile p:app.state.models)if(p.id.equals(draft.id))return true;
        return false;
    }
    boolean busy(){return probe!=null;}
    void close(){leave();worker.shutdownNow();}
    private void invalidate(){
        if(probe!=null)probe.cancel();
        probe=null;choices=null;status="";failed=false;
    }
    void leave(){invalidate();draft=null;}
    void edit(ModelProfile profile){
        invalidate();
        draft=new ModelProfile(profile);
        app.scroll=0;
        app.host.draw();
    }
    void back(){
        if(choices!=null)choices=null;
        else if(draft!=null)leave();
        else{app.go(App.SETTINGS);return;}
        app.scroll=0;
        app.host.draw();
    }
    private void report(String message,boolean error){
        status=message;failed=error;app.host.draw();
    }
    void address(){
        String hint=draft.kind==ModelProfile.Kind.OLLAMA?"地址不含 /api。仅本机可用 HTTP。":"填写 HTTPS 地址，含所需的 /v1 等路径。";
        app.host.edit("接口基础地址",hint+"更改地址会清除此配置的密钥。",draft.base,value->{
            String before=draft.base;
            try{draft.changeBase(value);}
            catch(IOException e){app.say(e.getMessage());return;}
            if(!before.equals(draft.base)){
                invalidate();
                if(!draft.local())app.say("地址已更改，原密钥已从草稿中移除");
                app.host.draw();
            }
        });
    }
    void key(){
        app.host.prompt("API 密钥","仅用于 "+draft.base,true,value->{
            try{draft.protect(app.host,value.trim());invalidate();app.host.draw();}
            catch(IOException e){app.say(e.getMessage());}
        });
    }
    void removeKey(){
        invalidate();draft.sealed="";app.host.draw();
    }
    void model(){
        app.host.edit("模型名称","填写服务提供的模型 ID，保留大小写和版本标签。",draft.model,this::choose);
    }
    void choose(String name){
        if(!ModelProfile.validModel(name.trim())){app.say("请检查模型名称");return;}
        draft.model=name.trim();
        if(choices!=null)app.scroll=0;
        invalidate();app.host.draw();
    }
    void route(int index){
        if(!draft.windowsDeepSeek())return;
        invalidate();
        draft.route=ModelProfile.Route.values()[index];
        app.host.draw();
    }
    void number(boolean parallel){
        String range=parallel?"1～5":"5～300";
        app.host.edit(parallel?"摘要并发数":"请求超时（秒）","可输入 "+range+" 的整数",
                String.valueOf(parallel?draft.parallelism:draft.timeout),value->{
            try{
                int n=Integer.parseInt(value.trim());
                if(parallel?n<1 || n>5:n<5 || n>300)throw new NumberFormatException();
                if(parallel)draft.parallelism=n;else draft.timeout=n;
                invalidate();app.host.draw();
            }catch(NumberFormatException e){app.say("请输入 "+range+" 的整数");}
        });
    }
    void save(){
        if(busy()){app.say("请等待当前请求结束");return;}
        ModelProfile p=new ModelProfile(draft);
        if(app.summaries.enabled() && p.sameSettings(active())){
            back();app.say("配置未变，继续使用当前模型");return;
        }
        boolean makeDefault=p.id.equals(app.state.defaultModel) || app.state.models.isEmpty();
        if(makeDefault){activate(p);return;}
        try{connect(p,true);}
        catch(IOException e){app.say(e.getMessage());return;}
        store(p);app.persist();back();app.say("已保存，默认模型未变");
    }
    private void store(ModelProfile profile){
        List<ModelProfile> all=app.state.models;
        for(int i=0;i<all.size();i++){
            if(all.get(i).id.equals(profile.id)){all.set(i,profile);return;}
        }
        all.add(profile);
    }
    void activate(ModelProfile p){
        AIProvider next;
        try{next=connect(p,true);}
        catch(IOException e){app.say(e.getMessage());return;}
        String cost=app.state.prefetch?"会立即为当前批次缺少摘要的项目发起请求，未读项目也可能计费。":
                "阅读时会生成缺少的摘要，可能计费。";
        app.host.confirm("将 "+p.label()+" 设为默认模型？\n"+p.base+"\n"+cost+"已有摘要会保留。",()->{
            store(p);
            app.state.defaultModel=p.id;
            leave();app.scroll=0;
            app.modelChanged(next);
            app.say("已启用 "+p.model);
        });
    }
    void disable(){
        app.host.confirm("停用 AI 并保留配置和摘要？已发送的请求仍可能计费。",()->{
            app.state.defaultModel="";
            app.modelChanged(null);
            app.say("已停用 AI");
        });
    }
    void delete(){
        ModelProfile p=draft;
        app.host.confirm("删除此配置及其密钥？已有摘要会保留。删除默认配置将停用 AI。",()->{
            app.state.models.removeIf(item->item.id.equals(p.id));
            leave();app.scroll=0;
            if(app.state.defaultModel.equals(p.id)){
                app.state.defaultModel="";
                app.modelChanged(null);
            }else app.persist();
            app.say("已删除配置");
        });
    }

    void check(boolean list){
        if(busy())return;
        AIProvider session;
        try{session=connect(draft,!list);}
        catch(IOException e){app.say(e.getMessage());return;}
        Runnable start=()->{
            probe=session;
            report(list?"正在获取模型列表…":"正在测试连接…",false);
            worker.execute(()->{
                if(list)fetchModels(session);else test(session);
            });
        };
        if(list)start.run();
        else app.host.confirm("向 "+draft.base+" 的 "+draft.model+" 发送一次简短测试请求，可能计费。继续吗？",start);
    }
    private void fetchModels(AIProvider session){
        long start=System.nanoTime();
        try{
            List<String> names=session.models();
            finish(session,start,names.isEmpty()?"列表为空，可手动填写模型":"已获取 "+names.size()+" 个模型",names.isEmpty(),names);
        }catch(Exception e){finish(session,start,error(e),true,null);}
    }
    private void test(AIProvider session){
        long start=System.nanoTime();
        try{
            JsonObject reply=session.complete(AIProvider.Task.TEST,"仅返回 {\"ok\":true}","连接测试");
            if(!reply.has("ok") || !reply.get("ok").isJsonPrimitive() || !reply.get("ok").getAsBoolean())
                throw new Api.Problem("连接成功，但模型未按要求返回 JSON",0);
            finish(session,start,"连接成功",false,null);
        }catch(Exception e){finish(session,start,error(e),true,null);}
    }
    private static String error(Exception error){
        return error instanceof Api.Problem?error.getMessage():"请求失败，请检查模型服务";
    }
    private void finish(AIProvider session,long start,String message,boolean error,List<String> result){
        long ms=(System.nanoTime()-start)/1_000_000L;
        app.host.post(()->{
            if(app.closed || session!=probe)return;
            probe=null;
            if(result!=null && !result.isEmpty()){choices=result;app.scroll=0;}
            report(message+" · "+ms+" ms",error);
        },0);
    }
}
