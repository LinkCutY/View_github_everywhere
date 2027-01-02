package everywhere;

import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;

final class PreviewCache {
    interface Decoder { Picture decode(byte[] bytes)throws Exception; }
    static final class Picture {
        final int width,height;
        final Object data;
        final boolean motion;
        Picture(int width,int height,Object data,boolean motion){
            this.width=width;this.height=height;this.data=data;this.motion=motion;
        }
    }
    static final int LIMIT=8*1024*1024;
    private static final Pattern IMG=Pattern.compile("(?is)!\\[([^\\]\\r\\n]{0,240})\\](?:\\(\\s*<?([^\\s)>]{1,2048})|\\[([^\\]\\r\\n]{0,240})\\])|<img\\b([^>]{1,2200})>");
    private static final Pattern REF=Pattern.compile("(?m)^ {0,3}\\[([^\\]\\r\\n]{1,240})\\]:[ \\t]*<?([^\\s>]{1,2048})");
    private static final Pattern SRC=Pattern.compile("(?i)\\bsrc\\s*=\\s*['\"]?([^'\"\\s>]+)");
    private static final Pattern IGNORE=Pattern.compile("(?i)badge|shields\\.io|sponsor|avatars?\\.|/actions/|codecov|paypal|donate|/icons?/|social-preview|/logo[.-]|[-_]logo\\.|^logo\\b|\\b(?:height|width)\\s*=\\s*[\"']?[1-9]\\d?['\" ]");
    private static final Pattern DEMO=Pattern.compile("(?i)screenshot|demo|preview|example|showcase|\\.gif|screen[-_ ]?shot|截图|示例|演示|预览|效果");
    private static final Pattern DECORATIVE=Pattern.compile("(?i)\\b(?:logo|banner|avatar|wordmark|branding|advert|sponsor|job-ad|header-image|star-history|donation|backers|alipay|ko-fi|wechat|weixin)\\b|[-_]logo|(?:^|[^a-z])qr(?:[-_ ]?code)?(?:[^a-z]|$)|\\b(?:height|width)\\s*=\\s*['\"]?\\d{1,2}px|徽标|赞助|二维码|扫码|打赏|加群|公众号|赞赏");
    static boolean trusted(URI uri){
        String host=uri.getHost();
        if(!"https".equalsIgnoreCase(uri.getScheme()) || host==null || uri.getUserInfo()!=null ||
                uri.getPort()!=-1 || uri.getPath()==null)return false;
        host=host.toLowerCase(Locale.ROOT);
        if(host.equals("github.com"))return uri.getPath().matches("/(?:user-attachments/assets/|[\\w.-]+/[\\w.-]+/assets/).+");
        return host.equals("raw.githubusercontent.com") || host.equals("user-images.githubusercontent.com")
                || host.equals("private-user-images.githubusercontent.com") || host.equals("camo.githubusercontent.com")
                || host.equals("objects.githubusercontent.com") || host.equals("media.githubusercontent.com")
                || host.equals("github.githubassets.com") || host.equals("github-production-user-asset-6210df.s3.amazonaws.com");
    }
    static List<URI> candidates(Project p,String markdown){
        LinkedHashSet<URI> best=new LinkedHashSet<>(),others=new LinkedHashSet<>(),heading=new LinkedHashSet<>();
        URI base=URI.create(Api.RAW+p.name+"/HEAD/");
        String raw=markdown.replaceAll("(?s)<!--.*?-->|\\x60{3}.*?\\x60{3}","");
        Map<String,String> refs=new HashMap<>();
        Matcher ref=REF.matcher(raw);
        while(ref.find())refs.putIfAbsent(ref.group(1).toLowerCase(Locale.ROOT),ref.group(2));
        Matcher match=IMG.matcher(raw);
        while(match.find() && best.size()+others.size()+heading.size()<35){
            String src=match.group(2);
            if(match.group(3)!=null){
                String key=match.group(3).isEmpty()?match.group(1):match.group(3);
                src=refs.get(key.toLowerCase(Locale.ROOT));
                if(src==null)continue;
            }else if(src==null){
                Matcher html=SRC.matcher(match.group(4));
                if(!html.find())continue;
                src=html.group(1);
            }
            if(IGNORE.matcher(match.group()).find() || IGNORE.matcher(src).find() || src.length()>2048
                    || DECORATIVE.matcher(match.group()).find() || DECORATIVE.matcher(src).find())continue;
            src=src.replace("&amp;","&").replace(" ","%20");
            if(src.startsWith("/") && !src.startsWith("//"))src=src.substring(1);
            src=src.replaceFirst("(?i)^https://github\\.com/([\\w.-]+/[\\w.-]+)/(?:raw|blob)/","https://raw.githubusercontent.com/$1/");
            try{
                URI uri=base.resolve(src).normalize();
                if(!trusted(uri) || uri.getPath().matches("(?i).*\\.(?:svg|mp4|webm|ico|html?)$"))continue;
                if(DEMO.matcher(match.group()).find() || DEMO.matcher(src).find())best.add(uri);
                else if(match.start()<250 || src.matches("(?i).*[-_](?:color|mono|logo|icon)\\.(?:png|jpe?g)"))heading.add(uri);
                else others.add(uri);
            }catch(IllegalArgumentException ignored){}
        }
        best.addAll(others);
        best.addAll(heading);
        return new ArrayList<>(best);
    }

    byte[] download(URI uri)throws IOException{
        for(int pass=0;pass<4 && trusted(uri);pass++){
            byte[] fast=app.api.access.get(uri.toString(),"image/gif,image/png,image/jpeg",LIMIT,true);
            if(fast!=null && fast.length>16 && (gif(fast) || (fast[0]&255)==137 && fast[1]=='P' || (fast[0]&255)==255 && (fast[1]&255)==216))return fast;
            HttpsURLConnection c=(HttpsURLConnection)uri.toURL().openConnection();
            try{
                c.setConnectTimeout(5500);c.setReadTimeout(8500);
                c.setRequestProperty("User-Agent","GitHubEverywhere-Desktop-Android/2.0");
                c.setRequestProperty("Accept","image/gif,image/png,image/jpeg");
                c.setInstanceFollowRedirects(false);
                int status=c.getResponseCode();
                if(status>=300 && status<400 && c.getHeaderField("Location")!=null){
                    uri=uri.resolve(c.getHeaderField("Location"));continue;
                }
                if(status!=200 || c.getContentLengthLong()>LIMIT)throw new IOException();
                try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){
                    byte[] buf=new byte[16384];
                    int n;
                    while((n=in.read(buf))!=-1){
                        if(out.size()+n>LIMIT || Thread.currentThread().isInterrupted())throw new IOException();
                        out.write(buf,0,n);
                    }
                    byte[] image=out.toByteArray();
                    if(image.length>16 && (gif(image) || (image[0]&255)==137 && image[1]=='P' ||
                            (image[0]&255)==255 && (image[1]&255)==216))return image;
                    throw new IOException();
                }
            }finally{c.disconnect();}
        }
        throw new IOException();
    }
    static boolean gif(byte[] data){return data.length>10 && data[0]=='G' && data[1]=='I' && data[2]=='F';}
    static boolean dimensions(int w,int h,boolean gif){
        return w>=200 && h>=105 && w<=(gif?2400:8192) && h<=(gif?2000:8192) &&
                (long)w*h<=(gif?2600000:20000000) && w<6*h && h<5*w;
    }

    private final App app;
    private final Decoder decoder;
    private final ExecutorService workers=Executors.newFixedThreadPool(2,r->{Thread t=new Thread(r);t.setDaemon(true);return t;});
    private final LinkedHashMap<String,Picture> cache=new LinkedHashMap<>(16,.75f,true);
    private final Set<String> active=new HashSet<>();
    private final LinkedHashSet<String> empty=new LinkedHashSet<>();
    private final LinkedHashMap<String,Project> waiting=new LinkedHashMap<>();
    private int generation;
    private boolean ticking;

    PreviewCache(App app){this.app=app;decoder=app.host.decoder();}
    Picture get(Project p){return app.state.previews?cache.get(p.version()):null;}
    void focus(Project p){
        if(!app.state.previews || decoder==null || app.closed)return;
        waiting.clear();
        enqueue(p);
        if(app.page==App.HOME){
            int index=app.state.position;
            for(int i=index+1;i<Math.min(index+3,app.state.feed.size());i++)enqueue(app.state.feed.get(i));
        }
        pump();
    }
    private void enqueue(Project p){
        String id=p.version();
        if(p.stars>=0 && !active.contains(id) && !empty.contains(id) && !cache.containsKey(id))waiting.put(id,p);
    }
    private void pump(){
        while(!app.closed && active.size()<2 && !waiting.isEmpty()){
            String id=waiting.keySet().iterator().next();
            Project p=waiting.remove(id);
            active.add(id);
            int token=generation;
            workers.execute(()->{
                Picture picture=null;
                try{
                    int attempts=0;
                    for(URI url:candidates(p,app.api.readme(p))){
                        if(++attempts>4 || Thread.currentThread().isInterrupted())break;
                        try{
                            picture=decoder.decode(download(url));
                            if(picture!=null)break;
                        }catch(Exception ignored){}
                    }
                }catch(Exception ignored){}
                Picture result=picture;
                app.host.post(()->{
                    active.remove(id);
                    if(app.closed)return;
                    if(token==generation){
                        if(result==null){
                            empty.add(id);
                            if(empty.size()>300)empty.remove(empty.iterator().next());
                        }else{
                            cache.put(id,result);
                            long weight=0;
                            for(Picture pic:cache.values())weight+=cost(pic);
                            while(cache.size()>1 && (cache.size()>10 || weight>34_000_000)){
                                String oldest=cache.keySet().iterator().next();
                                weight-=cost(cache.remove(oldest));
                            }
                            app.host.draw();
                        }
                    }
                    pump();
                },0);
            });
        }
    }
    private long cost(Picture p){return (long)p.width*p.height*4+(p.motion?9000000:0);}
    void animate(){
        if(ticking || app.closed)return;
        ticking=true;
        app.host.post(()->{ticking=false;if(!app.closed)app.host.draw();},65);
    }
    void clear(){generation++;cache.clear();waiting.clear();empty.clear();}
    void close(){clear();workers.shutdownNow();}
}
