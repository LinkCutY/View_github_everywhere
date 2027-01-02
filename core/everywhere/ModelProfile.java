package everywhere;

import java.io.IOException;
import java.net.URI;
import java.util.UUID;

// Only encrypted credentials are persisted. The editor and every background session own a copy.
final class ModelProfile {
    enum Kind {
        DEEPSEEK("DeepSeek", "https://api.deepseek.com", "deepseek-flash"),
        COMPATIBLE("OpenAI 兼容", "https://api.openai.com/v1", ""),
        OLLAMA("Ollama", "http://127.0.0.1:11434", "");
        final String title, base, model;
        Kind(String title,String base,String model){
            this.title=title;this.base=base;this.model=model;
        }
    }
    enum Route { AUTO, SYSTEM, DIRECT }
    Route route=Route.AUTO;
    boolean windowsDeepSeek(){
        return kind==Kind.DEEPSEEK && kind.base.equals(base) && System.getProperty("os.name","").startsWith("Windows");
    }
    String id, base, model, sealed="";
    Kind kind;
    int parallelism, timeout;

    ModelProfile(Kind kind){
        id=UUID.randomUUID().toString();
        this.kind=kind;
        base=kind.base;
        model=kind.model;
        parallelism=kind==Kind.OLLAMA?1:5;
        timeout=kind==Kind.OLLAMA?120:45;
    }
    ModelProfile(ModelProfile p){
        id=p.id;kind=p.kind;base=p.base;model=p.model;sealed=p.sealed;
        parallelism=p.parallelism;timeout=p.timeout;
        route=p.route==null?Route.AUTO:p.route;
    }
    String label(){
        String label=kind.title+" · "+model;
        if(kind.base.equals(base))return label;
        try{return label+" · "+URI.create(base).getHost();}
        catch(IllegalArgumentException invalid){return label;}
    }
    boolean sameSettings(ModelProfile other){
        return other!=null && id.equals(other.id) && route==other.route && kind==other.kind && base.equals(other.base)
                && model.equals(other.model) && sealed.equals(other.sealed)
                && parallelism==other.parallelism && timeout==other.timeout;
    }
    boolean local(){return kind==Kind.OLLAMA && base.startsWith("http://");}
    static boolean validModel(String name){
        return name!=null && name.matches("[\\p{L}\\p{N}._:+@/-][\\p{L}\\p{N}._:+@/ -]{0,179}");
    }

    // Reject credentials, query parameters, fragments and ambiguous URL forms before saving.
    static String normalize(Kind kind,String input)throws IOException{
        try{
            URI uri=new URI(input.trim().replaceFirst("/+$",""));
            String host=uri.getHost(), path=uri.getRawPath();
            int port=uri.getPort();
            if(host==null || uri.getRawUserInfo()!=null || uri.getRawQuery()!=null ||
                    uri.getRawFragment()!=null || port==0 || port>65535 ||
                    uri.getRawAuthority().endsWith(":") || !path.matches("(/[A-Za-z0-9._~-]+)*") ||
                    !path.equals(uri.normalize().getRawPath()) || path.contains("/../") ||
                    path.endsWith("/..") || input.length()>400)throw new IllegalArgumentException();
            boolean loopback=host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1");
            boolean plain="http".equalsIgnoreCase(uri.getScheme()) && kind==Kind.OLLAMA && loopback;
            if(!plain && !"https".equalsIgnoreCase(uri.getScheme()))throw new IllegalArgumentException();
            String result=(plain?"http://127.0.0.1":"https://"+host.toLowerCase(java.util.Locale.ROOT))
                    +(port<0?"":":"+port)+path;
            if(kind==Kind.DEEPSEEK && !result.equals(kind.base))throw new IllegalArgumentException();
            if(path.endsWith("/chat/completions") || path.endsWith("/api/chat") ||
                    path.endsWith("/models") || path.endsWith("/api/tags") ||
                    (kind==Kind.OLLAMA && path.endsWith("/api")))
                throw new IOException("请填写基础地址，不含具体接口路径");
            return result;
        }catch(IllegalArgumentException | java.net.URISyntaxException e){
            throw new IOException("请使用 HTTPS 基础地址，HTTP 仅限本机 Ollama");
        }
    }
    void changeBase(String input)throws IOException{
        String next=normalize(kind,input);
        if(!next.equals(base)){base=next;sealed="";}
    }
    void validate(boolean requireModel)throws IOException{
        if(kind==null || base==null || sealed==null || id==null || id.isEmpty() ||
                !normalize(kind,base).equals(base))throw new IOException("模型地址无效，请检查配置");
        if(requireModel && !validModel(model))throw new IOException("请填写有效的模型名称");
        if(parallelism<1 || parallelism>SummaryQueue.WRITERS || timeout<5 || timeout>300)
            throw new IOException("并发应为 1～5，超时应为 5～300 秒");
    }

    private String binding(){return kind.name()+"\n"+base+"\n";}
    void protect(Host host,String secret)throws IOException{
        validate(false);
        if(local())throw new IOException("本机 HTTP 连接不发送密钥");
        if(!secret.matches("[!-~]{1,1024}"))throw new IOException("请输入有效的 API 密钥");
        if(inPublicField(secret))throw new IOException("请勿在地址或模型名称中填写密钥");
        try{sealed=host.seal(binding()+secret);}
        catch(Exception e){throw new IOException("系统无法加密保存密钥");}
    }
    private boolean inPublicField(String secret){
        return secret.length()>=8 && (base.contains(secret) || model.contains(secret));
    }
    String unlock(Host host)throws IOException{
        validate(false);
        if(sealed.isEmpty()){
            if(kind==Kind.OLLAMA)return "";
            throw new IOException("请先填写 API 密钥");
        }
        if(local())throw new IOException("本机 HTTP 连接不发送密钥");
        try{
            String value=host.unseal(sealed);
            if(value.startsWith(binding()))value=value.substring(binding().length());
            // 2.0.0 sealed only the key. It can only be used at the fixed official endpoint.
            else if(kind!=Kind.DEEPSEEK)throw new IOException();
            if(!value.matches("[!-~]{1,1024}") || inPublicField(value))throw new IOException();
            return value;
        }catch(Exception e){throw new IOException("密钥无法解密或地址已变化，请重新填写");}
    }
}
