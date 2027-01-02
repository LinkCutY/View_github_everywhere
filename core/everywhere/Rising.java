package everywhere;

import java.io.IOException;
import java.util.*;
import java.time.*;

final class Rising {
    static final long DAY=86_400_000L;
    static final class Entry {
        final Project project;
        final double rate,score;
        final int age;
        Entry(Project p,long now){
            project=p;
            long created=Updates.fromGitHub(p.created);
            double days=Math.max(1,(now-created)/(double)DAY);
            age=(int)Math.ceil(days);
            rate=p.stars/days;
            double idle=Math.max(0,(now-p.timestamp())/(double)DAY);
            // Reward recent pushes and forks without overwhelming observed adoption.
            score=rate*(.8+.2/(1+idle/7))*(1+Math.min(.15,(double)Math.max(0,p.forks)/Math.max(1,p.stars)));
        }
    }
    static List<Entry> load(Api api,int days,long after,long now)throws IOException{
        long since=now-days*DAY;
        Map<String,Entry> results=new LinkedHashMap<>();
        String from=Instant.ofEpochMilli(since).atZone(ZoneOffset.UTC).toLocalDate().toString();
        for(String range:new String[]{"stars:>=1","stars:1..99"}){
            Api.Page page;
            try{page=api.repositories("","created:>="+from+" "+range+" sort:stars",after,1);}
            catch(IOException ex){if(results.isEmpty())throw ex;break;}
            for(Project p:page.projects){
                long created=Updates.fromGitHub(p.created);
                if(created<since || created>now || created<=0 || p.stars<1 ||
                        after>0 && p.timestamp()<=after || p.owner().equalsIgnoreCase(p.title()))continue;
                results.put(Feed.key(p),new Entry(p,now));
            }
        }
        List<Entry> board=new ArrayList<>(results.values());
        board.sort((x,y)->Double.compare(y.score,x.score));
        return board;
    }
}
