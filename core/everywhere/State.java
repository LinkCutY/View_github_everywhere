package everywhere;

import com.google.gson.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

final class State {
    static final Gson GSON = new Gson();
    ArrayList<String> tags = new ArrayList<>(Arrays.asList("python", "ai", "developer-tools"));
    ArrayList<Project> saved = new ArrayList<>(), history = new ArrayList<>(), feed = new ArrayList<>();
    ArrayList<Integer> batches = new ArrayList<>();
    LinkedHashMap<String,String> summaries = new LinkedHashMap<>();
    LinkedHashMap<String,String> translations = new LinkedHashMap<>();
    LinkedHashMap<String,String> guides = new LinkedHashMap<>();
    LinkedHashMap<String,String> translatedTags = new LinkedHashMap<>();
    Feed.Cursor cursor = new Feed.Cursor();
    int position;
    // Preserve the topmost card independently of the project being read.
    int firstCard=-1, cardOffset, sheet;
    String sealedKey = ""; // Imported from single-provider installations
    ArrayList<ModelProfile> models=new ArrayList<>();
    String defaultModel="";
    LinkedHashMap<String,String> summarySources=new LinkedHashMap<>();
    boolean prefetch = true;
    boolean previews = true;
    int theme;
    ArrayList<Project> daily=new ArrayList<>();
    String dailyKey="";
    long after;
    ArrayList<Project> blocked=new ArrayList<>();
    ArrayList<Project> dismissed=new ArrayList<>(),less=new ArrayList<>();
    LinkedHashSet<String> mutedOwners=new LinkedHashSet<>();
    LinkedHashMap<String,LinkedHashSet<String>> folders=new LinkedHashMap<>();
    LinkedHashMap<String,String> reviews=new LinkedHashMap<>();
    Options options=new Options();
    static final class Options {
        int personal=55, exploration=25, small=30, diversity=70, revisit=0;
        int font=1,density=1,picture=1,view;
        boolean evaluate;
        int textDelta(){return (font-1)*2;}
        Options copy(){
            Options o=new Options();
            o.personal=personal;o.exploration=exploration;o.small=small;o.diversity=diversity;o.revisit=revisit;
            o.view=view;o.font=font;o.density=density;o.picture=picture;o.evaluate=evaluate;return o;
        }
    }
    boolean hidden(Project p){return contains(blocked,p)||mutedOwners.contains(p.owner().toLowerCase(Locale.ROOT));}
    boolean rejected(Project p){return hidden(p)||contains(dismissed,p)||contains(less,p);}
    List<String> memberships(Project p){
        List<String> result=new ArrayList<>();
        for(Map.Entry<String,LinkedHashSet<String>> f:folders.entrySet())if(f.getValue().contains(Feed.key(p)))result.add(f.getKey());
        return result;
    }
    static boolean folderName(String s){
        return s!=null && !s.trim().isEmpty() && s.length()<=24 && !s.matches("(?s).*\\p{Cntrl}.*")
                && !"全部收藏".equals(s) && !"未分类".equals(s);
    }
    void assign(String folder,Project p){
        if(folderName(folder))folders.computeIfAbsent(folder,k->new LinkedHashSet<>()).add(Feed.key(p));
    }

    void copyStream(State source){
        feed=new ArrayList<>(source.feed);
        batches=new ArrayList<>(source.batches);
        cursor=new Feed.Cursor(source.cursor);
        firstCard=source.firstCard;
        position=source.position;
        cardOffset=source.cardOffset;sheet=source.sheet;
    }

    void resetStream(){
        feed.clear();batches.clear();cursor=new Feed.Cursor();
        firstCard=position=cardOffset=sheet=0;
    }

    void removeFromStream(Project p){
        cursor.pool.removeIf(q->q.name.equalsIgnoreCase(p.name));
        for(int i=feed.size()-1;i>=0;i--){
            if(!feed.get(i).name.equalsIgnoreCase(p.name))continue;
            int n=i;
            for(int j=0;j<batches.size();j++){
                int size=batches.get(j);
                if(n<size){
                    if(size==1)batches.remove(j);else batches.set(j,size-1);
                    break;
                }
                n-=size;
            }
            feed.remove(i);
            if(i<firstCard)firstCard--;
            else if(i==firstCard)cardOffset=0;
            if(i==position)sheet=0;
            if(i<position)position--;
        }
        firstCard=Math.max(0,Math.min(firstCard,feed.size()-1));
        position=Math.max(0,Math.min(position,feed.size()-1));
    }

    static State read(File dir) throws IOException {
        File file = new File(dir, "everywhere.json");
        if (!file.isFile()) return new State();
        try (Reader in = new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8)) {
            State s = GSON.fromJson(in, State.class);
            if (s == null || s.tags == null || s.saved == null || s.history == null || s.feed == null ||
                    s.cursor == null || s.summaries == null) throw new IOException("invalid state");
            if(s.options.view<0||s.options.view>2)s.options.view=0;
            s.position = Math.max(0, Math.min(s.feed.size()-1, s.position));
            s.summaries.values().removeIf(value -> !Chinese.readable(value));
            s.translations.values().removeIf(value -> !Chinese.readable(value));
            s.guides.values().removeIf(value -> !Chinese.readable(value));
            s.translatedTags.values().removeIf(value -> !Chinese.readable(value));
            if(s.models==null)s.models=new ArrayList<>();
            s.models.removeIf(m->m==null || m.id==null || m.kind==null || m.base==null || m.model==null || m.sealed==null);
            if(s.defaultModel==null)s.defaultModel="";
            if(s.summarySources==null)s.summarySources=new LinkedHashMap<>();
            if(s.sealedKey!=null && !s.sealedKey.isEmpty() && s.models.isEmpty()){
                ModelProfile old=new ModelProfile(ModelProfile.Kind.DEEPSEEK);
                old.sealed=s.sealedKey;
                s.models.add(old);
                s.defaultModel=old.id;
                s.sealedKey="";
            }
            s.summarySources.keySet().retainAll(s.summaries.keySet());
            return s;
        }
    }

    void write(File dir) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException();
        File temp = new File(dir, "everywhere.tmp");
        try (FileOutputStream out = new FileOutputStream(temp);
             Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
            GSON.toJson(this, writer);
            writer.flush();
            out.getFD().sync();
        }
        Files.move(temp.toPath(), new File(dir, "everywhere.json").toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    State snapshot() {
        State s = new State();
        s.tags = new ArrayList<>(tags);
        s.saved.addAll(saved);
        s.history.addAll(history);
        s.feed.addAll(feed);
        s.batches.addAll(batches);
        s.summaries.putAll(summaries);
        s.translations.putAll(translations);
        s.guides.putAll(guides);
        s.translatedTags.putAll(translatedTags);
        s.cursor = new Feed.Cursor(cursor);
        s.position = position;
        s.firstCard=firstCard;
        s.cardOffset=cardOffset;s.sheet=sheet;
        s.sealedKey = sealedKey;
        for(ModelProfile m:models)s.models.add(new ModelProfile(m));
        s.defaultModel=defaultModel;
        s.summarySources.putAll(summarySources);
        s.prefetch = prefetch;
        s.previews=previews;s.theme=theme;
        s.daily.addAll(daily);s.dailyKey=dailyKey;
        s.after=after;
        s.blocked.addAll(blocked);
        s.dismissed.addAll(dismissed);s.less.addAll(less);s.mutedOwners.addAll(mutedOwners);
        s.reviews.putAll(reviews);s.options=options.copy();
        for(Map.Entry<String,LinkedHashSet<String>> f:folders.entrySet())s.folders.put(f.getKey(),new LinkedHashSet<>(f.getValue()));
        return s;
    }

    String intro(Project p) {
        if(!p.explanation().isEmpty() && Guide.interactiveAssembly(p.description))
            return "在浏览器里输入源代码，查看编译器生成的汇编指令。";
        String text=translations.get(p.translationId());
        if(text!=null)return text;
        return Chinese.nativeIntro(p.description);
    }

    String guide(Project p) {
        if(!p.explanation().isEmpty())return p.explanation();
        return guides.getOrDefault(p.translationId(),"");
    }

    void saveGuide(Project p,String text) {
        if(!Chinese.readable(text))return;
        guides.put(p.translationId(),text);
        while(guides.size()>900)guides.remove(guides.keySet().iterator().next());
    }

    String summary(Project p) {
        String current=summaries.get(p.summaryId());
        return current==null?summaries.get(p.version()):current;
    }

    String topic(String slug) {
        return translatedTags.getOrDefault(slug, Chinese.topic(slug));
    }

    void saveTranslation(Project p,String text) {
        if(!Chinese.readable(text))return;
        translations.put(p.translationId(),text);
        if(translations.size()>1200)translations.remove(translations.keySet().iterator().next());
    }

    static boolean contains(List<Project> items, Project p) {
        for (Project e : items) if (e.name.equalsIgnoreCase(p.name)) return true;
        return false;
    }

    static void push(List<Project> items, Project p) {
        items.removeIf(item -> item.name.equalsIgnoreCase(p.name));
        items.add(0, p);
    }
}
