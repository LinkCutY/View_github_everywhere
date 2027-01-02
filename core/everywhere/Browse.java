package everywhere;

import java.io.*;
import java.util.*;

// Describes a temporary stream. Only public lookup terms are sent to GitHub.
final class Browse {
    enum Kind { HOME, DAILY, RANDOM, SIMILAR, SMART, SEARCH }
    final Kind kind;
    final String title;
    final Project source;
    final List<String> terms=new ArrayList<>(), signals=new ArrayList<>();
    final List<Project> local=new ArrayList<>();
    String correction="",hint="";
    static final Set<String> GENERAL=new HashSet<>(Arrays.asList(("app web tool tools awesome library framework github code software open-source " +
            "python javascript typescript java kotlin rust c cpp c-plus-plus c-sharp go golang css html android ios linux swift php ruby windows macos " +
            "haskell hacktoberfest dlang programming-language programming-languages rust-lang haskell-language csharp scala lua dart elixir zig " +
            "application api project nodejs vue react cli ai the and for with from that your this using into based free simple fast source open").split(" ")));

    Browse(Kind kind,String title,Project source){this.kind=kind;this.title=title;this.source=source;}
    static Browse home(){return new Browse(Kind.HOME,"",null);}
    static String norm(String text){return text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u3400-\\u9fff+#]","");}
    static int distance(String a,String b){
        int n=a.length(),m=b.length();
        if(Math.abs(n-m)>2 || n>64 || m>64)return 99;
        int[][] grid=new int[n+1][m+1];
        for(int i=0;i<=n;i++)grid[i][0]=i;
        for(int j=0;j<=m;j++)grid[0][j]=j;
        for(int i=1;i<=n;i++)for(int j=1;j<=m;j++){
            int delta=a.charAt(i-1)==b.charAt(j-1)?0:1;
            int best=Math.min(grid[i-1][j]+1,Math.min(grid[i][j-1]+1,grid[i-1][j-1]+delta));
            if(i>1 && j>1 && a.charAt(i-1)==b.charAt(j-2) && a.charAt(i-2)==b.charAt(j-1))
                best=Math.min(best,grid[i-2][j-2]+1);
            grid[i][j]=best;
        }
        return grid[n][m];
    }
    static Browse search(String input,State s,State discovery){
        Browse b=new Browse(Kind.SEARCH,input,null);
        b.terms.add(input);
        if(input.startsWith("#") || Project.valid(input))return b;
        String key=norm(input);
        if(key.length()<2 || key.length()>60)return b;
        Map<String,String> dictionary=new LinkedHashMap<>();
        for(String tag:Topics.ALL){
            dictionary.put(norm(tag),tag);
            dictionary.put(norm(Chinese.topic(tag)),tag);
        }
        Map<String,Project> recent=new LinkedHashMap<>();
        for(List<Project> list:Arrays.asList(s.feed,s.saved,s.history,s.cursor.pool,discovery==null?Collections.<Project>emptyList():discovery.feed))
            for(Project p:list)if(p.stars>=0)recent.putIfAbsent(p.name.toLowerCase(Locale.ROOT),p);
        int tolerance=key.length()>=8?2:key.length()>=4 || Chinese.hasHan(key) && key.length()>=3?1:0;
        for(Project p:recent.values()){
            String name=norm(p.title());
            dictionary.putIfAbsent(name,p.title());
            boolean hit=name.contains(key) || distance(name,key)<=tolerance;
            if(!hit && key.length()>=3){
                for(String tag:p.topics)if(norm(tag).contains(key) || norm(s.topic(tag)).contains(key)){hit=true;break;}
            }
            if(hit && !"未注明".equals(p.license))b.local.add(p);
        }
        if(!dictionary.containsKey(key)){
            int best=tolerance+1;
            for(Map.Entry<String,String> option:dictionary.entrySet()){
                int d=distance(key,option.getKey());
                if(d<best){b.correction=option.getValue();best=d;}
            }
        }else if(!Chinese.hasHan(key) && !input.equalsIgnoreCase(dictionary.get(key)) && !input.contains(" ")){
            b.correction=dictionary.get(key);
        }
        if(!b.correction.isEmpty()){
            b.terms.add(0,b.correction);
            b.hint="同时匹配 "+b.correction;
        }
        return b;
    }
    private static int specificity(Project p,String topic){
        String term=topic.replace('-',' ');
        String title=" "+p.title().toLowerCase(Locale.ROOT).replaceAll("[._-]"," ")+" ";
        return (title.contains(" "+term+" ")?6:0)
                +(p.description.toLowerCase(Locale.ROOT).replace('-',' ').contains(term)?3:0)
                +(topic.contains("-")?1:0);
    }
    static Browse similar(Project p){
        Browse b=new Browse(Kind.SIMILAR,p.title(),p);
        for(String tag:p.topics)if(!GENERAL.contains(tag) && Topics.valid(tag))b.signals.add(tag);
        b.signals.sort((x,y)->Integer.compare(specificity(p,y),specificity(p,x)));
        for(String tag:b.signals)if(b.terms.size()<3)b.terms.add("#"+tag);
        for(String word:p.description.toLowerCase(Locale.ROOT).split("[^a-z0-9\\u3400-\\u9fff-]+")){
            if(word.length()<4 || word.length()>32 || GENERAL.contains(word) || word.equalsIgnoreCase(p.title()))continue;
            if(!b.signals.contains(word))b.signals.add(word);
            if(b.signals.size()>=18)break;
        }
        if(b.terms.isEmpty() && !b.signals.isEmpty())b.terms.add(String.join(" ",b.signals.subList(0,Math.min(2,b.signals.size()))));
        if(b.terms.isEmpty())b.terms.add(p.title());
        if(b.terms.size()<2 && !b.signals.isEmpty() && !b.terms.contains(b.signals.get(0)))b.terms.add(b.signals.get(0));
        return b;
    }
    static Browse fallback(String input){
        Browse b=new Browse(Kind.SMART,input,null);
        b.hint="未使用 AI，已按本地关键词匹配";
        for(String tag:Topics.local(input)){
            if(b.terms.size()<2)b.terms.add("#"+tag);
            b.signals.add(tag);
        }
        if(b.terms.isEmpty())b.terms.add(input);
        return b;
    }
    static String text(Project p){
        return (p.name+" "+p.description+" "+String.join(" ",p.topics)).toLowerCase(Locale.ROOT).replace('-',' ');
    }
    double score(Project p){
        String titleKey=norm(p.title());
        String description=text(p);
        double score=0;
        if(kind==Kind.SEARCH){
            String key=norm(title);
            if(titleKey.equals(key))score+=100;
            else if(titleKey.startsWith(key))score+=50;
            else if(titleKey.contains(key))score+=35;
            else if(!correction.isEmpty() && titleKey.equals(norm(correction)))score+=60;
            else if(distance(key,titleKey)<=2)score+=20;
            if(description.contains(title.toLowerCase(Locale.ROOT)))score+=6;
        }
        for(String token:signals){
            double relevance=source!=null && source.topics.contains(token)?1+specificity(source,token)*.28:1;
            if(p.topics.contains(token))score+=5*relevance;
            else if(description.contains(token.replace('-',' ')))score+=2*relevance;
            if(source!=null && titleKey.contains(norm(token)))score+=1.5*relevance;
        }
        if(source!=null && !source.language.isEmpty() && source.language.equals(p.language))score+=.3;
        return score;
    }

    void collect(Feed f)throws IOException{
        Feed.Cursor cursor=f.cursor;
        boolean random=kind==Kind.RANDOM;
        Set<String> used=new HashSet<>(f.excluded);
        for(Project p:cursor.pool)used.add(Feed.key(p));
        if(source!=null)used.add(Feed.key(source));
        if(cursor.pages.isEmpty())for(Project p:local)add(f,p,used);
        int requested=0;
        boolean original=kind==Kind.SEARCH;
        for(int i=0;i<4;i++){
            if(cursor.pool.size()>=Feed.SIZE && requested>=(random?1:Math.min(2,terms.size())))break;
            String term;
            int page;
            if(random){
                int low=1+new Random().nextInt(60);
                term="stars:"+low+".."+(low+24)+" sort:updated";
                page=i>=2?1:1+new Random().nextInt(8);
            }else{
                term=null;
                for(int j=0;j<terms.size();j++){
                    String option=terms.get(cursor.nextTag++%terms.size());
                    if(cursor.pages.getOrDefault(option,1)>0){term=option;break;}
                }
                if(term==null)break;
                page=cursor.pages.getOrDefault(term,1);
            }
            if(cursor.pool.size()>=Feed.SIZE && page>1 && original)break;
            Api.Page fetched;
            try{fetched=f.api.repositories("",term,f.after,page);}
            catch(IOException ex){
                if(cursor.pool.isEmpty())throw ex;
                f.warning="联网查询受限，先显示已有匹配项";break;
            }
            requested++;
            if(!random)cursor.pages.put(term,fetched.more?page+1:0);
            for(Project p:fetched.projects)if(!random || (p.stars>0 && p.stars<=84))add(f,p,used);
            if(original && cursor.pool.isEmpty() && terms.size()==1 && !fetched.more && title.matches("[a-zA-Z0-9-]{5,40}")){
                String prefix=title.substring(0,Math.max(3,title.length()*2/3));
                terms.add(prefix+" in:name");
            }
        }
        if(random)Collections.shuffle(cursor.pool);
        else{
            Map<Project,Double> scores=new HashMap<>();
            for(Project p:cursor.pool)scores.put(p,score(p));
            cursor.pool.sort((a,b)->Double.compare(scores.get(b),scores.get(a)));
        }
        int n=Math.min(Feed.SIZE,cursor.pool.size());
        f.batch.addAll(cursor.pool.subList(0,n));
        cursor.pool.subList(0,n).clear();
        if(n==0)f.warning=random?"这次没有找到冷门项目，请再试一次":"没有更多匹配的开源项目";
    }

    private void add(Feed f,Project p,Set<String> used){
        if(!f.muted(p) && (f.after==0 || p.timestamp()>f.after) && used.add(Feed.key(p)))f.cursor.pool.add(p);
    }

    String reason(Project p,State s){
        if(kind==Kind.RANDOM)return "随机漫游 · 冷门项目";
        if(kind==Kind.SIMILAR)return "类似 "+source.title();
        if(kind==Kind.SEARCH)return correction.isEmpty()?"搜索结果":"近似匹配 · "+correction;
        if(kind==Kind.SMART){
            String content=text(p);
            for(String signal:signals)if((Chinese.known(signal)||s.translatedTags.containsKey(signal)) && content.contains(signal.replace('-',' ')))
                return "匹配 · "+s.topic(signal);
            return "需求匹配";
        }
        String why=s.options.personal==0?"":shared(p,s.saved,s,"因为你收藏了 ");
        if(why.isEmpty() && s.options.personal>0)why=shared(p,s.history,s,"因为你看过 ");
        if(!why.isEmpty())return why;
        for(String tag:s.tags)if(p.matches(Collections.singleton(tag)))return "兴趣推荐 · "+s.topic(tag);
        return kind==Kind.DAILY?"今日精选":s.tags.isEmpty()?"发现新项目":"探索新领域";
    }

    private static String shared(Project p,List<Project> list,State s,String prefix){
        int best=0;
        String reason="";
        for(int i=0;i<Math.min(60,list.size());i++){
            Project seen=list.get(i);
            if(seen.name.equalsIgnoreCase(p.name) || s.rejected(seen))continue;
            for(String tag:p.topics){
                if(!seen.topics.contains(tag))continue;
                int points=GENERAL.contains(tag)?1:3;
                if(points<=best)continue;
                best=points;
                reason=prefix+seen.title()+(Chinese.known(tag)||s.translatedTags.containsKey(tag)?" · "+s.topic(tag):"");
                if(best==3)return reason;
            }
        }
        return reason;
    }
}
