package everywhere;

import java.io.*;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.SocketException;
import java.security.cert.*;
import javax.net.ssl.SSLException;
import javax.net.ssl.SSLPeerUnverifiedException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import okio.BufferedSink;

// AI credentials never share the GitHub routing client, its custom DNS or redirects.
final class AIHttp implements ChatProvider.Transport {
    private static final OkHttpClient CLIENT=new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build();

    private final ModelProfile.Route route;
    private volatile long directSince;

    AIHttp(ModelProfile profile){
        route=profile.windowsDeepSeek() && profile.route!=null ? profile.route : ModelProfile.Route.SYSTEM;
    }
    // Track the actual route and TLS phase. A rejected certificate, a timeout, or a
    // failure after the start of HTTP headers must never replay a paid request.
    static final class Attempt extends okhttp3.EventListener {
        private boolean proxy,handshaking,sent;
        @Override public void connectStart(Call call,InetSocketAddress address,Proxy route){
            proxy=route.type()==Proxy.Type.HTTP;
        }
        @Override public void secureConnectStart(Call call){handshaking=true;}
        @Override public void secureConnectEnd(Call call,Handshake handshake){handshaking=false;}
        @Override public void requestHeadersStart(Call call){sent=true;}
        boolean interrupted(IOException failure){return proxy && unsentDisconnect(failure);}
        boolean unsentDisconnect(IOException failure){
            if(!handshaking || sent || certificate(failure))return false;
            for(Throwable cause=failure;cause!=null;cause=cause.getCause()){
                if(cause instanceof InterruptedIOException)return false;
                if(cause instanceof EOFException || cause instanceof SocketException)return true;
            }
            return false;
        }
        Api.Problem problem(IOException e){
            return unsentDisconnect(e)?new HandshakeInterrupted():failure(e);
        }
    }
    private static boolean certificate(IOException error){
        for(Throwable cause=error;cause!=null;cause=cause.getCause()){
            if(cause instanceof SSLPeerUnverifiedException || cause instanceof CertificateException ||
                    cause instanceof CertPathValidatorException || cause instanceof CertPathBuilderException)return true;
        }
        return false;
    }
    static final class CertificateProblem extends Api.Problem {
        CertificateProblem(){super("模型服务证书验证失败，请检查系统时间、服务地址或代理证书",0);}
    }
    static final class HandshakeInterrupted extends Api.Problem {
        HandshakeInterrupted(){super("安全连接中断，摘要请求未发出",0);}
    }
    static Api.Problem failure(IOException e){
        if(e instanceof Api.Problem)return (Api.Problem)e;
        if(certificate(e))return new CertificateProblem();
        if(e instanceof SSLException)return new Api.Problem("模型服务的安全连接中断，请检查网络或代理",0);
        if(e instanceof InterruptedIOException)return new Api.Problem("连接超时或已取消",0);
        return new Api.Problem("无法连接，请检查地址、网络和服务状态",0);
    }

    @Override public String send(String url,String key,String body,int seconds,ChatProvider session)throws IOException{
        OkHttpClient.Builder client=CLIENT.newBuilder().connectTimeout(Math.min(seconds,11),TimeUnit.SECONDS)
                .readTimeout(seconds,TimeUnit.SECONDS).writeTimeout(seconds,TimeUnit.SECONDS)
                .callTimeout(seconds,TimeUnit.SECONDS);
        if(url.startsWith("http://")){
            if(!"127.0.0.1".equals(java.net.URI.create(url).getHost()) || !key.isEmpty())
                throw new Api.Problem("拒绝非本机明文连接",0);
            client.proxy(Proxy.NO_PROXY);
        }
        Request.Builder request=new Request.Builder().url(url).header("Accept","application/json");
        if(!key.isEmpty())request.header("Authorization","Bearer "+key);
        if(body!=null){
            byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
            request.post(new RequestBody(){
                public MediaType contentType(){return MediaType.get("application/json; charset=utf-8");}
                public long contentLength(){return bytes.length;}
                public boolean isOneShot(){return true;}
                public void writeTo(BufferedSink out)throws IOException{out.write(bytes);}
            });
        }
        Request message=request.build();
        boolean official=url.startsWith(ModelProfile.Kind.DEEPSEEK.base+"/");
        long start=System.nanoTime(),last=directSince;
        boolean cached=last!=0 && start-last<TimeUnit.MINUTES.toNanos(5);
        boolean direct=official && (route==ModelProfile.Route.DIRECT || route==ModelProfile.Route.AUTO && cached);
        if(direct)client.proxy(Proxy.NO_PROXY);
        Attempt attempt=new Attempt();
        try{
            return execute(client.eventListener(attempt).build(),message,session,false);
        }catch(IOException error){
            if(direct && cached && !(error instanceof Api.Problem))directSince=0;
            if(!official || route!=ModelProfile.Route.AUTO || direct || !attempt.interrupted(error))
                throw attempt.problem(error);
            long remaining=TimeUnit.SECONDS.toMillis(seconds)-TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start);
            if(remaining<=0)throw failure(error);
            Attempt second=new Attempt();
            try{
                return execute(client.proxy(Proxy.NO_PROXY).callTimeout(remaining,TimeUnit.MILLISECONDS)
                        .eventListener(second).build(),message,session,true);
            }catch(IOException failure){throw second.problem(failure);}
        }
    }
    private String execute(OkHttpClient client,Request request,ChatProvider session,boolean fallback)throws IOException{
        Call call=client.newCall(request);
        session.started(call);
        try(Response response=call.execute()){
            if(fallback)directSince=System.nanoTime();
            if(!response.isSuccessful())throw problem(response);
            int max=request.body()==null?2_000_000:512_000;
            if(response.body()==null || response.body().contentLength()>max)
                throw new Api.Problem("服务响应过大或为空",0);
            try(InputStream in=response.body().byteStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                byte[] b=new byte[8192];int n;
                while((n=in.read(b))!=-1){
                    if(out.size()+n>max)throw new Api.Problem("服务响应过大",0);
                    out.write(b,0,n);
                }
                return out.toString("UTF-8");
            }
        }finally{session.finished(call);}
    }
    private static Api.Problem problem(Response response){
        int status=response.code(),delay=0;
        String reason;
        switch(status){
            case 401:case 403: reason="请检查密钥和模型访问权限";break;
            case 402:reason="账户余额不足";break;
            case 400:case 404:case 422:reason="请检查基础地址和模型名称";break;
            case 429:
                reason="请求受限，请稍后再试";
                try{delay=Math.min(86400,Math.max(0,Integer.parseInt(response.header("Retry-After","0"))))*1000;}
                catch(NumberFormatException ignored){}
                break;
            default:reason=status>=300 && status<400?"已拒绝重定向，请填写最终地址":"模型服务请求失败";
        }
        return new Api.Problem(reason+" · HTTP "+status,status,delay);
    }
}
