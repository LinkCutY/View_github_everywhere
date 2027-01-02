package everywhere;

import java.io.IOException;
import java.util.*;

final class Feed {
    static final int SIZE = 20;
    static final class Cursor {
        LinkedHashMap<String, Integer> pages = new LinkedHashMap<>();
        ArrayList<Project> pool = new ArrayList<>();
        int nextTag;
        int firstGroup;
        Cursor() {}
        Cursor(Cursor src) {
            pages.putAll(src.pages);
            pool.addAll(src.pool);
            nextTag = src.nextTag;
            firstGroup = src.firstGroup;
        }
    }

    final Cursor cursor;
    final List<String> tags;
    final Set<String> excluded;
    final Set<String> alreadyOffered=new HashSet<>();
    final long after;
    final String query;
    final Browse mode;
    final long now=System.currentTimeMillis();
    static String key(Project p){return p.name.toLowerCase(Locale.ROOT);}
    final Map<String, Double> weights = new HashMap<>();
    final Api api;
    final ArrayList<Project> batch = new ArrayList<>();
    String warning = "";
    final Random random=new Random();
    final Map<String,Integer> recent=new HashMap<>();
    int outside;
    private void record(Project p){
        for(String topic:p.topics)recent.put(topic,1+recent.getOrDefault(topic,0));
        recent.put("@"+p.owner(),1+recent.getOrDefault("@"+p.owner(),0));
    }

    // Work on a snapshot. A late response never consumes pages for a newer tag selection.
    Feed(Api api, State s, boolean restart) {
        this(api,s,restart,"");
    }
    Feed(Api api,State s,boolean restart,String query){
        this(api,s,restart,query.isEmpty()?Browse.home():Browse.search(query,s,null));
    }
    Feed(Api api,State s,boolean restart,Browse selection){
        this.mode=selection;
        this.api=api;this.query=selection.kind==Browse.Kind.DAILY?"":selection.title;this.after=s.after;
        this.cursor = restart ? new Cursor() : new Cursor(s.cursor);
        tags = new ArrayList<>(s.tags);
        if(mode.kind==Browse.Kind.DAILY){
            if(!tags.isEmpty())cursor.nextTag=(int)(java.time.LocalDate.now().toEpochDay()%tags.size());
            for(Project p:s.daily)alreadyOffered.add(key(p));
        }
        excluded = new HashSet<>();
        for(Project p:s.blocked)excluded.add(key(p));
        Set<String> hidden=new HashSet<>(excluded);
        if (!restart) for (Project p : s.feed) excluded.add(key(p));
        outside=tags.isEmpty()?SIZE:2+random.nextInt(6);
        if(mode.kind==Browse.Kind.HOME){
            if(cursor.pages.isEmpty() && !tags.isEmpty())cursor.nextTag=random.nextInt(tags.size());
            for(int i=Math.max(0,s.feed.size()-10);i<s.feed.size();i++)record(s.feed.get(i));
        }
        double weight = 1.0;
        if(query.isEmpty())for (Project p : s.history) {
            if(hidden.contains(key(p)))continue;
            learn(p, weight);
            weight *= 0.87;
            excluded.add(key(p));
        }
        if(query.isEmpty())for (Project p : s.saved){
            if(!hidden.contains(key(p)))learn(p,1.3);
            excluded.add(key(p));
        }
        cursor.pool.removeIf(p -> excluded.contains(key(p)) || (after>0 && p.timestamp()<=after));
    }

    void learn(Project p, double amount) {
        for (String t : p.topics) weights.put(t, weights.getOrDefault(t, 0.0) + amount);
        if (!p.language.isEmpty()) weights.put("@" + p.language, weights.getOrDefault("@" + p.language, 0.0) + amount);
    }

    double score(Project p) {
        double overlap = 0;
        for (String tag : p.topics) overlap += Math.log1p(weights.getOrDefault(tag,0.0));
        double days=p.timestamp()==0?9999:Math.max(0,(now-p.timestamp())/86400000.0);
        double affinity=overlap / Math.sqrt(1 + p.topics.size()) + 0.2*Math.log1p(weights.getOrDefault("@"+p.language,0.0));
        return 1.3*Math.tanh(affinity/2.4) + .28*Math.tanh(Math.log1p(p.stars)/5) + .9/(1+days/120);
    }

    private int count(boolean match) {
        int n=0;
        for(Project p:cursor.pool)if(p.matches(tags)==match)n++;
        return n;
    }

    private int low(){
        int n=0;
        for(Project p:cursor.pool)if(p.stars<100)n++;
        return n;
    }

    private void fetch(String tag,int band)throws IOException{
        String channel=tag+"|"+band;
        int page=cursor.pages.getOrDefault(channel,1);
        if(page<=0)return;
        Api.Page result=api.channel(tag,band,after,page);
        cursor.pages.put(channel,result.more?page+1:0);
        Set<String> used=new HashSet<>(excluded);
        for(Project p:cursor.pool)used.add(key(p));
        for(Project p:result.projects){
            if(p.owner().equalsIgnoreCase(p.title()) && p.stars<50)continue;
            if((after==0 || p.timestamp()>after) && used.add(key(p)))cursor.pool.add(p);
        }
    }

    private void fill()throws IOException{
        boolean daily=mode.kind==Browse.Kind.DAILY;
        int want=daily?10:SIZE-outside;
        boolean fresh=cursor.pages.isEmpty();

        // The topic, popularity range and page advance independently.
        if(!tags.isEmpty()){
            for(int i=0;i<3;i++){
                if(count(true)>=want && !(fresh && i<2) && !(i==0 && low()<4))break;
                int band=i==0 && low()<4?0:1+random.nextInt(3);
                if(i==1 && fresh)band=1+random.nextInt(2);
                String tag=tags.get(cursor.nextTag++%tags.size());
                if(cursor.pages.getOrDefault(tag+"|"+band,1)==0){
                    for(int k=0;k<4;k++)if(cursor.pages.getOrDefault(tag+"|"+k,1)>0){band=k;break;}
                }
                fetch(tag,band);
            }
        }else if(!weights.isEmpty() && cursor.pool.size()<10 && random.nextBoolean()){
            List<String> interests=new ArrayList<>();
            for(String t:weights.keySet())if(Topics.valid(t))interests.add(t);
            interests.sort((a,b)->Double.compare(weights.get(b),weights.get(a)));
            if(!interests.isEmpty())fetch(interests.get(random.nextInt(Math.min(8,interests.size()))),random.nextInt(3));
        }
        if(daily && cursor.pool.size()>=10)return;
        int start=low()<4?0:1+random.nextInt(3);
        for(int i=0;i<4;i++){
            boolean enough=cursor.pool.size()>=(daily?10:SIZE) && (tags.isEmpty() || count(false)>=outside);
            if(enough && !(tags.isEmpty() && (fresh && i<2 || i==0 && low()<4)))break;
            int band=(start+i)%4;
            fetch("",band);
        }

    }

    private void mix(Map<Project,Double> rank){
        int n=Math.min(SIZE,cursor.pool.size());
        int related=count(true), unrelated=cursor.pool.size()-related;
        int explore=Math.min(unrelated,Math.max(n-related,Math.round(n*outside/(float)SIZE)));
        int lowTarget=Math.min(low(),3+random.nextInt(5));
        for(Project p:cursor.pool)rank.put(p,rank.get(p)+random.nextDouble()*1.55);
        for(int left=n;left>0;left--){
            boolean off=random.nextInt(left)<explore;
            boolean preferSmall=random.nextInt(left)<lowTarget;
            double best=-Double.MAX_VALUE;
            Project choice=null;
            for(Project p:cursor.pool){
                if(p.matches(tags)==off)continue;
                double penalty=1.8*recent.getOrDefault("@"+p.owner(),0);
                double common=0;
                for(String t:p.topics){
                    int repeats=recent.getOrDefault(t,0);
                    common+=Math.min(4,repeats)*(tags.contains(t)?.45:1);
                }
                penalty+=.63*common/Math.sqrt(p.topics.size()+1);
                for(int j=Math.max(0,batch.size()-3);j<batch.size();j++){
                    Project previous=batch.get(j);
                    int shared=0;
                    for(String t:p.topics)if(previous.topics.contains(t))shared++;
                    double similarity=(double)shared/Math.max(1,Math.min(p.topics.size(),previous.topics.size()));
                    penalty+=(2.5*similarity+(previous.language.equals(p.language)?.38:0))/(batch.size()-j);
                }
                double value=rank.get(p)-penalty+((p.stars<100)==preferSmall?1.7:0);
                if(value>best){best=value;choice=p;}
            }
            if(choice==null)throw new IllegalStateException("missing candidate");
            if(off)explore--;
            if(choice.stars<100)lowTarget--;
            record(choice);
            batch.add(choice);cursor.pool.remove(choice);
        }
        if(cursor.pool.size()>180)cursor.pool.subList(0,cursor.pool.size()-180).clear();
    }

    void load() throws IOException {
        if(!query.isEmpty()){mode.collect(this);return;}
        try { fill(); }
        catch (IOException e) {
            if (cursor.pool.isEmpty()) throw e;
            warning = e instanceof Api.Problem ? e.getMessage() : "部分请求失败，先展示已获取的项目";
        }
        if (cursor.pool.isEmpty()) {
            if (!cursor.pages.containsValue(0) || cursor.pages.values().stream().anyMatch(n -> n > 0)) {
                warning = "这一批都看过了，请继续翻页";
                return;
            }
            warning = "已看完当前结果，试试更换兴趣标签";
            return;
        }
        final Map<Project, Double> rank = new HashMap<>();
        for (Project p : cursor.pool) rank.put(p, score(p));
        if(mode.kind==Browse.Kind.DAILY){
            // Keep yesterday's picks and the current feed as a last resort for tiny topics.
            Comparator<Project> order=Comparator.<Project>comparingInt(p->!tags.isEmpty() && !p.matches(tags)?1:0)
                .thenComparingInt(p->alreadyOffered.contains(key(p))?1:0)
                .thenComparing((a,b)->Double.compare(rank.get(b),rank.get(a)));
            cursor.pool.sort(order);
            batch.addAll(cursor.pool.subList(0,Math.min(10,cursor.pool.size())));
            cursor.pool.clear();
            if(batch.size()<10 && warning.isEmpty())warning="符合条件的项目较少，今天精选了 "+batch.size()+" 个";
            return;
        }
        mix(rank);
        if(batch.size()<SIZE && warning.isEmpty())warning="符合条件的项目较少，本次加载了 "+batch.size()+" 个";
    }

    int countMatches(List<Project> list) {
        int n = 0;
        for (Project p : list) if (p.matches(tags)) n++;
        return n;
    }
}
