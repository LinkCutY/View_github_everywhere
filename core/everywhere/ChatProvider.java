package everywhere;

import com.google.gson.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.Call;

// DeepSeek and compatible endpoints share the chat envelope. Ollama uses its native API.
final class ChatProvider implements AIProvider {
    interface Transport {
        String send(String url,String key,String body,int seconds,ChatProvider session)throws IOException;
    }
    private final ModelProfile profile;
    private final String key;
    private final Transport transport;
    private final Set<Call> calls=Collections.newSetFromMap(new ConcurrentHashMap<Call,Boolean>());
    private volatile boolean cancelled;

    ChatProvider(ModelProfile profile,String key,Transport transport)throws IOException{
        this.profile=new ModelProfile(profile);
        this.profile.validate(false);
        if(profile.local() && !key.isEmpty())throw new IOException("本机 HTTP 连接不发送密钥");
        this.key=key;
        this.transport=transport;
    }
    public int parallelism(){return profile.parallelism;}
    public String label(){return profile.label();}
    public void cancel(){
        cancelled=true;
        for(Call call:calls)call.cancel();
    }
    void started(Call call){
        calls.add(call);
        if(cancelled)call.cancel();
    }
    void finished(Call call){calls.remove(call);}
    private boolean ollama(){return profile.kind==ModelProfile.Kind.OLLAMA;}

    private JsonObject request(String path,JsonObject data)throws IOException{
        if(cancelled)throw new InterruptedIOException();
        String raw=transport.send(profile.base+path,key,data==null?null:data.toString(),profile.timeout,this);
        if(cancelled)throw new InterruptedIOException();
        // A gateway may echo an Authorization value in a diagnostic or even a successful response.
        if(sensitive(raw))throw new Api.Problem("响应包含敏感信息，已丢弃",0);
        try{
            JsonObject envelope=JsonParser.parseString(raw).getAsJsonObject();
            if(envelope.has("error"))throw new Api.Problem("模型服务返回错误，请核对配置",0);
            return envelope;
        }catch(RuntimeException malformed){throw invalid();}
    }
    private static Api.Problem invalid(){return new Api.Problem("模型响应格式不兼容，请检查地址和模型",0);}
    public List<String> models()throws IOException{
        JsonObject result=request(ollama()?"/api/tags":"/models",null);
        Set<String> names=new TreeSet<>();
        JsonElement list=result.get(ollama()?"models":"data");
        if(list==null || !list.isJsonArray())throw invalid();
        for(JsonElement item:list.getAsJsonArray()){
            if(!item.isJsonObject())continue;
            JsonObject obj=item.getAsJsonObject();
            JsonElement field=obj.get(ollama()?"name":"id");
            if(ollama() && field==null)field=obj.get("model");
            if(field!=null && field.isJsonPrimitive() && field.getAsJsonPrimitive().isString()){
                String name=field.getAsString().trim();
                if(ModelProfile.validModel(name) && !sensitive(name))names.add(name);
            }
        }
        return new ArrayList<>(names);
    }
    private boolean sensitive(String value){
        if(key.isEmpty())return false;
        // Some compatible gateways use short placeholder tokens. Avoid matching every JSON key.
        if(key.length()<8)return value.equals(key) || value.contains("\""+key+"\"") || value.contains("Bearer "+key);
        return value.contains(key);
    }
    public JsonObject complete(Task task,String instructions,String input)throws IOException{
        profile.validate(true);
        JsonObject req=new JsonObject();
        req.addProperty("model",profile.model);
        req.addProperty("stream",false);
        JsonArray messages=new JsonArray();
        messages.add(message("system",instructions+"\n只返回一个 JSON 对象，不要输出 Markdown 或解释。"));
        messages.add(message("user",input));
        req.add("messages",messages);
        if(ollama())req.addProperty("format","json");
        else if(profile.kind==ModelProfile.Kind.DEEPSEEK){
            boolean article=task==Task.SUMMARY || task==Task.REWRITE;
            req.addProperty("max_tokens",article?1350:task==Task.TEST?64:450);
            req.addProperty("temperature",article?0.3:0.2);
            JsonObject format=new JsonObject(),thinking=new JsonObject();
            format.addProperty("type","json_object");thinking.addProperty("type","disabled");
            req.add("response_format",format);req.add("thinking",thinking);
        }
        // Compatible servers get only the common fields. Never replay a paid call to probe options.
        JsonObject response=request(ollama()?"/api/chat":"/chat/completions",req);
        try{
            JsonObject reply=ollama()?response.getAsJsonObject("message"):
                    response.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message");
            JsonElement content=reply.get("content");
            JsonObject result;
            if(content.isJsonObject())result=content.getAsJsonObject();
            else{
                StringBuilder text=new StringBuilder();
                if(content.isJsonArray()){
                    for(JsonElement block:content.getAsJsonArray())
                        if(block.isJsonObject())text.append(Project.field(block.getAsJsonObject(),"text"));
                }else text.append(content.getAsString());
                String json=text.toString().trim().replaceFirst("(?is)^<think>.*?</think>\\s*","")
                        .replaceFirst("(?i)^```(?:json)?\\s*","").replaceFirst("\\s*```$","");
                result=JsonParser.parseString(json).getAsJsonObject();
            }
            if(sensitive(result.toString()))throw invalid();
            return result;
        }catch(RuntimeException malformed){throw invalid();}
    }
    private static JsonObject message(String role,String text){
        JsonObject msg=new JsonObject();
        msg.addProperty("role",role);msg.addProperty("content",text);
        return msg;
    }
}
