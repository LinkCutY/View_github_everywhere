package everywhere;

import java.util.*;

// A local ego graph. Rare shared topics are more informative than broad labels.
final class Connections {
    static final class Link {
        final Project to;
        final List<String> shared=new ArrayList<>();
        double strength;
        Link(Project to){this.to=to;}
    }
    final Project center;
    final List<Link> links=new ArrayList<>();
    Connections(State state,Project focus){
        center=focus;
        if(focus==null)return;
        Map<String,Integer> counts=Topics.counts(state.saved);
        List<String> own=state.memberships(focus);
        for(Project p:state.saved){
            if(p.name.equalsIgnoreCase(focus.name))continue;
            Link edge=new Link(p);
            for(String topic:focus.topics)if(p.topics.contains(topic)){
                edge.shared.add(state.topic(topic));
                edge.strength+=1+Math.log((state.saved.size()+1.0)/(counts.getOrDefault(topic,0)+1));
            }
            for(String folder:own)if(state.folders.get(folder).contains(Feed.key(p))){
                edge.strength+=1.3;edge.shared.add("收藏夹 · "+folder);
            }
            if(!focus.language.isEmpty() && focus.language.equalsIgnoreCase(p.language)){
                edge.strength+=.35;
                if(!edge.shared.contains(p.language))edge.shared.add("语言 · "+p.language);
            }
            if(edge.strength>0)links.add(edge);
        }
        links.sort((a,b)->Double.compare(b.strength,a.strength));
    }
}
