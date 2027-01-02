package everywhere;

import com.google.gson.JsonPrimitive;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static everywhere.Checks.*;

final class ModelChecks {
    static class Platform extends BatchChecks.Context {
        String last="",value="";
        boolean allow=true;
        @Override public void confirm(String message,Runnable accept){last=message;if(allow)accept.run();}
        @Override public void edit(String title,String hint,String initial,java.util.function.Consumer<String> accept){
            accept.accept(value);
        }
    }
    static class Service extends Checks.Fake {
        AtomicInteger probes=new AtomicInteger();
        volatile boolean broken;
        @Override AIProvider provider(ModelProfile p,String secret)throws IOException{
            return new ChatProvider(p,secret,(url,key,body,timeout,session)->{
                probes.incrementAndGet();
                if(broken)throw new Api.Problem("未授权 · HTTP 401",401);
                if(body==null)return "{\"models\":[{\"name\":\"qwen3:4b\"},{\"name\":\"test:1\"}]}";
                check(body.contains("连接测试") && !body.contains("sample/"),"test payload");
                return ProviderChecks.reply(true,new JsonPrimitive("{\"ok\":true}"));
            });
        }
    }
    static File folder()throws IOException{return Files.createTempDirectory(Paths.get("build"),"models").toFile();}
    static void run()throws Exception{
        migrationAndUI();
        switching();
        interruptedSearch();
        System.out.println("PASS: profile migration, credential binding, settings, probes, switching, concurrency, attribution");
    }
    private static void migrationAndUI()throws Exception{
        Platform h=new Platform();Service api=new Service();
        File dir=folder();
        Project p=project("saved","rust");
        State old=new State();
        old.sealedKey=h.seal("sk-example");
        old.saved.add(p);old.feed.add(p);old.batches.add(1);
        old.summaries.put(p.summaryId(),"旧版已缓存的摘要。");
        old.firstCard=0;old.cardOffset=19;old.prefetch=false;
        com.google.gson.JsonObject legacy=State.GSON.toJsonTree(old).getAsJsonObject();
        for(String k:Arrays.asList("models","defaultModel","summarySources"))legacy.remove(k);
        Path file=dir.toPath().resolve("everywhere.json");
        Files.writeString(file,legacy.toString());

        App a=new App(h,dir,api);
        ModelSettings m=a.models;
        check(a.configured() && a.state.models.size()==1 && m.active().unlock(h).equals("sk-example"),
                "old DeepSeek credential");
        check(!a.state.prefetch && a.state.cardOffset==19 && a.saved(p) && a.display(p).contains("旧版"),"preserve state");
        a.go(App.SETTINGS);
        Screen ui=new Screen(a);
        render(ui,"model-overview",390,825);
        ui.hit(ui.x+ui.cw/2,ui.y+50+50+47+50+6+36+25).run();
        check(a.page==App.MODELS,"settings route");
        render(ui,"model-list",1120,809);
        if(m.active().windowsDeepSeek()){
            m.edit(m.active());
            render(ui,"model-route",880,760);
            check(m.draft.route==ModelProfile.Route.AUTO,"old configuration uses auto");
            m.route(ModelProfile.Route.DIRECT.ordinal());
            check(!m.draft.sameSettings(m.active()) && m.active().route==ModelProfile.Route.AUTO,"route edit isolation");
            ModelProfile copy=State.GSON.fromJson(State.GSON.toJson(m.draft),ModelProfile.class);
            check(copy.route==ModelProfile.Route.DIRECT && copy.unlock(h).equals("sk-example"),"route persists with credential binding");
            m.back();
        }
        m.edit(new ModelProfile(ModelProfile.Kind.COMPATIBLE));
        h.value="https://gateway.example.org/v1";m.address();
        m.key();
        h.value="custom-chat";m.model();
        h.value="2";m.number(true);
        h.value="90";m.number(false);
        check(m.draft.parallelism==2 && m.draft.timeout==90,"editor numbers");
        ModelProfile tampered=new ModelProfile(m.draft);
        tampered.model="sk-example";
        ProviderChecks.rejected(()->tampered.unlock(h));
        tampered.model=m.draft.model;
        tampered.base="https://other.example.org/v1";
        ProviderChecks.rejected(()->tampered.unlock(h));
        h.value="https://gateway.example.org/other";m.address();
        check(m.draft.sealed.isEmpty(),"clear credential on path change");
        m.check(true);check(!m.busy() && api.probes.get()==0,"missing key stops request");
        m.key();m.save();
        check(a.state.models.size()==2 && m.active().kind==ModelProfile.Kind.DEEPSEEK,"save secondary");
        a.toast="";
        m.edit(new ModelProfile(ModelProfile.Kind.OLLAMA));
        m.check(true);h.until(()->!m.busy());
        check(m.choices.size()==2,"list results");
        render(ui,"model-choices",390,825);
        ui.hit(ui.x+50,ui.y+50).run();
        check(m.choices==null && m.draft.model.equals("qwen3:4b"),"tap selection");
        h.allow=false;m.check(false);
        check(h.last.contains("计费") && !m.busy() && api.probes.get()==1,"probe only on consent");
        h.allow=true;m.check(false);h.until(()->!m.busy());
        check(!m.failed && m.status.contains("ms") && m.status.contains("成功"),"probe latency");
        render(ui,"model-ollama",390,825);
        m.save();
        ModelProfile ollama=a.state.models.get(2);
        m.activate(ollama);
        check(a.configured() && m.active()==ollama && ollama.sealed.isEmpty(),"keyless active");
        check(api.probes.get()==2 && a.display(p).contains("旧版"),"no paid regeneration on switch");
        a.toast="";a.setTheme(2);
        render(ui,"model-list-night",390,825);
        m.edit(a.state.models.get(1));api.broken=true;
        m.check(false);h.until(()->!m.busy());
        check(m.failed && m.status.contains("401") && m.status.contains("ms"),"probe failure");
        render(ui,"model-editor-night",1120,809);
        render(ui,"model-small",320,580);
        a.scroll=a.maxScroll;
        render(ui,"model-small-bottom",320,580);
        h.value="changed";m.model();a.back();
        check(a.state.models.get(1).model.equals("custom-chat"),"cancel draft");
        m.edit(ollama);m.check(true);a.back();h.process();
        check(m.draft==null && m.status.isEmpty() && !m.busy(),"ignore old probe");
        a.close();
        String json=Files.readString(file);
        check(!json.contains("sk-example") && !json.contains("user secret"),"no plaintext");
        State restored=State.read(dir);
        check(restored.models.size()==3 && restored.models.get(1).unlock(h).equals("sk-example")
                && restored.sealedKey.isEmpty(),"persisted encrypted profiles");
        App b=new App(h,dir,api);
        check(b.configured() && b.models.active().kind==ModelProfile.Kind.OLLAMA,"default after restart");
        b.models.edit(b.models.active());b.models.delete();
        check(!b.configured() && b.state.models.size()==2 && b.display(p).contains("旧版"),"delete preserves cache");
        b.models.activate(b.state.models.get(1));b.models.disable();
        check(!b.configured() && b.state.models.size()==2,"disable keeps profiles");
        b.close();
    }

    private static void interruptedSearch()throws Exception{
        Platform h=new Platform();
        ModeChecks.TestApi api=new ModeChecks.TestApi();
        App a=new App(h,folder(),api);
        a.state.prefetch=false;
        a.modelChanged(official(api));
        a.smart("离线字幕");
        // The old model has replied, but its UI callback is still queued.
        a.topicWorker.submit(()->{}).get(5,TimeUnit.SECONDS);
        a.modelChanged(official(api));
        h.process();
        check(!a.loading && !a.planning && a.browse.terms.isEmpty() && api.terms.isEmpty(),
                "stale search callback must not start GitHub requests");
        a.load(false);
        a.topicWorker.submit(()->{}).get(5,TimeUnit.SECONDS);
        h.process();h.idle(a);
        check(api.plans==2 && a.browse.terms.contains("subtitle editor"),"explicit retry uses current model");
        a.close();
    }

    private static void switching()throws Exception{
        Platform h=new Platform();
        BatchChecks.Mock api=new BatchChecks.Mock();
        api.gate=new Semaphore(0);
        App a=BatchChecks.app(h,api,8);
        ModelProfile first=new ModelProfile(ModelProfile.Kind.DEEPSEEK);
        first.protect(h,"sk-example");first.parallelism=2;
        a.models.activate(first);
        h.until(()->api.starts.size()==2);
        check(api.peak.get()==2,"profile parallelism respected");
        AIProvider original=a.summaries.providerFor(AIProvider.Task.CLASSIFY);
        a.models.edit(first);a.models.save();
        check(a.summaries.providerFor(AIProvider.Task.CLASSIFY)==original && api.starts.size()==2,
                "saving an unchanged model must not interrupt in-flight requests");
        AtomicBoolean stale=new AtomicBoolean();
        Runnable oldPlan=a.summaries.plan("test",result->stale.set(true));
        Runnable oldTopics=a.summaries.suggestions("test",result->stale.set(true));
        List<String> started=new ArrayList<>(api.starts);
        ModelProfile second=new ModelProfile(first);second.model="different";second.parallelism=1;
        a.models.activate(second);
        oldPlan.run();oldTopics.run();
        check(!stale.get(),"old topic/search requests cancelled");
        api.gate.release(30);
        h.idle(a);
        check(a.summaryCount()==6 && api.starts.size()==8,"no duplicate in-flight paid requests");
        for(Project p:a.state.feed){
            if(started.contains(p.name))check(a.state.summary(p)==null,"stale completion");
            else check(a.state.summarySources.get(p.summaryId()).equals(second.label()),"source mismatch");
        }
        a.models.activate(first);
        h.idle(a);
        check(a.summaryCount()==8 && api.starts.size()==10,"fill only missing summaries");
        a.close();
        State persisted=State.read(a.directory);
        check(persisted.summarySources.size()==8 && persisted.summarySources.containsValue(second.label()),"durable origin");
    }
}
