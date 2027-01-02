package everywhere;

import java.io.IOException;
import com.google.gson.*;

final class Review {
    static final String[] DIMENSIONS={"用途清晰度","上手便利度","文档完整度","更新活跃度"};
    static final String[] KEYS={"use","ease","docs"};
    final int[] points={-1,-1,-1,-1};
    final String[] reasons=new String[4];
    String risk,source;
    int total=-1;

    static String sentence(JsonObject response,String name)throws IOException{
        String value=Project.field(response,name).replaceAll("\\s+"," ");
        if(!Chinese.readable(value)||value.length()>120)throw new IOException("评价文字无效");
        return value;
    }
    static String checked(JsonObject result,boolean readme)throws IOException{
        return checked(result,readme,"");
    }
    static String checked(JsonObject result,boolean readme,String source)throws IOException{
        JsonObject clean=new JsonObject();
        if(!source.isEmpty())clean.addProperty("source",source);
        for(String key:KEYS){
            JsonObject part=result.getAsJsonObject(key);
            if(part==null || !part.has("score"))throw new IOException("缺少评价维度");
            JsonElement score=part.get("score");
            if(!score.isJsonNull() && (!score.isJsonPrimitive() || !score.getAsJsonPrimitive().isNumber()
                    || !score.getAsString().matches("10|[0-9]")))throw new IOException("分数超出范围");
            JsonObject item=new JsonObject();
            if(!readme && key.equals("docs")){
                item.add("score",JsonNull.INSTANCE);
                item.addProperty("reason","没有取得可用的 README 节选。");
            }else{
                item.add("score",score);
                item.addProperty("reason",sentence(part,"reason"));
            }
            clean.add(key,item);
        }
        clean.addProperty("risk",sentence(result,"risk"));
        return clean.toString();
    }
    static Review from(String data,Project project,long now){
        if(data==null || !data.startsWith("{"))return null;
        try{
            JsonObject report=JsonParser.parseString(data).getAsJsonObject();
            Review out=new Review();
            out.source=Project.field(report,"source");
            int count=0,sum=0;
            for(int i=0;i<KEYS.length;i++){
                JsonObject item=report.getAsJsonObject(KEYS[i]);
                out.reasons[i]=item.get("reason").getAsString();
                if(!item.get("score").isJsonNull()){
                    int value=item.get("score").getAsInt();
                    if(value<0||value>10)return null;
                    out.points[i]=value;sum+=value;count++;
                }
            }
            out.risk=report.get("risk").getAsString();
            long pushed=project.timestamp();
            if(pushed>0 && pushed<=now){
                long days=(now-pushed)/86_400_000L;
                out.points[3]=days<=7?10:days<=30?8:days<=90?6:days<=180?4:days<=365?2:1;
                out.reasons[3]="最近推送于 "+project.updated().substring(0,10)+"。";
            }else out.reasons[3]="缺少有效的推送时间。";
            // Never derive a total from recency alone. Unknown scores have no weight.
            if(count>=2){
                if(out.points[3]>=0){count++;sum+=out.points[3];}
                out.total=Math.round(10f*sum/count);
            }
            return out;
        }catch(RuntimeException malformed){return null;}
    }
}
