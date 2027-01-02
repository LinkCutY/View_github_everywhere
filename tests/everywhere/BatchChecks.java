package everywhere;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import static everywhere.Checks.check;

final class BatchChecks {
    static class Context extends Checks.Context {
        final Queue<Runnable> cooldown=new ConcurrentLinkedQueue<>();
        @Override public void post(Runnable job,int delay){
            if(delay>=3000)cooldown.add(job);
            else super.post(job,delay);
        }
        void until(BooleanSupplier done)throws Exception{
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(6);
            while(!done.getAsBoolean()){
                process();
                check(System.nanoTime()<deadline,"background work timed out");
                Thread.sleep(2);
            }
            process();
        }
    }

    static class Mock extends Checks.Fake {
        final AtomicInteger active=new AtomicInteger(),peak=new AtomicInteger(),documents=new AtomicInteger();
        final List<String> starts=new CopyOnWriteArrayList<>();
        Semaphore gate;
        CountDownLatch beforeRead;
        int latency,fail;
        @Override String evidence(Project p){
            documents.incrementAndGet();
            try{if(beforeRead!=null)beforeRead.await(5,TimeUnit.SECONDS);}
            catch(InterruptedException e){Thread.currentThread().interrupt();}
            return p.name;
        }
        @Override Article summarize(Project p,String key,String old,String doc)throws IOException{
            check(doc.equals(p.name),"mixed up README");
            check(key.equals("sk-example"),"wrong key");
            peak.accumulateAndGet(active.incrementAndGet(),Math::max);
            starts.add(p.name);
            try{
                if(gate!=null && !gate.tryAcquire(5,TimeUnit.SECONDS))throw new IOException();
                if(latency>0)Thread.sleep(latency);
                if(fail!=0)throw new Problem("测试错误",fail);
                Article a=new Article();
                a.summary="这是项目 "+p.title()+" 的中文功能说明。";
                a.intro="这是一条中文简介。";
                return a;
            }catch(InterruptedException e){
                Thread.currentThread().interrupt();throw new IOException();
            }finally{active.decrementAndGet();}
        }
    }

    static App app(Context h,Mock api,int count)throws Exception{
        App a=new App(h,Files.createTempDirectory(Paths.get("build"),"batch").toFile(),api);
        a.summaries.reset("sk-example");
        for(int i=0;i<count;i++)a.state.feed.add(Checks.project("demo"+i,"python"));
        if(count>0)a.state.batches.add(count);
        a.updateBounds();
        return a;
    }

    static void benchmark()throws Exception{
        Context h=new Context();
        Mock api=new Mock();
        api.latency=100;
        App a=app(h,api,20);
        long start=System.nanoTime();
        a.launch();
        h.until(a.summaries::idle);
        long parallel=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
        check(a.summaryCount()==20 && api.starts.size()==20 && a.state.history.isEmpty(),"batch without any dwell");
        check(api.peak.get()==SummaryQueue.WRITERS,"concurrent generation");
        for(Project p:a.state.feed)check(a.display(p).contains(" "+p.title()+" "),"out-of-order result mapping");
        a.close();
        start=System.nanoTime();
        for(Project p:a.state.feed)api.summarize(p,"sk-example",null,api.evidence(p));
        long serial=TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
        System.out.println("MOCK 20 cards, 100ms per reply: serial="+serial+"ms, batch="+parallel+"ms, peak="+api.peak.get());
    }

    static void run()throws Exception{
        benchmark();
        Context h=new Context();
        Mock api=new Mock();
        api.gate=new Semaphore(0);
        App a=app(h,api,20);
        a.launch();
        h.until(()->api.starts.size()==5 && api.documents.get()==20);
        a.reading(16);
        a.focus();
        a.summaries.request(a.current(),null,false);
        api.gate.release();
        h.until(()->api.starts.size()==6);
        check(api.starts.get(5).equals(a.current().name) && a.summaryCount()==1,"foreground priority and incremental update");
        api.gate.release(100);
        h.idle(a);
        check(new HashSet<>(api.starts).size()==20 && api.starts.size()==20,"deduplication");
        a.load(false);
        h.idle(a);
        check(a.state.position==20 && a.summaryCount()==20 && api.starts.size()==40,"manual next batch");
        a.go(App.TAGS);a.draft.clear();a.toggleTag("rust");a.applyTags();h.idle(a);
        check(a.state.feed.size()==20 && a.summaryCount()==20 && a.state.feed.stream().filter(p->p.topics.contains("rust")).count()>=13,"prefetch new interests");
        a.close();

        Mock jumped=new Mock();
        jumped.gate=new Semaphore(0);
        App jump=app(h,jumped,20);
        jump.launch();
        h.until(()->jumped.starts.size()==5);
        jump.load(false);
        h.until(()->jump.state.feed.size()==40);
        jumped.gate.release(40);
        h.idle(jump);
        check(jumped.starts.size()==25 && jump.summaryCount()==20,"manual refresh cancels skipped backlog");
        jump.close();

        Mock revoked=new Mock();
        revoked.beforeRead=new CountDownLatch(1);
        App b=app(h,revoked,20);
        b.launch();
        h.until(()->revoked.documents.get()==SummaryQueue.READERS);
        b.clearKey();
        revoked.beforeRead.countDown();
        h.idle(b);
        check(revoked.starts.isEmpty() && b.summaryCount()==0,"no paid request after key removal during document fetch");
        b.close();

        Mock stale=new Mock();
        stale.gate=new Semaphore(0);
        App c=app(h,stale,20);
        c.launch();
        h.until(()->stale.starts.size()==5);
        c.clearKey();
        stale.gate.release(20);
        h.idle(c);
        check(stale.starts.size()==5 && c.summaryCount()==0,"ignore old in-flight callbacks");
        c.close();

        Mock blocked=new Mock();
        blocked.fail=401;
        App d=app(h,blocked,20);
        d.launch();
        h.idle(d);
        check(!d.summaries.blocked.isEmpty() && blocked.starts.size()<=5 && d.summaryCount()==0,"stop on authentication error");
        d.close();

        Mock retry=new Mock();
        retry.fail=429;
        App e=app(h,retry,1);
        e.launch();
        h.until(()->!h.cooldown.isEmpty());
        check(retry.starts.size()==1 && e.summaryCount()==0,"pause on rate limit");
        retry.fail=0;
        h.cooldown.remove().run();
        h.idle(e);
        check(retry.starts.size()==2 && retry.documents.get()==1 && e.summaryCount()==1,"reuse evidence on retry");
        e.close();

        Mock limited=new Mock();
        App f=app(h,limited,20);
        f.state.prefetch=false;
        f.launch();f.reading(5);f.reading(8);
        h.idle(f);
        check(limited.starts.size()==1 && f.summaryCount()==1,"opt out and debounce");
        f.close();
        check(!State.read(f.directory).prefetch,"persist opt out");

        Mock cold=new Mock();
        App g=app(h,cold,0);
        g.launch();h.idle(g);
        check(cold.starts.size()==20 && g.summaryCount()==20,"first network batch");
        g.close();
        Api fallback=new Api(){
            @Override String request(String url,String type,String key,String body,int max)throws IOException{
                check(key==null && body==null,"no secrets in README request");
                if(url.startsWith(RAW))throw new Problem("missing",404);
                check(url.startsWith(GITHUB+"/repos/"),"default README fallback");
                return "仓库使用其他格式的项目说明。";
            }
        };
        check(fallback.readme(g.current()).contains("其他格式"),"README fallback");
        System.out.println("PASS: refresh, priorities, cache, key revocation, rate limits, opt out, tags");
    }
}
