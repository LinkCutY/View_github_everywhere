package everywhere;

import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class App {
    static final int HOME=0, SAVED=1, HISTORY=2, SETTINGS=3, TAGS=4, DETAIL=5, CLOUD=6, HIDDEN=7, DATES=8,
            PREFS=9,FOLDERS=10,PICK=11,CLASSIFY=12,GRAPH=13,RISING=14,FEEDBACK=15,MODELS=16;
    final Extras extra;
    final ReaderMode reader=new ReaderMode(this);
    String query="",savedTag="",tagText="",tagHint="";
    State discovery;
    Browse browse=Browse.home(),previousBrowse;
    State previousStream;
    boolean dark,planning;
    final PreviewCache previews;
    PreviewCache.Picture zoom;
    Project zoomProject;
    boolean suggesting,importing,hydrating;
    private int suggestionId;
    final List<String> suggestions=new ArrayList<>();
    final ExecutorService topicWorker=worker(),files=worker(),metadata=worker();
    final Host host;
    final File directory;
    final Api api;
    final ExecutorService connection=worker();
    boolean checking;
    String networkMessage="";
    void network(int action){
        if(checking)return;
        final String hosts=GitHubAccess.hosts(api.access.current());
        if(action==2 && hosts.isEmpty()){say("请先检测可用地址");return;}
        Runnable run=()->{
            checking=true;networkMessage=action==0?"正在检测 HTTPS 连接…":"正在更新 hosts…";host.draw();
            connection.execute(()->{
                String message;
                try{
                    if(action==0){api.access.refresh();message=api.access.status;}
                    else if(action==1){api.access.replace(Collections.emptyMap());message="已清除应用内地址";}
                    else if(host.systemHosts(action==2?hosts:""))message=action==2?"已写入系统 hosts":"已撤销本应用的系统 hosts 记录";
                    else message="操作取消或已有冲突记录，系统文件未更新";
                }catch(Exception ex){message="操作未完成，请检查网络或文件权限";}
                String result=message;
                host.post(()->{if(closed)return;checking=false;networkMessage=result;previews.clear();host.draw();},0);
            });
        };
        if(action==0)host.confirm("将向系统 DNS 和阿里公共 DNS 查询 GitHub 域名，直连测试 HTTPS。新结果会替换上次的应用内地址。继续吗？",run);
        else if(action==2)host.confirm("这会影响本机所有应用，需管理员授权。仅替换本应用管理的记录，地址变动后请重新检测或撤销。继续吗？",run);
        else if(action==3)host.confirm("仅清除本应用写入的系统 hosts 记录，需要管理员授权。继续吗？",run);
        else run.run();
    }
    final State state;
    final ExecutorService feeds = worker(), disk = worker();
    final SummaryQueue summaries=new SummaryQueue(this);
    final ModelSettings models=new ModelSettings(this);
    final ExecutorService local = worker(), documents=worker();
    private final Set<String> checkedDocs=new HashSet<>();
    private Project waitingDoc;
    String readingDoc="";
    private Translator translator;
    private boolean unavailable;
    private String translating="";
    private final Set<String> untranslated=new HashSet<>();
    final LinkedHashSet<String> draft = new LinkedHashSet<>();
    int page, parent, tagParent, scroll, maxScroll, oldScroll, start, end;
    Project detail;
    boolean loading, closed, requestMore;
    String toast="", error="";
    private boolean saveScheduled;
    private int requestId, focus, toastId;

    static ExecutorService worker() {
        return Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
    }

    App(Host host, File directory, Api api) {
        this.host = host;
        this.directory = directory;
        this.api = api;
        api.access=new GitHubAccess(directory);
        State loaded;
        try { loaded = State.read(directory); }
        catch (Exception e) {
            File file = new File(directory, "everywhere.json");
            if (file.exists()) file.renameTo(new File(directory, "unreadable-" + System.currentTimeMillis() + ".json"));
            loaded = new State();
            say("本地数据读取失败，请检查数据目录");
        }
        state = loaded;
        extra=new Extras(this);
        previews=new PreviewCache(this);
        dark=state.theme==2 || state.theme==0 && host.systemDark();
        if(state.firstCard<0 || state.firstCard>=state.feed.size()){
            state.firstCard=state.position;
            state.cardOffset=0;
        }
        updateBounds();
        models.restore();
    }

    void launch() {
        if (current() == null) load(false);
        else { prepareBatch();focus(); }
    }

    private void prepareBatch(){
        if(end>start)summaries.batch(state.feed.subList(start,end));
    }

    int summaryCount(){
        int count=0;
        for(int i=start;i<end;i++)if(state.summary(state.feed.get(i))!=null)count++;
        return count;
    }

    void updateBounds() {
        start = end = 0;
        for (int size : state.batches) {
            start = end;
            end += size;
            if (state.position < end) return;
        }
        start = state.position / Feed.SIZE * Feed.SIZE;
        end = Math.min(start + Feed.SIZE, state.feed.size());
    }

    void persist() {
        if (closed) return;
        State snapshot = state.snapshot();
        if(discovery!=null)snapshot.copyStream(discovery);
        disk.execute(() -> {
            try { snapshot.write(directory); }
            catch (Exception e) { host.post(() -> say("保存失败，请检查存储权限和可用空间"), 0); }
        });
    }

    void close() {
        if (closed) return;
        persist();
        closed = true;
        connection.shutdownNow();
        extra.close();
        feeds.shutdownNow();
        topicWorker.shutdownNow();
        files.shutdown();
        metadata.shutdownNow();
        models.close();
        summaries.close();
        previews.close();
        documents.shutdownNow();
        local.execute(()->{try{if(translator!=null)translator.close();}catch(Exception ignored){}});
        local.shutdown();
        disk.shutdown();
        try { disk.awaitTermination(2, TimeUnit.SECONDS); }
        catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    void say(String msg) {
        if (closed) return;
        int token = ++toastId;
        toast = msg;
        host.draw();
        host.post(() -> { if (!closed && toastId == token) { toast = ""; host.draw(); } }, 2900);
    }

    Project current() {
        if (page == DETAIL) return detail;
        return state.feed.isEmpty() ? null : state.feed.get(state.position);
    }

    void load(boolean restart) {
        load(restart,true);
    }

    void append() {
        if(!state.feed.isEmpty())load(false,false);
    }

    private void load(boolean restart, boolean jump) {
        if (closed || (loading && !restart)) return;
        if(browse.kind==Browse.Kind.SMART && browse.terms.isEmpty()){
            smart(query);
            return;
        }
        if(daily() && !restart && !state.feed.isEmpty()){
            if(!state.dailyKey.equals(dailyKey()))openDaily();
            return;
        }
        loading = true;
        if (jump && page == HOME) {
            ++focus;
            summaries.discardPending();
        }
        error = "";
        int id = ++requestId, from = state.position;
        Feed feed = new Feed(api, state, restart,browse);
        if(daily() && discovery!=null)for(Project p:discovery.feed)feed.alreadyOffered.add(Feed.key(p));
        host.draw();
        feeds.execute(() -> {
            String issue = "";
            try { feed.load(); }
            catch (Api.Problem e) { issue = e.getMessage(); }
            catch (Exception e) { issue = "暂时无法连接 GitHub，请检查网络后重试"; }
            String problem = issue;
            host.post(() -> {
                if (closed || id != requestId) return;
                loading = false;
                if (problem.isEmpty()) {
                    state.cursor = feed.cursor;
                    feed.batch.removeIf(p->feed.query.isEmpty()?state.rejected(p):state.hidden(p));
                    state.cursor.pool.removeIf(p->feed.query.isEmpty()?state.rejected(p):state.hidden(p));
                    if (!feed.batch.isEmpty()) {
                        if (restart) { state.feed.clear(); state.batches.clear(); }
                        if(feed.mode.kind==Browse.Kind.HOME){
                            extra.resurfaced.retainAll(state.feed);
                            extra.resurfaced.addAll(feed.revisit);
                        }
                        int next = state.feed.size();
                        state.feed.addAll(feed.batch);
                        state.batches.add(feed.batch.size());
                        boolean goToBatch=restart || (jump && state.position == from);
                        if (goToBatch) {
                            state.firstCard=state.position=next;
                            state.cardOffset=state.sheet=0;
                        }
                        while (state.batches.size() > 10) {
                            int overflow = state.batches.remove(0);
                            state.feed.subList(0, overflow).clear();
                            state.position = Math.max(0, state.position - overflow);
                            state.firstCard=Math.max(0,state.firstCard-overflow);
                        }
                        updateBounds();
                        if(daily()){
                            state.dailyKey=dailyKey();
                            state.daily=new ArrayList<>(state.feed);
                        }
                        summaries.batch(feed.batch);
                        if (!feed.warning.isEmpty()) say(feed.warning);
                        if (page == HOME) {
                            if(goToBatch)focus();
                            else translateVisible();
                        }
                    } else error = feed.warning.isEmpty()?"没有可显示的项目":feed.warning;
                    persist();
                } else error = problem;
                if (!error.isEmpty() && !state.feed.isEmpty()) {
                    if(jump)prepareBatch();
                    say(error);
                }
                host.draw();
            }, 0);
        });
    }

    void go(int dest) {
        if (closed) return;
        if(page==MODELS && dest!=MODELS)models.leave();
        reader.menu=false;
        if(dest==HIDDEN){extra.hiddenParent=page==PREFS?PREFS:SETTINGS;extra.hiddenScroll=scroll;}
        if(page==CLASSIFY && dest!=CLASSIFY)extra.cancelClasses();
        if(page==DETAIL && dest!=DETAIL && dest!=FEEDBACK && dest!=PICK)extra.cancelReview();
        if(dest!=HOME && dest!=DETAIL && dest!=PICK && dest!=FEEDBACK && dest!=PREFS)extra.immersive=false;
        if (dest == TAGS) {
            clearSuggestions();
            tagParent = page == SETTINGS ? SETTINGS : HOME;
            draft.clear();
            draft.addAll(state.tags);
        }
        if(dest==GRAPH)extra.connections=null;
        page = dest;
        scroll = 0;
        if (dest != DETAIL) detail = null;
        focus();
        if(dest==SAVED || dest==HISTORY)translateVisible();
        host.draw();
    }

    void show(Project p) {
        parent = page;
        oldScroll = scroll;
        detail = p;
        go(DETAIL);
        extra.evaluate(p);
    }

    boolean back() {
        if(reader.menu){reader.menu=false;host.draw();return true;}
        if(zoom!=null){zoom=null;zoomProject=null;host.draw();return true;}
        if(extra.back())return true;
        if(page==SAVED && !extra.folder.isEmpty()){extra.filterFolder("");return true;}
        if (page == HOME) {
            if(query.isEmpty())return false;
            exitSearch();return true;
        }
        if(page==SAVED && !savedTag.isEmpty()){filterSaved("");return true;}
        if(page==MODELS){models.back();return true;}
        if(page==CLOUD){go(SAVED);return true;}
        if(page==HIDDEN){go(extra.hiddenParent);scroll=extra.hiddenScroll;return true;}
        if (page == TAGS) go(tagParent);
        else if (page == DETAIL) { go(parent); scroll = oldScroll; host.draw(); }
        else go(HOME);
        return true;
    }

    void reading(int index) {
        if (state.position==index) return;
        state.position=index;state.sheet=0;
        boolean crossed=index<start || index>=end;
        updateBounds();
        if(crossed)prepareBatch();
        focus();
    }

    void scrollBy(int delta) {
        if(zoom!=null || reader.menu)return;
        if(page==HOME) {
            if(state.feed.isEmpty() || delta==0)return;
            if(reader.single()){reader.turn(Integer.signum(delta),false);return;}
            state.cardOffset+=delta;
            requestMore=delta>0 && !daily() && !loading && error.isEmpty();
            host.draw();
            return;
        }
        scroll = Math.min(maxScroll, Math.max(0, scroll + delta));
        if(page==SAVED || page==HISTORY)translateVisible();
        host.draw();
    }

    void focus() {
        int token = ++focus;
        if (page != HOME && page != DETAIL) return;
        Project p = current();
        if (p == null) return;
        translateVisible();
        previews.focus(p);
        if(state.prefetch)summaries.request(p,null,false);
        host.post(() -> {
            if (closed || token != focus) return;
            State.push(state.history, p);
            while (state.history.size() > 600) state.history.remove(state.history.size()-1);
            persist();
            if(p.stars<0)return;
            if(!summaries.enabled() || summaries.failures.containsKey(p.summaryId()))readGuide(p);
            else if(!state.prefetch)summaries.request(p,null,false);
        }, 650);
    }

    boolean configured() { return summaries.configured(); }

    String display(Project p){
        String summary=state.summary(p);
        if(summary!=null)return summary;
        String guide=state.guide(p);
        if(!guide.isEmpty())return guide;
        String intro=state.intro(p);
        if(!intro.isEmpty())return intro;
        if(p.stars<0)return "已保存项目链接，可在收藏页联网补全项目资料。";
        if(p.description.isEmpty())return "仓库作者未填写简介。"+Chinese.facts(p);
        if(unavailable || untranslated.contains(p.translationId()))return Chinese.facts(p);
        return "正在本机翻译项目简介…";
    }

    boolean factsOnly(Project p){
        return state.intro(p).isEmpty() && (unavailable || untranslated.contains(p.translationId()));
    }

    private boolean needsTranslation(Project p) {
        return p!=null && !p.description.isEmpty() && !untranslated.contains(p.translationId())
                && state.intro(p).isEmpty();
    }

    private String translate(String text,Project p)throws Exception{
        if(translator==null){
            File folder=host.modelDirectory();
            if(folder!=null)translator=new Translator(folder);
        }
        return translator==null?"":translator.translate(text,p.title());
    }

    // Only the foreground card is eligible. Retain at most one newer request while
    // a README is being fetched. Network waits never block the on-device translator.
    void readGuide(Project p){
        if(closed || state.summary(p)!=null || !state.guide(p).isEmpty() ||
                checkedDocs.contains(p.translationId()))return;
        if(!readingDoc.isEmpty()){
            if(!readingDoc.equals(p.translationId()))waitingDoc=p;
            return;
        }
        readingDoc=p.translationId();
        host.draw();
        documents.execute(()->{
            String markdown;
            try{markdown=api.readme(p);}
            catch(Exception e){host.post(()->finishGuide(p,"",false),0);return;}
            host.post(()->{
                if(closed)return;
                if(!isReading(p)){finishGuide(p,"",false);return;}
                String original=state.intro(p);
                local.execute(()->{
                    String result="";
                    try{result=Guide.extract(p,markdown,original,text->translate(text,p));}
                    catch(Exception | LinkageError ignored){ /* Keep the existing introduction. */ }
                    String guide=result;
                    host.post(()->finishGuide(p,guide,true),0);
                });
            },0);
        });
    }

    boolean isReading(Project p){
        return (page==HOME || page==DETAIL) && current()!=null && current().translationId().equals(p.translationId());
    }
    private void finishGuide(Project p,String text,boolean processed){
        if(closed)return;
        readingDoc="";
        if(processed)checkedDocs.add(p.translationId());
        if(!text.isEmpty() && !text.equals(state.intro(p))){
            state.saveGuide(p,text);
            persist();
        }
        Project pending=waitingDoc;
        waitingDoc=null;
        if(pending!=null && isReading(pending))readGuide(pending);
        host.draw();
    }

    // Only one local job at a time. Re-evaluate the visible card after each result,
    // so fast swiping never leaves a long queue of obsolete translations.
    void translateVisible() {
        if(closed || unavailable || !translating.isEmpty())return;
        List<Project> list;
        int from,limit;
        if(page==HOME){list=state.feed;from=state.firstCard;limit=state.options.view==2?Math.max(16,reader.visible+3):Math.max(4,state.position-from+3);}
        else if(page==DETAIL){list=Collections.singletonList(detail);from=0;limit=1;}
        else if(page==SAVED || page==HISTORY){
            list=page==SAVED?savedItems():state.history;
            int extraHeight=page==SAVED?33:0;
            from=Math.max(0,scroll/(123+extraHeight)-2);limit=16+scroll/(114+extraHeight)-from;
        }else return;
        for(int i=from;i<Math.min(list.size(),from+limit);i++){
            Project p=list.get(i);
            if(!needsTranslation(p))continue;
            translating=p.translationId();
            local.execute(()->{
                String output="";
                try{
                    output=translate(p.description,p);
                }catch(Exception | LinkageError failure){
                    System.err.println("GitHubEverywhere本地翻译失败 "+failure.getClass().getSimpleName());
                }
                String text=output;
                boolean failed=translator==null;
                host.post(()->{
                    if(closed)return;
                    unavailable=failed;
                    translating="";
                    if(!state.translations.containsKey(p.translationId())){
                        if(Chinese.readable(text)){
                            state.saveTranslation(p,text);
                            persist();
                        }else untranslated.add(p.translationId());
                    }
                    host.draw();
                    translateVisible();
                },0);
            });
            return;
        }
    }
    boolean saved(Project p) { return State.contains(state.saved, p); }

    void favorite(Project p) {
        if (saved(p)) {
            state.saved.removeIf(item -> item.name.equalsIgnoreCase(p.name));
            for(Set<String> items:state.folders.values())items.remove(Feed.key(p));
            say("已取消收藏");
        } else {
            State.push(state.saved, p);
            say("已保存到本机收藏");
        }
        persist();
    }

    void modelChanged(AIProvider next){
        extra.cancelClasses();
        extra.cancelReview();
        summaries.reset(next);
        clearSuggestions();
        if(planning){
            ++requestId;
            loading=planning=false;
            error="模型已切换，请重新提交搜索";
        }
        persist();
        prepareBatch();
        focus();
        host.draw();
    }

    void prefetch(boolean enabled){
        if(state.prefetch==enabled)return;
        state.prefetch=enabled;
        if(enabled)prepareBatch();
        else summaries.discardPending();
        persist();
        focus();
        host.draw();
    }

    void retry(Project p) {
        if (!summaries.enabled()) { go(SETTINGS); return; }
        summaries.request(p,null,true);
        host.draw();
    }

    void explainAgain(Project p){
        AIProvider model=summaries.providerFor(AIProvider.Task.REWRITE);
        if(model==null){go(SETTINGS);return;}
        if(summaries.pending(p)){say("已安排重新解释，请稍候");return;}
        String previous=state.summary(p);
        if(previous==null){retry(p);return;}
        host.confirm("用 "+model.label()+" 重新解释？会发送旧摘要和公开资料，可能再次计费。成功后替换原摘要。",()->{
            if(summaries.providerFor(AIProvider.Task.REWRITE)!=model)return;
            summaries.request(p,previous,true);
            host.draw();
        });
    }

    void acceptSummary(Project p,Api.Article article,String source){
        state.summarySources.put(p.summaryId(),source);
        state.summaries.put(p.summaryId(),article.summary);
        state.saveTranslation(p,article.intro);
        state.translatedTags.putAll(article.topics);
        extra.connections=null;
        while(state.translatedTags.size()>3000)
            state.translatedTags.remove(state.translatedTags.keySet().iterator().next());
        if (state.summaries.size()>900) {
            Set<String> keep=new HashSet<>();
            for(Project saved:state.saved){keep.add(saved.summaryId());keep.add(saved.version());}
            for(Project item:state.feed){keep.add(item.summaryId());keep.add(item.version());}
            Iterator<String> iterator=state.summaries.keySet().iterator();
            while(iterator.hasNext() && state.summaries.size()>800){
                String id=iterator.next();
                if(!keep.contains(id)){iterator.remove();state.summarySources.remove(id);}
            }
        }
        // Several responses often arrive together. Paint each one immediately,
        // but group disk writes. close() and Android onStop() always flush.
        saveSoon();
    }
    void saveSoon(){
        if(!saveScheduled){
            saveScheduled=true;
            host.post(()->{saveScheduled=false;persist();},300);
        }
    }

    void toggleTag(String tag) {
        if (!draft.remove(tag)) {
            if (draft.size() >= 30) { say("最多选择 30 个兴趣标签"); return; }
            draft.add(tag);
        }
        host.draw();
    }

    void clearSuggestions(){
        ++suggestionId;
        suggestions.clear();tagText=tagHint="";suggesting=false;
    }

    void customTag(){
        String hint=summaries.enabled()?"例如，想用手机识别花草。内容会发送给默认模型。":"输入兴趣或话题名。启用模型后可用 AI 联想。";
        host.prompt("补充兴趣标签",hint,false,this::suggest);
    }
    void suggest(String input){
        String text=input.trim();
        if(text.isEmpty() || text.length()>100){say("请输入 1～100 个字符");return;}
        clearSuggestions();
        tagText=text;scroll=0;suggesting=true;
        List<String> localTags=Topics.local(text);
        suggestions.addAll(localTags);
        tagHint=summaries.enabled()?"AI 正在分析兴趣…":"正在查找 GitHub 话题…";
        host.draw();
        int token=suggestionId;
        topicWorker.execute(summaries.suggestions(text,ai->{
            LinkedHashSet<String> found=new LinkedHashSet<>();
            String manual=Chinese.slug(text);
            if(Topics.valid(manual))found.add(manual);
            found.addAll(ai.keySet());
            String keyword=found.isEmpty()?(localTags.isEmpty()?text:localTags.get(0)):found.iterator().next();
            List<String> live=new ArrayList<>();
            try{live.addAll(api.githubTopics(keyword));}catch(Exception ignored){}
            found.addAll(live.subList(0,Math.min(live.size(),3)));
            found.addAll(localTags);
            found.addAll(live);
            host.post(()->{
                if(closed || token!=suggestionId || page!=TAGS)return;
                suggesting=false;
                suggestions.clear();
                for(String slug:found){
                    if(!Topics.valid(slug))continue;
                    suggestions.add(slug);
                    if(ai.containsKey(slug) && !Chinese.known(slug))state.translatedTags.put(slug,ai.get(slug));
                    if(suggestions.size()>=10)break;
                }
                tagHint=found.isEmpty()?"没有找到相关话题，换个词试试":
                        !ai.isEmpty()?"AI 推荐 · 可多选":!live.isEmpty()?"GitHub 话题 · 可多选":"本地匹配 · 可多选";
                host.draw();
            },0);
        }));
    }

    void applyTags(){
        if(new ArrayList<>(draft).equals(state.tags)){back();return;}
        state.tags=new ArrayList<>(draft);
        query="";discovery=null;browse=Browse.home();previousStream=null;previousBrowse=null;
        reloadStream();
    }

    private void invalidateFeed(){
        ++requestId;++focus;
        planning=loading=requestMore=false;error="";
        summaries.discardPending();
    }
    void reloadStream(){
        invalidateFeed();
        state.resetStream();
        updateBounds();
        go(HOME);
        persist();
        load(true);
    }
    boolean daily(){return browse.kind==Browse.Kind.DAILY;}
    boolean random(){return browse.kind==Browse.Kind.RANDOM;}
    String dailyKey(){return java.time.LocalDate.now()+"|"+state.after+"|"+state.tags;}
    void openDaily(){
        if(daily() && state.dailyKey.equals(dailyKey()) && !state.feed.isEmpty())return;
        select(new Browse(Browse.Kind.DAILY,"每日精选",null));
        if(state.dailyKey.equals(dailyKey()) && !state.daily.isEmpty()){
            invalidateFeed();
            state.resetStream();state.feed.addAll(state.daily);state.batches.add(state.daily.size());
            updateBounds();go(HOME);prepareBatch();
        }else reloadStream();
    }
    void openRandom(){
        select(new Browse(Browse.Kind.RANDOM,"随机漫游",null));
        reloadStream();
    }
    void home(){
        previousStream=null;previousBrowse=null;
        if(discovery!=null)exitSearch();else go(HOME);
    }
    void similar(Project p){
        select(Browse.similar(p));
        reloadStream();
    }
    void promptSearch(){
        host.prompt("搜索项目 · 支持模糊匹配","输入关键词、作者/项目名或 #话题",false,this::search);
    }
    void promptSmart(){
        String hint=summaries.enabled()?"例如，给视频生成字幕。需求将发给默认模型，关键词用于 GitHub 搜索":"未启用模型，将按关键词搜索 GitHub。例如，图片识别";
        host.prompt("搜索你需要的功能",hint,false,this::smart);
    }
    void smart(String input){
        String text=input.trim();
        if(text.isEmpty() || text.length()>400){say("请用 1～400 个字描述需求");return;}
        select(new Browse(Browse.Kind.SMART,text,null));
        invalidateFeed();state.resetStream();updateBounds();go(HOME);
        planning=loading=true;
        int token=requestId;
        topicWorker.execute(summaries.plan(text,result->host.post(()->{
            if(closed || token!=requestId)return;
            browse=result;planning=loading=false;
            if(!result.hint.isEmpty())say(result.hint);
            load(true);
        },0)));
        host.draw();
    }
    void search(String text){
        String term=text.trim().replaceFirst("(?i)^https?://github\\.com/","").replaceFirst("/$","").replaceAll("\\s+"," ");
        if(term.isEmpty()){if(!query.isEmpty())exitSearch();else say("请输入搜索关键词");return;}
        if(term.length()>120){say("关键词请控制在 120 个字符以内");return;}
        select(Browse.search(term,state,discovery));
        reloadStream();
    }
    private void select(Browse next){
        if(discovery==null){
            discovery=new State();
            discovery.copyStream(state);
        }
        if(next.kind==Browse.Kind.SIMILAR && browse.kind!=Browse.Kind.HOME && !state.feed.isEmpty()){
            previousStream=new State();
            previousStream.copyStream(state);previousBrowse=browse;
        }else{previousStream=null;previousBrowse=null;}
        browse=next;query=next.title;
    }
    void exitSearch(){
        if(discovery==null)return;
        invalidateFeed();
        if(previousStream!=null){
            state.copyStream(previousStream);browse=previousBrowse;query=browse.title;
            previousStream=null;previousBrowse=null;
        }else{
            state.copyStream(discovery);
            discovery=null;query="";browse=Browse.home();
        }
        updateBounds();go(HOME);
        if(state.feed.isEmpty())load(false);
        else prepareBatch();
    }

    void setTheme(int choice){
        state.theme=choice;refreshTheme();persist();host.draw();
    }
    void refreshTheme(){
        if(closed)return;
        boolean next=state.theme==2 || state.theme==0 && host.systemDark();
        if(next!=dark){dark=next;host.applyTheme(dark);host.draw();}
    }
    void togglePreviews(){
        state.previews=!state.previews;
        if(state.previews && state.options.picture==0)state.options.picture=1;
        if(!state.previews)previews.clear();
        persist();host.draw();
    }
    void setAfter(long time){
        if(time<0 || time>System.currentTimeMillis()){say("请使用 1970 年至当前之间的时间");return;}
        time=time/1000*1000;
        if(time==state.after){go(HOME);return;}
        state.after=time;
        if(discovery!=null)discovery.resetStream();
        previousStream=null;previousBrowse=null;
        if(planning){smart(query);return;}
        reloadStream();
    }
    void customDate(){
        host.prompt("最后更新晚于","本地时间，例如 2026-01-01 或 2026-01-01 12:30",false,value->{
            try{setAfter(Updates.parse(value));}
            catch(java.time.DateTimeException e){say("日期无效，请按示例输入");}
        });
    }

    void block(Project p){
        if(State.contains(state.blocked,p)){unblock(p);return;}
        State.push(state.blocked,p);
        removeRejected(p,false);
        say("已屏蔽，可在设置中恢复");
    }
    void removeRejected(Project p,boolean author){
        for(State stream:Arrays.asList(state,previousStream,discovery)){
            if(stream==null)continue;
            for(Project candidate:new ArrayList<>(stream.feed)){
                if(author?candidate.owner().equalsIgnoreCase(p.owner()):candidate.name.equalsIgnoreCase(p.name)){
                    stream.removeFromStream(candidate);summaries.forget(candidate);
                }
            }
            stream.cursor.pool.removeIf(item->author?item.owner().equalsIgnoreCase(p.owner()):item.name.equalsIgnoreCase(p.name));
        }
        state.daily.removeIf(item->author?item.owner().equalsIgnoreCase(p.owner()):item.name.equalsIgnoreCase(p.name));
        summaries.forget(p);
        updateBounds();
        if(page==DETAIL)back();
        else focus();
        if(page==HOME && state.feed.isEmpty() && !loading){
            if(daily())error="今日精选已看完";else load(false);
        }
        persist();host.draw();
    }
    void unblock(Project p){
        state.blocked.removeIf(q->q.name.equalsIgnoreCase(p.name));
        persist();say("已解除屏蔽");
    }
    List<Project> savedItems(){
        if(!extra.folder.isEmpty()){
            List<Project> filtered=new ArrayList<>();
            Set<String> ids=state.folders.get(extra.folder);
            for(Project p:state.saved)if(extra.folder.equals(Extras.NONE)?state.memberships(p).isEmpty():
                    ids!=null && ids.contains(Feed.key(p)))filtered.add(p);
            return filtered;
        }
        if(savedTag.isEmpty())return state.saved;
        List<Project> list=new ArrayList<>();
        for(Project p:state.saved)if(p.topics.contains(savedTag))list.add(p);
        return list;
    }
    void filterSaved(String topic){
        extra.folder="";savedTag=topic;go(SAVED);
    }

    void exportSaved(){
        if(state.saved.isEmpty()){say("当前没有可导出的收藏");return;}
        host.saveMarkdown(target->{
            State snapshot=state.snapshot();
            files.execute(()->{
                try{
                    byte[] content=Markdown.export(snapshot).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                    if(content.length>Markdown.LIMIT)throw new IOException();
                    try(OutputStream out=target.open()){out.write(content);}
                    host.post(()->say("已导出 "+snapshot.saved.size()+" 个收藏项目"),0);
                }catch(Exception e){host.post(()->say("导出失败，请检查文件大小和写入权限"),0);}
            });
        });
    }
    void importSaved(){
        if(importing){say("正在导入收藏");return;}
        host.pickMarkdown(source->{
            importing=true;host.draw();
            files.execute(()->{
                try(InputStream in=source.open()){
                    List<Markdown.Entry> entries=Markdown.parse(in);
                    host.post(()->{
                        if(closed)return;
                        importing=false;
                        if(entries.isEmpty()){say("没有找到 GitHub 项目链接");return;}
                        int added=Markdown.merge(state,entries);
                        filterSaved("");persist();
                        say("新增 "+added+" 个收藏，跳过 "+(entries.size()-added)+" 个已有项目");
                        hydrateMissing();
                    },0);
                }catch(Exception e){host.post(()->{importing=false;say("无法读取文件，请选择 16 MB 以内的 Markdown");},0);}
            });
        });
    }
    int missingMetadata(){
        int n=0;
        for(Project p:state.saved)if(p.stars<0)n++;
        return n;
    }

    void hydrateMissing(){
        if(hydrating)return;
        Map<String,Project> pending=new LinkedHashMap<>();
        for(Project p:state.saved)if(p.stars<0)pending.put(p.name.toLowerCase(Locale.ROOT),p);
        if(pending.isEmpty())return;
        hydrating=true;host.draw();
        metadata.execute(()->{
            Iterator<Project> iter=pending.values().iterator();
            while(iter.hasNext() && !Thread.currentThread().isInterrupted()){
                List<String> names=new ArrayList<>();
                int length=0;
                while(iter.hasNext() && names.size()<7 && length<100){
                    String name=iter.next().name;
                    names.add(name);length+=name.length()+6;
                }
                try{
                    List<Project> batch=api.repositoriesByName(names);
                    host.post(()->{
                        if(closed)return;
                        for(Project full:batch){
                            Project p=pending.get(full.name.toLowerCase(Locale.ROOT));
                            if(p==null)continue;
                            int i=state.saved.indexOf(p);
                            if(i<0)continue;
                            state.saved.set(i,full);
                            extra.connections=null;
                            if(detail==p){detail=full;focus();extra.evaluate(full);}
                        }
                        if(page==SAVED)translateVisible();
                        persist();host.draw();
                    },0);
                }catch(Exception unavailable){break;}
            }
            host.post(()->{
                if(closed)return;
                hydrating=false;host.draw();
                if(missingMetadata()>0)say("链接已保留，可稍后在收藏页补全资料");
            },0);
        });
    }

    void clearHistory() {
        host.confirm("清空本机浏览记录并重置推荐偏好？收藏和兴趣标签会保留。", () -> {
            state.history.clear();
            state.cursor = new Feed.Cursor();
            persist();
            scroll = 0;
            say("已清空浏览记录");
        });
    }
}
