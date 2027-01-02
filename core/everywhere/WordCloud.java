package everywhere;

import java.util.*;

// Stable placement keeps words under the pointer during scrolling and redraws.
final class WordCloud {
    static final int[] NIGHT={0xffc0acff,0xff60ded8,0xff87b5ff,0xffc389ff,0xff88cbff,0xff74e4bd,0xffaaa6ff};
    static final int[] DAY={0xff5634be,0xff037b79,0xff3256b5,0xff8643b1,0xff206ea6,0xff097856,0xff5b5ab9};
    static int color(int rank,boolean dark){return (dark?NIGHT:DAY)[rank%DAY.length];}
    static final class Word {
        String slug,label;
        float x,y,w,h,font;
        int rank;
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
            word.rank=i;
            float frequency=entry.getValue()/(float)max;
            float importance=(float)Math.pow(frequency,.80)/(float)Math.pow(1+.24*i,.47);
            float cap=Math.min(width*.118f,width<490?41:54);
            word.font=11+(cap-11)*importance;
            String label=state.topic(word.slug);
            if(!used.add(label))label=word.slug;
            float limit=width*(i==0?.72f:i<6?.54f:.41f);
            word.font=Math.max(11,Math.min(word.font,word.font*limit/Math.max(1,ink.width(label,word.font,true))));
            word.label=ink.fit(label,limit,word.font,true);
            word.w=ink.width(word.label,word.font,true)+Math.max(11,word.font*.44f);
            word.h=word.font*1.22f+5;
            // Evaluate positions around the centre. Reserve more space for large labels.
            for(int step=0;step<1700;step++){
                double angle=step*2.399963+i*.78;
                double r=.0158*Math.sqrt(step);
                float cx=(float)(.5+r*Math.cos(angle)),cy=(float)(.5+r*Math.sin(angle));
                word.x=width*cx-word.w/2;word.y=height*cy-word.h/2;
                if(word.x<10 || word.y<10 || word.x+word.w>width-10 || word.y+word.h>height-10)continue;
                if(Math.pow(Math.abs(cx-.5)*2,2.7)+Math.pow(Math.abs(cy-.5)*2,2.7)>.95)continue;
                boolean overlap=false;
                for(Word placed:words)if(word.intersects(placed)){overlap=true;break;}
                if(!overlap){words.add(word);break;}
            }
            i++;
        }
    }
}
