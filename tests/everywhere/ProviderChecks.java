package everywhere;

import com.google.gson.*;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static everywhere.Checks.check;

final class ProviderChecks {
    interface Action {void run() throws Exception;}
    static void rejected(Action action)throws Exception{
        try{action.run();throw new AssertionError("invalid request accepted");}
        catch(IOException expected){check(!expected.getMessage().contains("sk-example"),"secret in error");}
    }
    static String reply(boolean local,JsonElement content){
        JsonObject message=new JsonObject();
        message.add("content",content);
        JsonObject root=new JsonObject();root.add("message",message);
        return local?root.toString():"{\"choices\":["+root+"]}";
    }

    static void run()throws Exception{
        for(ModelProfile.Kind kind:ModelProfile.Kind.values())exercise(kind);
        for(String url:Arrays.asList("http://example.com","http://127.0.0.1.evil.invalid",
                "https://a:b@example.org/path","https://x/v1?api_key=sk-example","https://x/v1#frag",
                "https://a/x/../v1","https://a/%2e%2e","https://a/v1/chat/completions","file:///tmp/file",
                "http://localhost:11434/api","http://10.0.2.2:11434","http://localhost@other","http://127.0.0.1:65536"))
            rejected(()->ModelProfile.normalize(ModelProfile.Kind.OLLAMA,url));
        rejected(()->ModelProfile.normalize(ModelProfile.Kind.COMPATIBLE,"http://localhost:8080"));
        rejected(()->ModelProfile.normalize(ModelProfile.Kind.DEEPSEEK,"https://other.invalid"));
        check("http://127.0.0.1:11434".equals(ModelProfile.normalize(ModelProfile.Kind.OLLAMA,
                "http://localhost:11434/")),"normalize localhost");
        ModelProfile p=new ModelProfile(ModelProfile.Kind.DEEPSEEK);
        for(String raw:Arrays.asList("html","{}","{\"choices\":[]}","{\"error\":\"sk-example\"}",
                reply(false,new JsonPrimitive("missing JSON")),reply(false,new JsonPrimitive("{\"summary\":\"sk-example\"}")))){
            AIProvider bad=new ChatProvider(p,"sk-example",(u,k,b,t,s)->raw);
            rejected(()->bad.complete(AIProvider.Task.SEARCH,"test","input"));
        }
        ModelProfile gateway=new ModelProfile(ModelProfile.Kind.COMPATIBLE);
        gateway.model="proxy-model";
        AIProvider shortKey=new ChatProvider(gateway,"x",(u,k,b,t,s)->
                reply(false,new JsonPrimitive("{\"category\":\"example\"}")));
        check(shortKey.complete(AIProvider.Task.CLASSIFY,"category","input").has("category"),"short gateway token");
        p.timeout=301;rejected(()->p.validate(true));
        p.timeout=15;p.parallelism=0;rejected(()->p.validate(true));
        loopback();
        stalled(false);
        stalled(true);
        System.out.println("PASS: DeepSeek / compatible / Ollama payloads, JSON, HTTP, limits, no redirects");
    }

    private static void exercise(ModelProfile.Kind kind)throws Exception{
        ModelProfile p=new ModelProfile(kind);
        boolean local=kind==ModelProfile.Kind.OLLAMA;
        if(kind==ModelProfile.Kind.COMPATIBLE)p.changeBase("https://models.example.org/gateway/v1/");
        p.model=local?"llama3.2:3b":"vendor/one";
        p.timeout=27;
        AtomicInteger calls=new AtomicInteger();
        ChatProvider provider=new ChatProvider(p,local?"":"sk-example",(url,key,body,seconds,session)->{
            check(url.startsWith(p.base+"/") && seconds==27 && key.equals(local?"":"sk-example"),"service binding");
            if(body==null){
                check(url.endsWith(local?"/api/tags":"/models"),"model list path");
                return local?"{\"models\":[{\"name\":\"llama3.2:3b\"},{\"model\":\"llama3.2:3b\"}]}":
                        "{\"data\":[{\"id\":\"vendor/one\"},{\"id\":\"bad\\nname\"}]}";
            }
            check(url.equals(p.base+(local?"/api/chat":"/chat/completions")),"chat path");
            JsonObject req=JsonParser.parseString(body).getAsJsonObject();
            check(!req.get("stream").getAsBoolean() && req.get("model").getAsString().equals(p.model),"model");
            check(req.has("response_format")== (kind==ModelProfile.Kind.DEEPSEEK) &&
                    req.has("thinking")==req.has("response_format") && req.has("max_tokens")==req.has("thinking"),
                    "unsupported arguments");
            check(local==req.has("format") && !body.contains("sk-example"),"native format and key");
            int index=calls.getAndIncrement();
            switch(index){
                case 0:
                    check(body.contains("文档内容"),"summary evidence");
                    return reply(local,new JsonPrimitive("```json\n{\"summary\":\"将文档整理成笔记。\"}\n```"));
                case 1:
                    check(body.contains("旧版摘要"),"rewrite context");
                    return reply(local,JsonParser.parseString("{\"summary\":\"输入文档，输出可检索的笔记。\"}"));
                case 2:
                    JsonArray blocks=new JsonArray();
                    JsonObject part=new JsonObject();part.addProperty("text","{\"queries\":[\"offline notes\",\"user:anyone\"]}");
                    blocks.add(part);return reply(local,blocks);
                case 3:return reply(local,new JsonPrimitive("<think>...</think>\n{\"topics\":{\"notes\":\"笔记\"}}"));
                default:return reply(local,new JsonPrimitive("{\"category\":\"开发工具\"}"));
            }
        });
        check(provider.models().equals(Collections.singletonList(p.model)),"model list");
        Api api=new Api();
        Project sample=Checks.project("notes","notes");
        check(api.summarize(sample,provider,null,"文档内容").summary.contains("笔记"),"summary");
        check(api.summarize(sample,provider,"旧版摘要","文档内容").summary.contains("可检索"),"rewrite");
        check(api.intent("笔记",provider).terms.equals(Collections.singletonList("offline notes")),"queries");
        check(api.suggested("笔记",provider).containsKey("notes"),"topics");
        check(provider.complete(AIProvider.Task.CLASSIFY,"分类","editor").has("category"),"partner interface");
        provider.cancel();
        try{provider.models();throw new AssertionError("cancel did not prevent call");}catch(InterruptedIOException expected){}
        check(calls.get()==5,"requests not replayed");
    }

    private static void stalled(boolean cancel)throws Exception{
        CountDownLatch arrived=new CountDownLatch(1),release=new CountDownLatch(1);
        AtomicInteger seen=new AtomicInteger();
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        server.createContext("/api/chat",exchange->{
            seen.incrementAndGet();arrived.countDown();
            try{release.await(12,TimeUnit.SECONDS);}
            catch(InterruptedException stop){Thread.currentThread().interrupt();}
            finally{exchange.close();}
        });
        ExecutorService worker=Executors.newSingleThreadExecutor();
        server.start();
        try{
            ModelProfile p=new ModelProfile(ModelProfile.Kind.OLLAMA);
            p.changeBase("http://localhost:"+server.getAddress().getPort());
            p.model="test:1";p.timeout=cancel?120:5;
            AIProvider client=new Api().provider(p,"");
            Future<?> work=worker.submit(()->client.complete(AIProvider.Task.TEST,"test","ping"));
            check(arrived.await(3,TimeUnit.SECONDS),"loopback request missing");
            if(cancel)client.cancel();
            try{work.get(cancel?3:8,TimeUnit.SECONDS);throw new AssertionError("stalled call succeeded");}
            catch(ExecutionException e){
                check(e.getCause() instanceof IOException && seen.get()==1,"unexpected retry or exception");
            }
        }finally{release.countDown();worker.shutdownNow();server.stop(0);}
    }

    // No external listener or cloud credentials. Exercise actual OkHttp and redirect behavior.
    private static void loopback()throws Exception{
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        AtomicInteger count=new AtomicInteger();
        AtomicBoolean safe=new AtomicBoolean(true);
        server.createContext("/",exchange->{
            try{
                if(exchange.getRequestHeaders().getFirst("Authorization")!=null)safe.set(false);
                int n=count.incrementAndGet(),status=200;
                String path=exchange.getRequestURI().getPath();
                String data="{\"models\":[{\"name\":\"test:1\"}]}";
                if(n==1 && !path.equals("/api/tags"))safe.set(false);
                if(n==2){
                    if(!path.equals("/api/chat") || !"POST".equals(exchange.getRequestMethod()))safe.set(false);
                    data=reply(true,new JsonPrimitive("{\"ok\":true}"));
                }
                if(n==3){status=302;exchange.getResponseHeaders().add("Location","/unexpected");}
                if(n==4){status=429;exchange.getResponseHeaders().add("Retry-After","7");}
                if(n==5){status=401;data="secret internal error sk-example";}
                if(n==6)data="x".repeat(512001);
                byte[] bytes=data.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(status,bytes.length);
                exchange.getResponseBody().write(bytes);
            }finally{exchange.close();}
        });
        server.start();
        try{
            ModelProfile p=new ModelProfile(ModelProfile.Kind.OLLAMA);
            p.changeBase("http://localhost:"+server.getAddress().getPort());
            p.model="test:1";
            rejected(()->new Api().provider(p,"sk-example"));
            AIProvider model=new Api().provider(p,"");
            check(model.models().contains("test:1"),"HTTP list");
            check(model.complete(AIProvider.Task.TEST,"ok","").get("ok").getAsBoolean(),"HTTP test");
            rejected(model::models);
            try{model.models();throw new AssertionError("missing throttle");}
            catch(Api.Problem e){check(e.status==429 && e.retryDelay==7000,"retry after");}
            rejected(model::models);
            rejected(()->model.complete(AIProvider.Task.TEST,"ok",""));
            check(safe.get() && count.get()==6,"unexpected auth, retry or redirect");
        }finally{server.stop(0);}
    }
}
