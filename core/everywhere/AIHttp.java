package everywhere;

import java.io.*;
import java.net.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import okhttp3.*;
import okio.BufferedSink;

// AI credentials never share the GitHub routing client, its custom DNS or redirects.
final class AIHttp {
    private static final OkHttpClient CLIENT=new OkHttpClient.Builder()
            .followRedirects(false).followSslRedirects(false).retryOnConnectionFailure(false).build();

    static String send(String url,String key,String body,int seconds,ChatProvider session)throws IOException{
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
        Call call=client.build().newCall(request.build());
        session.started(call);
        try(Response response=call.execute()){
            if(!response.isSuccessful())throw problem(response);
            int max=body==null?2_000_000:512_000;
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
        }catch(Api.Problem e){throw e;}
        catch(InterruptedIOException e){throw new Api.Problem("连接超时或已取消",0);}
        catch(javax.net.ssl.SSLException e){throw new Api.Problem("HTTPS 验证失败，请检查证书",0);}
        catch(IOException e){throw new Api.Problem("无法连接，请检查地址、网络和服务状态",0);}
        finally{session.finished(call);}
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
