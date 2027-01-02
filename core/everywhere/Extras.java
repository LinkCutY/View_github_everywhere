package everywhere;

import java.util.*;
import java.util.concurrent.ExecutorService;
import static everywhere.App.*;

final class Extras {
    final App app;
    final State state;
    final ExecutorService worker=App.worker(),reviewer=App.worker(),boards=App.worker();
    int period=7,rankingToken,returnPage,returnScroll,prefsParent,prefsScroll;
    int hiddenParent=SETTINGS,hiddenScroll;
    final Set<Project> resurfaced=new HashSet<>();
    long refreshTime,rankAfter;
    boolean ranking,immersive;
    String rankError="",folder="",reviewError="";
    Project target,graphFocus;
    Connections connections;
    final Deque<Project> graphPath=new ArrayDeque<>();
    List<Rising.Entry> board=new ArrayList<>();
    boolean classifying,localOnly;
    volatile int classificationId,reviewId;
    String pendingReview="",classMessage="";
    LinkedHashMap<Project,String> suggestions=new LinkedHashMap<>();
    final Set<String> omitted=new HashSet<>();
    static final String NONE="未分类";

    Extras(App app){this.app=app;state=app.state;}
    void close(){
        classificationId++;reviewId++;rankingToken++;
        worker.shutdownNow();reviewer.shutdownNow();boards.shutdownNow();
    }
    void draw(){app.host.draw();}
    void save(){app.persist();draw();}
    void preferences(){
        prefsParent=app.page;prefsScroll=app.scroll;app.go(PREFS);
    }
    boolean back(){
        if(app.page==PREFS){app.go(prefsParent);app.scroll=prefsScroll;return true;}
        if(app.page==FEEDBACK || app.page==PICK){
            Project p=target;target=null;
            if(returnPage==DETAIL)app.detail=p;
            app.go(returnPage);app.scroll=returnScroll;return true;
        }
        if(app.page==GRAPH && !graphPath.isEmpty()){
            graphFocus=graphPath.pop();app.go(GRAPH);return true;
        }
        if(app.page==FOLDERS || app.page==GRAPH || app.page==CLASSIFY){app.go(SAVED);return true;}
        if(app.page==HOME && immersive){immersion();return true;}
        return false;
    }
    void immersion(){
        immersive=!immersive;
        if(immersive && app.page!=HOME)app.go(HOME);
        draw();
    }
    void parameter(int index,int value){
        State.Options o=state.options;
        int v=Math.min(index==4?40:100,Math.max(0,value));
        switch(index){
            case 0:o.personal=v;break;case 1:o.exploration=v;break;
            case 2:o.small=v;break;case 3:o.diversity=v;break;case 4:o.revisit=v;break;
        }
        state.dailyKey="";app.saveSoon();draw();
    }
    void defaults(){
        State.Options o=state.options,fresh=new State.Options();
        o.personal=fresh.personal;o.exploration=fresh.exploration;o.diversity=fresh.diversity;
        o.revisit=fresh.revisit;o.small=fresh.small;state.dailyKey="";
        save();app.say("推荐参数已恢复");
    }
    void reading(int index,int choice){
        if(index==0)state.options.font=choice;
        if(index==1)state.options.density=choice;
        if(index==2){
            state.options.picture=choice;
            state.previews=choice!=0;
            if(!state.previews)app.previews.clear();
        }
        save();
    }
    void reroll(){
        app.query="";app.discovery=null;app.browse=Browse.home();app.previousStream=null;app.previousBrowse=null;
        app.reloadStream();
    }
    void openBoard(int days,boolean force){
        app.go(RISING);
        long now=System.currentTimeMillis(),after=state.after;
        if(!force && period==days && rankAfter==after && !board.isEmpty() && now-refreshTime<900000L)return;
        rankAfter=after;period=days;ranking=true;rankError="";board.clear();int token=++rankingToken;
        boards.execute(()->{
            List<Rising.Entry> items=new ArrayList<>();
            String error="";
            try{items.addAll(Rising.load(app.api,days,after,now));}
            catch(Api.Problem e){error=e.getMessage();}
            catch(Exception e){error="无法获取榜单，请稍后重试";}
            String issue=error;
            app.host.post(()->{
                if(token!=rankingToken||app.closed)return;
                board=items;refreshTime=now;ranking=false;rankError=issue;
                draw();
            },0);
        });
    }
    void pick(Project p,int dest){
        target=p;returnPage=app.page;returnScroll=app.scroll;
        app.go(dest);
    }
    void feedback(int type){
        Project p=target;
        if(p==null)return;
        back();
        if(type==2){app.block(p);return;}
        if(type==3){
            String owner=p.owner().toLowerCase(Locale.ROOT);
            if(!state.mutedOwners.add(owner)){
                state.mutedOwners.remove(owner);save();app.say("已恢复该作者");return;
            }
        }else{
            state.dismissed.removeIf(item->Feed.key(item).equals(Feed.key(p)));
            state.less.removeIf(item->Feed.key(item).equals(Feed.key(p)));
            State.push(type==0?state.dismissed:state.less,p);
        }
        app.removeRejected(p,type==3);
        app.say(type==3?"已屏蔽作者，可在设置里恢复":type==1?"以后将减少相似推荐":"不再推荐此项目，仍可搜索");
    }
    void filterFolder(String name){
        folder=name;app.savedTag="";app.go(SAVED);
    }
    void newFolder(boolean forProject){
        app.host.prompt("新建收藏夹","输入 1～24 个字的名称",false,t->{
            String name=t.trim();
            if(!State.folderName(name)){app.say("请换一个 1～24 字的名称");return;}
            if(state.folders.containsKey(name)){app.say("该收藏夹已存在");return;}
            state.folders.put(name,new LinkedHashSet<>());
            if(forProject && target!=null && app.saved(target))state.assign(name,target);
            save();app.say("已新建 "+name);
        });
    }
    void rename(String old){
        app.host.prompt("重命名收藏夹","当前名称  "+old,false,t->{
            String name=t.trim();
            if(!State.folderName(name)||state.folders.containsKey(name)){app.say("名称不可用或已存在");return;}
            if(!state.folders.containsKey(old))return;
            state.folders.put(name,state.folders.remove(old));
            if(folder.equals(old))folder=name;
            save();
        });
    }
    void deleteFolder(String name){
        app.host.confirm("删除收藏夹「"+name+"」？项目仍会保留在全部收藏里。",()->{
            state.folders.remove(name);
            if(folder.equals(name))folder="";
            save();
        });
    }
    void assign(String name){
        if(target==null || !app.saved(target))return;
        Set<String> items=state.folders.get(name);
        String key=Feed.key(target);
        if(items!=null && !items.remove(key))items.add(key);
        save();
    }
    void graph(Project p){
        graphPath.clear();
        graphFocus=p;app.go(GRAPH);
    }
    void neighbor(Project p){
        if(graphFocus!=null && !graphFocus.name.equalsIgnoreCase(p.name)){
            if(graphPath.isEmpty()||!graphPath.peek().name.equalsIgnoreCase(p.name)){
                graphPath.push(graphFocus);
                if(graphPath.size()>40)graphPath.removeLast();
            }else graphPath.pop();
        }
        graphFocus=p;app.go(GRAPH);
    }
    void chooseCenter(){
        app.host.prompt("查找图谱中心","输入已收藏的项目名或作者",false,t->{
            String query=t.trim().toLowerCase(Locale.ROOT);
            if(query.isEmpty())return;
            Project found=null;
            for(Project p:state.saved){
                if(Feed.key(p).equals(query)||p.title().equalsIgnoreCase(query)){graph(p);return;}
                if(found==null && Feed.key(p).contains(query))found=p;
            }
            if(found!=null)graph(found);else app.say("收藏中没有匹配项目");
        });
    }
    void evaluation(){
        if(state.options.evaluate){
            state.options.evaluate=false;cancelReview();save();
        }else{
            AIProvider provider=app.summaries.providerFor(AIProvider.Task.REVIEW);
            String model=provider==null?"默认模型":provider.label();
            app.host.confirm("开启后，首次打开详情时会把公开资料和 README 节选发给默认模型评分，可能计费。已有评价会复用。当前模型为 "+model+"。继续吗？",()->{
                state.options.evaluate=true;save();
                if(!app.summaries.enabled())app.say("请先在设置中启用 AI 模型");
            });
        }
    }
    void cancelReview(){reviewId++;pendingReview="";reviewError="";}
    void evaluate(Project p){evaluate(p,false);}
    void evaluate(Project p,boolean replace){
        AIProvider model=app.summaries.providerFor(AIProvider.Task.REVIEW);
        if(!state.options.evaluate||model==null||p.stars<0||(!replace && state.reviews.containsKey(p.version()))||pendingReview.equals(p.version()))return;
        int id=++reviewId;
        String version=p.version();pendingReview=version;reviewError="";draw();
        reviewer.execute(()->{
            if(id!=reviewId)return;
            String report="",error="";
            try{
                String context=app.api.evidence(p);
                if(id!=reviewId)return;
                report=app.api.review(p,context,model);
            }catch(Api.Problem e){error=e.getMessage();}
            catch(Exception e){error="评价暂不可用，请重试";}
            String result=report,issue=error;
            app.host.post(()->{
                if(app.closed||id!=reviewId||!state.options.evaluate)return;
                if(app.summaries.providerFor(AIProvider.Task.REVIEW)!=model){cancelReview();draw();return;}
                pendingReview="";reviewError=issue;
                if(!result.isEmpty()){
                    state.reviews.put(version,result);
                    if(state.reviews.size()>500)state.reviews.remove(state.reviews.keySet().iterator().next());
                    app.persist();
                }
                draw();
            },0);
        });
    }
    void cancelClasses(){classificationId++;classifying=false;}
    static String localFolder(Project p){
        String content=Browse.text(p);
        String[][] groups={{"人工智能","ai|llm|gpt|neural|machine learning|diffusion|agents?"},
          {"数据处理","database|sql|data|analytics|pandas|visualization"},{"系统运维","kubernetes|docker|nginx|server|linux|devops"},
          {"设计创作","design|image|graphics|animation|drawing"},{"学习资源","tutorial|learning|course|books?|awesome"},
          {"影音娱乐","media|music|video|games?"},{"效率办公","notes?|pdf|productivity|office|calendar|markdown"},
          {"开发工具","tools?|development|compiler|library|framework|api|sdk|ide|cli|git"}};
        for(String[] pair:groups)if(content.matches("(?s).*\\b(?:"+pair[1]+")\\b.*"))return pair[0];
        return "其他";
    }
    void classify(){
        if(classifying)return;
        List<Project> batch=new ArrayList<>();
        for(Project p:state.saved)if(state.memberships(p).isEmpty())batch.add(p);
        if(batch.isEmpty()){app.say("暂无未分类的收藏");return;}
        AIProvider model=app.summaries.providerFor(AIProvider.Task.CLASSIFY);
        boolean ai=model!=null;
        Runnable start=()->{
            if(app.closed || ai && model!=app.summaries.providerFor(AIProvider.Task.CLASSIFY))return;
            localOnly=!ai;classifying=true;classMessage="正在整理 "+batch.size()+" 个项目…";
            suggestions.clear();omitted.clear();int id=++classificationId;
            app.go(CLASSIFY);
            worker.execute(()->{
                int fallback=0;
                boolean available=ai;
                for(int i=0;i<batch.size();i+=12){
                    if(id!=classificationId)return;
                    List<Project> part=batch.subList(i,Math.min(i+12,batch.size()));
                    List<String> labels=new ArrayList<>();
                    if(available)try{labels.addAll(app.api.classify(part,model));}
                    catch(Api.Problem issue){if(issue instanceof AIHttp.CertificateProblem || issue.status==401 || issue.status==403 || issue.status==402 || issue.status==429)available=false;}
                    catch(Exception ignored){}
                    if(labels.size()!=part.size()){
                        labels.clear();fallback+=part.size();
                        for(Project p:part)labels.add(localFolder(p));
                    }
                    int count=fallback;
                    app.host.post(()->{
                        if(app.closed || id!=classificationId)return;
                        if(ai && model!=app.summaries.providerFor(AIProvider.Task.CLASSIFY)){
                            cancelClasses();suggestions.clear();omitted.clear();
                            classMessage="模型已变更或暂停，请重新分类";draw();return;
                        }
                        for(int j=0;j<part.size();j++)suggestions.put(part.get(j),labels.get(j));
                        classifying=suggestions.size()!=batch.size();
                        classMessage=classifying?"已整理 "+suggestions.size()+" / "+batch.size():
                                !ai?"未使用 AI，以下为本地关键词建议":count==batch.size()?"AI 暂不可用，已改用本地关键词建议":count>0?count+" 个项目使用本地建议，其余由 AI 分类":"AI 已完成分类，确认后保存";
                        draw();
                    },0);
                }
            });
        };
        if(!ai)start.run();
        else app.host.confirm("将把 "+batch.size()+" 个未分类项目的仓库名、简介和标签分批发给 "+model.label()+"，预计 "+((batch.size()+11)/12)+" 次请求，可能计费。已分类项目不受影响。继续吗？",start);
    }
    void applyClassification(){
        if(classifying)return;
        Map<String,String> versions=new HashMap<>();
        for(Project p:state.saved)versions.put(Feed.key(p),p.version());
        int count=0;
        for(Map.Entry<Project,String> entry:suggestions.entrySet()){
            Project p=entry.getKey();
            if(!omitted.contains(Feed.key(p)) && p.version().equals(versions.get(Feed.key(p))) && state.memberships(p).isEmpty()){
                state.assign(entry.getValue(),p);count++;
            }
        }
        suggestions.clear();omitted.clear();app.persist();app.go(FOLDERS);app.say("已归类 "+count+" 个项目");
    }
}
