package everywhere;

import java.nio.file.*;

public class AccessCheck {
    public static void main(String[] args)throws Exception{
        System.setProperty("java.net.useSystemProxies","true");
        Api api=new Api();
        GitHubAccess route=new GitHubAccess(Files.createTempDirectory(Paths.get("build"),"check-net").toFile());
        api.access=route;
        route.refresh();
        System.out.println("HTTPS tested "+route.candidates+" result "+route.latency+" "+route.status);
        String meta=api.request(Api.RAW+"LinkCutY/GitHubEverywhere/HEAD/README.md","text/plain",null,null,120000);
        if(meta.length()<400)throw new AssertionError("No GitHub data");
        System.out.println("PASS: repository data");
    }
}
