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
    int outside,smallTarget;
    final State.Options options;
    final Set<String> mutedOwners=new HashSet<>();
    final Map<String,Double> downrank=new HashMap<>();
    final List<Project> revisit=new ArrayList<>();
    boolean muted(Project p){return mutedOwners.contains(p.owner().toLowerCase(Locale.ROOT));}
    int sample(int percent){
        if(percent<=0 || percent>=100)return percent<=0?0:SIZE;
        double exact=percent*SIZE/100.0;
        int amplitude=Math.min(3,(int)Math.min(exact,SIZE-exact));
        return Math.max(0,Math.min(SIZE,(int)(exact+random.nextDouble())+random.nextInt(2*amplitude+1)-amplitude));
    }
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
        options=s.options.copy();
        mutedOwners.addAll(s.mutedOwners);
        this.api=api;this.query=selection.kind==Browse.Kind.DAILY?"":selection.title;this.after=s.after;
        this.cursor = restart ? new Cursor() : new Cursor(s.cursor);
        tags = new ArrayList<>(s.tags);
        if(mode.kind==Browse.Kind.DAILY){
            if(!tags.isEmpty())cursor.nextTag=(int)(java.time.LocalDate.now().toEpochDay()%tags.size());
            for(Project p:s.daily)alreadyOffered.add(key(p));
        }
        excluded = new HashSet<>();
        for(Project p:s.blocked)excluded.add(key(p));
        if(query.isEmpty()){
            for(Project p:s.dismissed)excluded.add(key(p));
            for(Project p:s.less){
                excluded.add(key(p));
                for(String tag:p.topics)downrank.merge(tag,1.0,Double::sum);
                if(!p.language.isEmpty())downrank.merge("@"+p.language,.4,Double::sum);
            }
        }
        Set<String> hidden=new HashSet<>(excluded);
        if (!restart) for (Project p : s.feed) excluded.add(key(p));
        outside=tags.isEmpty()?SIZE:sample(options.exploration);
        smallTarget=sample(options.small);
        if(mode.kind==Browse.Kind.HOME){
            if(cursor.pages.isEmpty() && !tags.isEmpty())cursor.nextTag=random.nextInt(tags.size());
            for(int i=Math.max(0,s.feed.size()-10);i<s.feed.size();i++)record(s.feed.get(i));
        }
        double weight = 1.0;
        if(query.isEmpty())for (Project p : s.history) {
            if(hidden.contains(key(p))||muted(p))continue;
            learn(p, weight);
            weight *= 0.87;
            excluded.add(key(p));
        }
        if(query.isEmpty())for (Project p : s.saved){
            if(!hidden.contains(key(p))&&!muted(p))learn(p,1.3);
            excluded.add(key(p));
        }
        if(mode.kind==Browse.Kind.HOME && options.revisit>0){
            int target=sample(options.revisit);
            Set<String> skip=new HashSet<>(hidden);
            for(Project p:s.saved)skip.add(key(p));
            for(Project p:s.feed)skip.add(key(p));
            List<Project> older=new ArrayList<>();
            for(int i=5;i<s.history.size();i++){
                Project p=s.history.get(i);
                if(p.stars>=0 && !muted(p) && skip.add(key(p)) && (after==0||p.timestamp()>after))older.add(p);
            }
            Collections.shuffle(older,random);
            revisit.addAll(older.subList(0,Math.min(target,older.size())));
        }
        cursor.pool.removeIf(p -> muted(p) || excluded.contains(key(p)) || (after>0 && p.timestamp()<=after));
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
        double dislike=downrank.getOrDefault("@"+p.language,0.0);
        for(String t:p.topics)dislike+=Math.min(3,downrank.getOrDefault(t,0.0));
        return -2.8*Math.log1p(dislike)+options.personal/42.0*Math.tanh(affinity/2.4) + .28*Math.tanh(Math.log1p(p.stars)/5) + .9/(1+days/120);
    }

    private int count(boolean match) {
        int n=0;
        for(Project p:cursor.pool)if(p.matches(tags)==match)n++;
        return n;
    }

    private int low(boolean related){
        int n=0;
        for(Project p:cursor.pool)if(p.stars<100 && p.matches(tags)==related)n++;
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
            if(muted(p) || p.owner().equalsIgnoreCase(p.title()) && p.stars<50)continue;
            if((after==0 || p.timestamp()>after) && used.add(key(p)))cursor.pool.add(p);
        }
    }

    private void fill()throws IOException{
        boolean daily=mode.kind==Browse.Kind.DAILY;
        int total=daily?10:SIZE;
        int want=tags.isEmpty()?0:daily?total:SIZE-outside;
        if(tags.isEmpty() && options.personal>0 && !weights.isEmpty() && cursor.pool.size()<10 && random.nextBoolean()){
            List<String> interests=new ArrayList<>();
            for(String t:weights.keySet())if(Topics.valid(t))interests.add(t);
            interests.sort((a,b)->Double.compare(weights.get(b),weights.get(a)));
            if(!interests.isEmpty())fetch(interests.get(random.nextInt(Math.min(8,interests.size()))),random.nextInt(3));
        }
        // Refill both sides independently. A large pool of low-star topic matches
        // should not prevent fetching larger projects, or vice versa.
        int smallRelated=Math.round(want*smallTarget/(float)SIZE);
        for(boolean related:new boolean[]{true,false}){
            int needed=related?want:Math.max(total-want,total-count(true));
            if(needed<=0)continue;
            int smallNeeded=related?smallRelated:Math.min(needed,smallTarget-smallRelated);
            boolean triedLow=false,triedHigh=false;
            for(int i=0;i<(related?3:4);i++){
                int available=count(related),small=low(related);
                boolean needLow=small<smallNeeded;
                boolean needHigh=available-small<needed-smallNeeded;
                if(available>=needed && (!needLow||triedLow) && (!needHigh||triedHigh))break;
                boolean seekLow=needLow && (!triedLow || !needHigh || triedHigh && i%2==0);
                int band=seekLow?0:1+random.nextInt(needHigh?2:3);
                String tag=related?tags.get(cursor.nextTag++%tags.size()):"";
                if(cursor.pages.getOrDefault(tag+"|"+band,1)==0){
                    for(int k=0;k<4;k++)if(cursor.pages.getOrDefault(tag+"|"+k,1)>0){band=k;break;}
                }
                if(seekLow)triedLow=true;else triedHigh=true;
                fetch(tag,band);
            }
            if(daily && cursor.pool.size()>=total)return;
        }
    }

    private void mix(Map<Project,Double> rank){
        int n=Math.min(SIZE-revisit.size(),cursor.pool.size());
        int related=count(true), unrelated=cursor.pool.size()-related;
        int explore=Math.min(unrelated,Math.max(n-related,Math.round(n*outside/(float)SIZE)));
        int lowOn=low(true),lowOff=low(false);
        int smallAim=Math.round(n*smallTarget/(float)SIZE);
        int lowTarget=Math.min(lowOn+lowOff,smallAim);
        int minOff=Math.max(0,explore-(unrelated-lowOff));
        int maxOff=Math.min(explore,lowOff);
        int minOn=Math.max(0,n-explore-(related-lowOn));
        int maxOn=Math.min(n-explore,lowOn);
        lowTarget=Math.max(minOn+minOff,Math.min(maxOn+maxOff,lowTarget));
        int offTarget=Math.max(minOff,Math.min(maxOff,Math.round(explore*smallTarget/(float)SIZE)));
        offTarget=Math.max(lowTarget-maxOn,Math.min(lowTarget-minOn,offTarget));
        int onTarget=lowTarget-offTarget;
        for(Project p:cursor.pool)rank.put(p,rank.get(p)+random.nextDouble()*1.55);
        for(int left=n;left>0;left--){
            boolean off=random.nextInt(left)<explore;
            boolean preferSmall=off?random.nextInt(explore)<offTarget:random.nextInt(left-explore)<onTarget;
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
                double value=rank.get(p)-penalty*options.diversity/70.0+
                        ((p.stars<100)==preferSmall?(options.small==0||options.small==100?1000:4.2):0);
                if(value>best){best=value;choice=p;}
            }
            if(choice==null)throw new IllegalStateException("missing candidate");
            if(off)explore--;
            if(choice.stars<100){if(off)offTarget--;else onTarget--;}
            record(choice);
            batch.add(choice);cursor.pool.remove(choice);
        }
        for(Project p:revisit)batch.add(random.nextInt(batch.size()+1),p);
        if(cursor.pool.size()>180)cursor.pool.subList(0,cursor.pool.size()-180).clear();
    }

    void load() throws IOException {
        if(!query.isEmpty()){mode.collect(this);return;}
        try { fill(); }
        catch (IOException e) {
            if (cursor.pool.isEmpty() && revisit.isEmpty()) throw e;
            warning = e instanceof Api.Problem ? e.getMessage() : "部分请求失败，先展示已获取的项目";
        }
        if (cursor.pool.isEmpty() && revisit.isEmpty()) {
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
