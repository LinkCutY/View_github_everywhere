package everywhere;

import java.util.*;
import java.util.concurrent.*;

// Only the UI thread owns jobs, priorities, cache and counters. Workers return
// immutable results through Host.post, so completion order never affects card order.
final class SummaryQueue {
    static final int READERS=4, WRITERS=5;
    private enum Phase { WAITING, READING, READY, WRITING }
    private static final class Job {
        final Project project;
        final String id, previous;
        String evidence="";
        boolean manual;
        volatile boolean cancelled;
        Phase phase=Phase.WAITING;
        int retries;
        Job(Project project,String previous,boolean manual){
            this.project=project;
            this.id=project.summaryId();
            this.previous=previous;
            this.manual=manual;
        }
    }

    private final App app;
    private final ExecutorService documents=pool(READERS), writers=pool(WRITERS);
    private final Map<String,Job> jobs=new LinkedHashMap<>();
    private AIProvider provider;
    private final Set<String> inFlight=new HashSet<>();
    private int reading,writing,limit=WRITERS;
    private boolean cooling;
    private String cooldownReason="";
    final Map<String,String> failures=new HashMap<>();
    String blocked="";

    SummaryQueue(App app){this.app=app;}
    private static ExecutorService pool(int size){
        return Executors.newFixedThreadPool(size,r->{
            Thread t=new Thread(r);
            t.setDaemon(true);
            return t;
        });
    }

    boolean configured(){return provider!=null;}
    boolean enabled(){return configured() && blocked.isEmpty() && !app.closed;}
    // Resolve on the UI thread. Task routing can later be changed without altering consumers.
    AIProvider providerFor(AIProvider.Task task){return enabled()?provider:null;}
    private volatile int generation;
    Runnable plan(String text,java.util.function.Consumer<Browse> done){
        final int token=generation;
        AIProvider selected=providerFor(AIProvider.Task.SEARCH);
        return ()->{
            Browse result=null;
            if(selected!=null && token==generation){
                try{result=app.api.intent(text,selected);}catch(Exception ignored){}
            }
            if(token==generation)done.accept(result!=null?result:Browse.fallback(text));
        };
    }
    Runnable suggestions(String text,java.util.function.Consumer<Map<String,String>> done){
        final int token=generation;
        AIProvider selected=providerFor(AIProvider.Task.TOPICS);
        return ()->{
            Map<String,String> result=new LinkedHashMap<>();
            if(selected!=null && token==generation){
                try{result.putAll(app.api.suggested(text,selected));}catch(Exception ignored){}
            }
            if(token==generation)done.accept(result);
        };
    }
    boolean pending(Project p){return jobs.containsKey(p.summaryId());}
    boolean idle(){return jobs.isEmpty() && reading==0 && writing==0;}
    String status(Project p){
        Job job=jobs.get(p.summaryId());
        if(job==null)return "";
        if(job.phase==Phase.WRITING)return job.previous==null?"正在生成摘要…":"正在重新解释…";
        if(cooling)return cooldownReason;
        if(job.phase==Phase.READING)return "正在读文档…";
        return job.previous==null?"等待生成…":"等待重新解释…";
    }

    void reset(AIProvider next){
        generation++;
        if(provider!=null && provider!=next)provider.cancel();
        for(Job job:jobs.values())job.cancelled=true;
        jobs.clear();
        failures.clear();
        provider=next;
        limit=next==null?WRITERS:next.parallelism();
        // Don't automatically repeat a request that may already have been billed.
        for(String id:inFlight)failures.put(id,"上次生成已中断，点击重试");
        blocked="";
        cooling=false;
        // Existing requests may have left the device. Their callbacks only
        // release capacity and cannot update the new key's queue or cache.
    }

    void close(){
        reset(null);
        documents.shutdownNow();
        writers.shutdownNow();
    }

    void discardPending(){
        jobs.values().removeIf(job->{
            if(job.manual || job.phase==Phase.WRITING)return false;
            job.cancelled=true;
            return true;
        });
    }

    void forget(Project p){
        Job job=jobs.remove(p.summaryId());
        if(job!=null)job.cancelled=true;
    }

    void batch(List<Project> items){
        if(!enabled() || !app.state.prefetch)return;
        for(Project p:items)add(p,null,false);
        pump();
    }

    void request(Project p,String previous,boolean manual){
        if(!enabled())return;
        if(inFlight.contains(p.summaryId()) && !pending(p)){
            if(manual)app.say("正在结束上次请求，请稍后重试");
            return;
        }
        if(manual)failures.remove(p.summaryId());
        add(p,previous,manual);
        pump();
    }

    private void add(Project p,String previous,boolean manual){
        if(p.stars<0)return;
        String id=p.summaryId();
        if(inFlight.contains(id) || (previous==null && app.state.summary(p)!=null) || failures.containsKey(id))return;
        Job job=jobs.get(id);
        if(job==null)jobs.put(id,new Job(p,previous,manual));
        else if(manual)job.manual=true;
    }

    // Re-evaluate priority whenever a slot opens, including after a long swipe.
    // Never put the full batch in an executor's FIFO.
    private Job next(Phase phase){
        Job first=null;
        for(Job job:jobs.values()){
            if(job.phase!=phase)continue;
            if(job.manual)return job;
            if(first==null)first=job;
        }
        if(first==null)return null;
        Project visible=app.current();
        if(visible!=null){
            Job here=jobs.get(visible.summaryId());
            if(here!=null && here.phase==phase)return here;
        }
        State s=app.state;
        for(int i=s.position;i<s.feed.size();i++){
            Job job=jobs.get(s.feed.get(i).summaryId());
            if(job!=null && job.phase==phase)return job;
        }
        return first;
    }

    private void pump(){
        if(!enabled() || cooling)return;
        while(writing<limit){
            Job job=next(Phase.READY);
            if(job==null)break;
            // If the visible README is slow, leave one slot for it instead
            // of trapping the first card behind a whole wave of other cards.
            Project current=app.current();
            Job here=current==null?null:jobs.get(current.summaryId());
            if(limit>1 && writing==limit-1 && !job.manual && here!=null
                    && (here.phase==Phase.READING || here.phase==Phase.WAITING))break;
            write(job,providerFor(job.previous==null?AIProvider.Task.SUMMARY:AIProvider.Task.REWRITE));
        }
        while(reading<READERS){
            Job job=next(Phase.WAITING);
            if(job==null)break;
            read(job);
        }
    }

    private void read(Job job){
        job.phase=Phase.READING;
        reading++;
        documents.execute(()->{
            String content="";
            try{if(!job.cancelled)content=app.api.evidence(job.project);}
            catch(RuntimeException ignored){ /* Fall back to repository metadata. */ }
            String evidence=content;
            app.host.post(()->{
                reading--;
                if(!job.cancelled){
                    job.evidence=evidence;
                    job.phase=Phase.READY;
                }
                pump();
                if(!app.closed && app.isReading(job.project))app.host.draw();
            },0);
        });
    }

    private void write(Job job,AIProvider selected){
        inFlight.add(job.id);
        job.phase=Phase.WRITING;
        writing++;
        writers.execute(()->{
            Api.Article result=null;
            Api.Problem error=null;
            try{
                if(!job.cancelled)result=app.api.summarize(job.project,selected,job.previous,job.evidence);
            }catch(Api.Problem e){error=e;}
            catch(Exception e){error=new Api.Problem("摘要生成失败",0);}
            Api.Article article=result;
            Api.Problem problem=error;
            app.host.post(()->finish(job,selected,article,problem),0);
        });
    }

    private void finish(Job job,AIProvider selected,Api.Article article,Api.Problem problem){
        writing--;
        inFlight.remove(job.id);
        if(job.cancelled){pump();return;}
        // A broken handshake is safe to retry only when the transport confirms that
        // no request headers were sent. Timeouts and uncertain responses stay manual.
        boolean disconnected=problem instanceof AIHttp.HandshakeInterrupted;
        if(problem!=null && enabled() && (problem.status==429 || disconnected && job.retries==0)){
            if(!cooling){
                limit=Math.max(1,limit/2);
                cooling=true;
                cooldownReason=disconnected?"网络中断，稍后重连":"限流，稍后继续";
                int token=generation;
                app.host.post(()->{
                    if(generation!=token)return;
                    cooling=false;
                    pump();
                    app.host.draw();
                },Math.max(3000,problem.retryDelay));
            }
            if(job.retries++==0){
                job.phase=Phase.READY;
                app.host.draw();
                return;
            }
        }
        jobs.remove(job.id);
        if(problem==null){
            app.acceptSummary(job.project,article,selected.label());
            if(!cooling && limit<provider.parallelism())limit++;
        }else{
            String message=problem.getMessage();
            failures.put(job.id,message);
            if(problem instanceof AIHttp.CertificateProblem || problem.status==401 || problem.status==402 || problem.status==403){
                if(!blocked.isEmpty()){app.host.draw();return;}
                blocked=message;
                jobs.values().removeIf(other->{
                    if(other.phase==Phase.WRITING)return false;
                    other.cancelled=true;
                    return true;
                });
                app.say(message);
            }else if(job.manual)app.say(message+(job.previous!=null?"，已保留原摘要":""));
            if(app.isReading(job.project))app.readGuide(job.project);
        }
        pump();
        app.host.draw();
    }
}
