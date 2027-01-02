package everywhere;

import java.io.*;
import java.util.*;

public class Live {
    public static void main(String[] args) throws Exception {
        System.setProperty("java.net.useSystemProxies","true");
        State s=new State();
        Set<String> unique=new HashSet<>();
        Api api=new Api();
        for(int i=0;i<2;i++){
            Feed f=new Feed(api,s,false);
            f.load();
            System.out.println("Projects="+f.batch.size()+" matches="+f.countMatches(f.batch)+" "+f.warning);
            for(Project p:f.batch){
                if(!unique.add(p.name))throw new AssertionError("duplicate");
                System.out.println(p.name+" "+p.stars+" "+p.license);
            }
            s.feed.addAll(f.batch);
            s.cursor=f.cursor;
            s.write(new File("build/live"));
            if(f.batch.size()!=20 || f.countMatches(f.batch)==20)throw new AssertionError("mix");
            State.push(s.history,f.batch.get(2));
        }
        Project p=s.feed.get(0);
        String readme=api.readme(p);
        System.out.println("README length="+readme.length());
        if(readme.length()<10)throw new AssertionError("README");
    }
}
