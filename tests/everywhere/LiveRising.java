package everywhere;

import java.util.List;

public class LiveRising {
    public static void main(String[] args)throws Exception{
        System.setProperty("java.net.useSystemProxies","true");
        List<Rising.Entry> board=Rising.load(new Api(),7,0,System.currentTimeMillis());
        System.out.println("Candidates: "+board.size());
        double previous=Double.MAX_VALUE;
        for(Rising.Entry item:board){
            if(item.age<1||item.age>7||item.rate<=0||item.score>previous)throw new AssertionError("bad rate or date");
            previous=item.score;
        }
        if(board.isEmpty())throw new AssertionError("empty board");
        Rising.Entry best=board.get(0);
        System.out.println(best.project.name+" created "+best.project.created+" total "+best.project.stars+" per day "+best.rate);
    }
}
