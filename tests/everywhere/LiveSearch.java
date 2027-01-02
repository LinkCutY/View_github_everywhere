package everywhere;

import java.util.*;

public class LiveSearch {
    public static void main(String[] args)throws Exception{
        System.setProperty("java.net.useSystemProxies","true");
        Api api=new Api();
        State state=new State();
        state.after=Updates.parse("2024-01-01T00:00:00Z");
        Set<String> seen=new HashSet<>();
        for(int i=0;i<2;i++){
            Feed search=new Feed(api,state,false,"python");
            search.load();
            System.out.println("Results "+search.batch.size()+" "+search.warning);
            if(search.batch.size()!=20)throw new AssertionError("search page");
            for(Project p:search.batch)if(!seen.add(p.name) || p.timestamp()<=state.after)throw new AssertionError("filter");
            state.cursor=search.cursor;
            state.feed.addAll(search.batch);
        }
        System.out.println("Unique and dated: "+seen.size());
        System.out.println("Topics: "+api.githubTopics("computer-vision"));
        List<Project> projects=api.repositoriesByName(Arrays.asList("compiler-explorer/compiler-explorer","fastapi/fastapi","foliojs/pdfkit"));
        if(projects.size()!=3)throw new AssertionError("bulk metadata");
        Project p=projects.get(0);
        System.out.println("Metadata: "+p.name+" "+p.updated()+" tags="+p.topics.size());
        Api.Page exact=api.repositories("",p.name,0,1);
        System.out.println("Exact match: "+exact.projects.size());
        if(exact.projects.size()!=1)throw new AssertionError("repo search");
    }
}
