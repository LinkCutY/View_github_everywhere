package everywhere;

import java.nio.file.*;
import java.util.*;
import java.awt.image.BufferedImage;

public class LiveModes {
    public static void main(String[] args)throws Exception{
        System.setProperty("java.net.useSystemProxies","true");
        Api api=new Api();
        State state=new State();
        if(args.length==0){
            Feed random=new Feed(api,state,true,new Browse(Browse.Kind.RANDOM,"随机漫游",null));
            random.load();
            for(Project p:random.batch)if(p.stars>84 || p.stars<1)throw new AssertionError("range");
            System.out.println("Random "+random.batch.size()+" "+random.warning);
            if(random.batch.isEmpty())throw new AssertionError("empty");
            Feed fuzzy=new Feed(api,state,true,Browse.search("pythno",state,null));
            fuzzy.load();
            System.out.println("Fuzzy "+fuzzy.batch.size()+" "+fuzzy.mode.correction);
            Project seed=Checks.explorer();
            seed.topics.add("compiler");
            Feed similar=new Feed(api,state,true,Browse.similar(seed));
            similar.load();
            if(similar.batch.isEmpty() || State.contains(similar.batch,seed))throw new AssertionError("similar");
            System.out.println("Similar "+similar.batch.size()+" "+similar.batch.get(0).name);
        }
        List<String> names=Arrays.asList("jesseduffield/lazydocker","nvbn/thefuck","junegunn/fzf","jesseduffield/lazygit");
        List<Project> items=api.repositoriesByName(names);
        boolean gif=false,still=false;
        Checks.Context host=new Checks.Context(){
            @Override public PreviewCache.Decoder decoder(){return AwtInk::decode;}
        };
        for(Project p:items){
            if(gif && still)break;
            List<java.net.URI> options=PreviewCache.candidates(p,api.readme(p));
            System.out.println(p.name+" images="+options.size());
            if(options.isEmpty())continue;
            App a=new App(host,Files.createTempDirectory(Paths.get("build"),"media").toFile(),api);
            a.state.feed.add(p);a.updateBounds();
            a.previews.focus(p);
            for(int i=0;i<240 && a.previews.get(p)==null;i++){Thread.sleep(60);host.process();}
            PreviewCache.Picture pic=a.previews.get(p);
            if(pic!=null){
                System.out.println("Decoded: "+pic.width+"x"+pic.height+" gif="+pic.motion);
                if(pic.motion){
                    int[] first=null;boolean animated=false;
                    for(int i=0;i<32;i++){
                        BufferedImage frame=new BufferedImage(180,120,BufferedImage.TYPE_INT_RGB);
                        java.awt.Graphics2D g=frame.createGraphics();
                        new AwtInk(g).picture(pic,0,0,180,120);
                        g.dispose();
                        int[] pixels=frame.getRGB(0,0,180,120,null,0,180);
                        if(first==null)first=pixels;
                        else if(!Arrays.equals(first,pixels)){animated=true;break;}
                        Thread.sleep(100);
                    }
                    if(!animated)throw new AssertionError("GIF did not advance");
                    gif=true;
                }else still=true;
                try(Translator tr=new Translator(new java.io.File("lib/translation"))){
                    a.state.saveTranslation(p,tr.translate(p.description,p.title()));
                }
                Screen screen=new Screen(a);
                String base=pic.motion?"gif":"screenshot";
                Checks.render(screen,base+"-light",1120,910);
                a.setTheme(2);
                Checks.render(screen,base+"-dark",1120,910);
                Checks.render(screen,base+"-phone",390,925);
            }
            a.close();
        }
        if(!gif || !still)throw new AssertionError("media coverage: "+gif+" "+still);
    }
}
