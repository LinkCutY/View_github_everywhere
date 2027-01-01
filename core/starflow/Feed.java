package starflow;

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
        double weight = 1.0;
        if(query.isEmpty())for (Project p : s.history) {
            if(hidden.contains(key(p)))continue;
            learn(p, weight);
            weight *= 0.94;
            excluded.add(key(p));
        }
        if(query.isEmpty())for (Project p : s.saved){
            if(!hidden.contains(key(p)))learn(p,2.0);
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
        return overlap / Math.sqrt(1 + p.topics.size()) + 0.6*Math.log1p(weights.getOrDefault("@"+p.language,0.0))
                + Math.log1p(p.stars)*0.21 + 2.5/(1+days/90);
    }

    private int count(boolean match) {
        int n = 0;
        for (Project p : cursor.pool) if (p.matches(tags) == match) n++;
        return n;
    }

    private void fetch(String tag) throws IOException {
        int page = cursor.pages.getOrDefault(tag, 1);
        if (page == 0) return;
        Api.Page result = after==0 && query.isEmpty()?api.search(tag,page):api.repositories(tag,query,after,page);
        cursor.pages.put(tag, result.more ? page + 1 : 0);
        HashSet<String> used = new HashSet<>(excluded);
        for (Project p : cursor.pool) used.add(key(p));
        for (Project p : result.projects) if ((after==0 || p.timestamp()>after) && used.add(key(p))) cursor.pool.add(p);
    }

    private void fill() throws IOException {
        if (!tags.isEmpty()) {
            // Rotate queries, retaining surplus candidates between 20-card batches.
            int attempts = 0;
            boolean initial = cursor.pages.isEmpty();
            while (attempts < 3 && attempts < tags.size() + 1) {
                String tag = tags.get(cursor.nextTag % tags.size());
                if (count(true) >= 17 && !(initial && attempts < Math.min(2,tags.size()))
                        && (attempts > 0 || cursor.pages.containsKey(tag))) break;
                cursor.nextTag = (cursor.nextTag + 1) % tags.size();
                fetch(tag);
                attempts++;
            }
        } else if (cursor.pool.size() < SIZE && !weights.isEmpty()) {
            ArrayList<String> learned = new ArrayList<>();
            for (String t : weights.keySet()) if (t.matches("[a-z0-9][a-z0-9-]{0,49}")) learned.add(t);
            learned.sort((a,b) -> Double.compare(weights.get(b), weights.get(a)));
            if (!learned.isEmpty()) fetch(learned.get(cursor.nextTag++ % Math.min(4, learned.size())));
        }
        if(mode.kind==Browse.Kind.DAILY && cursor.pool.size()>=10)return;
        for (int i = 0; i < 3 && (count(false) < 3 || cursor.pool.size() < SIZE); i++) {
            if (cursor.pages.getOrDefault("", 1) == 0) break;
            fetch("");
        }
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
        cursor.pool.sort((a,b) -> Double.compare(rank.get(b), rank.get(a)));
        // Prefer a new author within each interest before repeating maintainers.
        Map<String,Integer> authors=new HashMap<>();
        Map<Project,Integer> repeat=new HashMap<>();
        for(Project p:cursor.pool){
            String owner=p.owner().toLowerCase(Locale.ROOT);
            int n=authors.getOrDefault(owner,0);
            repeat.put(p,n);authors.put(owner,n+1);
        }
        cursor.pool.sort(Comparator.comparingInt(repeat::get));
        ArrayDeque<Project> related = new ArrayDeque<>(), explore = new ArrayDeque<>();
        ArrayList<Queue<Project>> groups = new ArrayList<>();
        for (String tag : tags) groups.add(new ArrayDeque<>());
        for (Project p : cursor.pool) {
            int match = -1;
            for (int j = 0; j < tags.size(); j++) {
                if (p.matches(Collections.singleton(tags.get(j))) &&
                        (match == -1 || groups.get(j).size() < groups.get(match).size())) match = j;
            }
            if (match == -1) explore.add(p);
            else groups.get(match).add(p);
        }
        // Interleave interest groups so a very popular topic cannot crowd out the rest.
        if(!groups.isEmpty()){
            Collections.rotate(groups,-(cursor.firstGroup%groups.size()));
            cursor.firstGroup=(cursor.firstGroup+1)%groups.size();
        }
        while (related.size() < SIZE) {
            int n = related.size();
            for (Queue<Project> group : groups) if (!group.isEmpty()) related.add(group.remove());
            if (n == related.size()) break;
        }
        for (int i = 0; i < SIZE && (!related.isEmpty() || !explore.isEmpty()); i++) {
            boolean discovery = i == 4 || i == 11 || i == 17;
            Project choice = (discovery || related.isEmpty()) && !explore.isEmpty()
                    ? explore.removeFirst() : related.removeFirst();
            batch.add(choice);
        }
        cursor.pool.removeAll(batch);
        if (!tags.isEmpty() && countMatches(batch) < Math.min(17, batch.size()) && warning.isEmpty()) {
            warning = "匹配的项目较少，已补充其他开源项目";
        }
    }

    int countMatches(List<Project> list) {
        int n = 0;
        for (Project p : list) if (p.matches(tags)) n++;
        return n;
    }
}
