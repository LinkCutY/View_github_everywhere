package starflow;

import java.util.*;

// Stable placement keeps words under the pointer during scrolling and redraws.
final class WordCloud {
    private static final int[] INK={0xff5b40d4,0xff177e86,0xff3871cd,0xffb35274,0xff8851b1,0xffba6027,0xff277366};
    static final class Word {
        String slug,label;
        float x,y,w,h,font;
        int color;
        boolean intersects(Word other){
            return x<other.x+other.w && x+w>other.x && y<other.y+other.h && y+h>other.y;
        }
    }
    final List<Word> words=new ArrayList<>();
    private final Map<String,Integer> counts;
    private final float width,height;
    private final int labels;
    boolean matches(Map<String,Integer> latest,float w,float h,State state){
        return width==w && height==h && counts.equals(latest) && labels==state.translatedTags.hashCode();
    }
    WordCloud(Ink ink,Map<String,Integer> sorted,float w,float h,State state){
        counts=sorted;width=w;height=h;labels=state.translatedTags.hashCode();
        if(counts.isEmpty())return;
        int max=Collections.max(counts.values()),i=0;
        Set<String> used=new HashSet<>();
        for(Map.Entry<String,Integer> entry:counts.entrySet()){
            if(i>=70)break;
            Word word=new Word();
            word.slug=entry.getKey();
            word.color=INK[i%INK.length];
            float weight=max==1?.28f:(float)(Math.log(entry.getValue())/Math.log(max));
            word.font=14+(width<500?22:32)*weight;
            String label=state.topic(word.slug);
            if(!used.add(label))label+=" · "+word.slug;
            word.label=ink.fit(label,width-42,word.font,true);
            word.w=ink.width(word.label,word.font,true)+13;
            word.h=word.font*1.33f+5;
            // Try a flattened spiral with a different starting angle for each tag.
            for(int step=0;step<980;step++){
                double angle=step*.36+i*2.4;
                double r=step*.00074;
                word.x=(float)((width-word.w)/2+r*width*Math.cos(angle));
                word.y=(float)((height-word.h)/2+r*height*Math.sin(angle));
                if(word.x<8 || word.y<9 || word.x+word.w>width-8 || word.y+word.h>height-9)continue;
                boolean overlap=false;
                for(Word placed:words)if(word.intersects(placed)){overlap=true;break;}
                if(!overlap){words.add(word);break;}
            }
            i++;
        }
    }
}
