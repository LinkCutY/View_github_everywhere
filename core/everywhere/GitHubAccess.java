package everywhere;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import okhttp3.*;
import com.google.gson.*;

/** Optional private hosts file. The URL, SNI, certificate and Host header all use the real hostname. */
final class GitHubAccess {
    static final List<String> DOMAINS=Arrays.asList("github.com","api.github.com","raw.githubusercontent.com","user-images.githubusercontent.com");
    static final long LIFE=6*60*60*1000L;
    private final File file;
    private volatile Map<String,String> entries=Collections.emptyMap();
    private volatile long expires;
    private volatile OkHttpClient client;
    private final Map<String,Long> retry=new ConcurrentHashMap<>();
    volatile int candidates;
    volatile String status="使用系统网络";
    volatile Map<String,Integer> latency=Collections.emptyMap();

    GitHubAccess(File directory){
        file=new File(directory,"github.hosts");
        if(file.isFile() && file.length()<2000){
            try{
                Map<String,String> map=new LinkedHashMap<>();
                for(String line:Files.readAllLines(file.toPath(),StandardCharsets.US_ASCII)){
                    String[] pair=line.trim().split("\\s+");
                    if(pair.length==2 && DOMAINS.contains(pair[1]) && valid(pair[0]))map.put(pair[1],pair[0]);
                }
                long until=file.lastModified()+LIFE;
                if(until>System.currentTimeMillis() && until<=System.currentTimeMillis()+LIFE)apply(map,until);
                else status="上次测速已过期，使用系统网络";
            }catch(Exception ignored){}
        }
    }
    static boolean valid(String ip){
        if(!ip.matches("(?:[0-9]{1,3}\\.){3}[0-9]{1,3}"))return false;
        String[] parts=ip.split("\\.");
        for(String p:parts)if((p.length()>1 && p.startsWith("0")) || Integer.parseInt(p)>255)return false;
        int a=Integer.parseInt(parts[0]),b=Integer.parseInt(parts[1]),c=Integer.parseInt(parts[2]);
        return a>0 && a<224 && a!=10 && a!=127 && !(a==100 && b>=64 && b<128) &&
            !(a==169 && b==254) && !(a==172 && b>=16 && b<32) && !(a==192 && (b==168 || b==0)) &&
            !(a==198 && (b==18 || b==19 || b==51 && c==100)) && !(a==203 && b==0 && c==113);
    }
    static String hosts(Map<String,String> map){
        StringBuilder out=new StringBuilder();
        for(String host:DOMAINS){
            String ip=map.get(host);
            if(ip!=null && valid(ip))out.append(ip).append(' ').append(host).append('\n');
        }
        return out.toString();
    }
    Map<String,String> current(){return System.currentTimeMillis()<expires?entries:Collections.emptyMap();}
    private static OkHttpClient.Builder base(){
        return new OkHttpClient.Builder().protocols(Collections.singletonList(Protocol.HTTP_1_1)).followRedirects(false).followSslRedirects(false)
            .connectTimeout(3200,TimeUnit.MILLISECONDS).readTimeout(5500,TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false).callTimeout(8500,TimeUnit.MILLISECONDS);
    }
    private static OkHttpClient direct(Map<String,String> map){
        return base().proxy(Proxy.NO_PROXY).dns(host->{
            String address=map.get(host);
            if(address==null)throw new UnknownHostException(host);
            return Collections.singletonList(InetAddress.getByName(address));
        }).build();
    }
    private void apply(Map<String,String> map,long until){
        OkHttpClient old=client;
        entries=Collections.unmodifiableMap(new LinkedHashMap<>(map));
        client=map.isEmpty()?null:direct(entries);expires=until;retry.clear();
        if(old!=null)old.connectionPool().evictAll();
        status=map.isEmpty()?"使用系统网络":"已导入 "+map.size()+" 个域名，6 小时内有效";
    }
    void replace(Map<String,String> map)throws IOException{
        for(Map.Entry<String,String> item:map.entrySet())
            if(!DOMAINS.contains(item.getKey()) || !valid(item.getValue()))throw new IOException("Bad route");
        String text=hosts(map);
        if(!text.isEmpty()){
            Files.createDirectories(file.getParentFile().toPath());
            Path temp=new File(file.getParentFile(),"github.hosts.tmp").toPath();
            Files.write(temp,text.getBytes(StandardCharsets.US_ASCII));
            Files.move(temp,file.toPath(),StandardCopyOption.REPLACE_EXISTING);
        }else Files.deleteIfExists(file.toPath());
        apply(map,System.currentTimeMillis()+LIFE);
    }

    // Only public GET requests use these mappings. Any failure returns to the standard client.
    byte[] get(String url,String accept,int limit,boolean strict){
        OkHttpClient active=client;
        if(active==null || !url.startsWith("https://"))return null;
        String host=URI.create(url).getHost();
        if(host==null || !current().containsKey(host) || retry.getOrDefault(host,0L)>System.currentTimeMillis())return null;
        Request req=new Request.Builder().url(url).header("Accept",accept).header("User-Agent","GitHubEverywhere/2.1").build();
        try(Response res=active.newCall(req).execute()){
            if(!res.isSuccessful() || res.body()==null)return null;
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=res.body().byteStream()){
                byte[] buffer=new byte[16384];int n;
                while(bytes.size()<limit && (n=in.read(buffer,0,Math.min(buffer.length,limit-bytes.size())))!=-1)
                    bytes.write(buffer,0,n);
                if(strict && bytes.size()==limit && in.read()!=-1)return null;
            }
            return bytes.toByteArray();
        }catch(IOException e){retry.put(host,System.currentTimeMillis()+90000);return null;}
    }

    private static int test(String host,String ip){
        OkHttpClient route=direct(Collections.singletonMap(host,ip));
        long start=System.nanoTime();
        Request r=new Request.Builder().url("https://"+host+"/").head().header("User-Agent","GitHubEverywhere/2.1").build();
        try(Response result=route.newCall(r).execute()){
            if(result.handshake()!=null && (result.code()<400 || result.code()==404))
                return Math.max(1,(int)TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
        }catch(IOException ignored){}finally{route.connectionPool().evictAll();}
        return Integer.MAX_VALUE;
    }
    void refresh()throws Exception{
        Dns resolver=host->{
            List<InetAddress> answers=new ArrayList<>();
            for(int attempt=0;attempt<2 && answers.isEmpty();attempt++){
                HttpURLConnection call=null;
                try{
                    call=(HttpURLConnection)new URL("https://dns.alidns.com/resolve?name="+host+"&type=A").openConnection();
                    call.setRequestProperty("Accept","application/dns-json");
                    call.setInstanceFollowRedirects(false);call.setConnectTimeout(2300);call.setReadTimeout(2600);
                    if(call.getResponseCode()!=200)continue;
                    ByteArrayOutputStream out=new ByteArrayOutputStream();
                    try(InputStream in=call.getInputStream()){
                        byte[] buffer=new byte[1024];int n;
                        while(out.size()<16384 && (n=in.read(buffer))!=-1)out.write(buffer,0,n);
                    }
                    String body=out.toString("UTF-8");
                    JsonArray records=JsonParser.parseString(body).getAsJsonObject().getAsJsonArray("Answer");
                    if(records!=null)for(JsonElement elem:records){
                        JsonObject record=elem.getAsJsonObject();
                        String ip=record.get("data").getAsString();
                        if(record.get("type").getAsInt()==1 && valid(ip))answers.add(InetAddress.getByName(ip));
                    }
                }catch(Exception ignored){}finally{if(call!=null)call.disconnect();}
            }
            return answers;
        };
        ExecutorService pool=Executors.newFixedThreadPool(8,r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
        try{
            Map<String,Set<String>> ips=new LinkedHashMap<>();
            List<Callable<Void>> queries=new ArrayList<>();
            for(String host:DOMAINS){
                Set<String> set=Collections.synchronizedSet(new LinkedHashSet<>());ips.put(host,set);
                for(Dns dns:Arrays.asList(Dns.SYSTEM,resolver))queries.add(()->{
                    for(InetAddress addr:dns.lookup(host))if(valid(addr.getHostAddress()))set.add(addr.getHostAddress());
                    return null;
                });
            }
            pool.invokeAll(queries,5,TimeUnit.SECONDS);
            List<Callable<String[]>> probes=new ArrayList<>();
            for(String host:DOMAINS){
                int n=0;
                for(String address:ips.get(host).toArray(new String[0])){
                    if(n++>=3)break;
                    probes.add(()->new String[]{host,address,""+test(host,address)});
                }
            }
            candidates=probes.size();
            Map<String,String> chosen=new LinkedHashMap<>();Map<String,Integer> ms=new LinkedHashMap<>();
            for(Future<String[]> done:pool.invokeAll(probes,10,TimeUnit.SECONDS)){
                if(done.isCancelled())continue;
                try{
                    String[] result=done.get();int time=Integer.parseInt(result[2]);
                    if(time<ms.getOrDefault(result[0],Integer.MAX_VALUE)){
                        ms.put(result[0],time);chosen.put(result[0],result[1]);
                    }
                }catch(ExecutionException ignored){}
            }
            replace(chosen);latency=ms;
            if(chosen.isEmpty())status="未找到可用直连地址，已恢复系统网络";
        }finally{pool.shutdownNow();}
    }
}
