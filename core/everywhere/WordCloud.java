package everywhere;

import java.util.*;

// Stable placement keeps words under the pointer during scrolling and redraws.
final class WordCloud {
    static int color(int rank,boolean dark){
        if(rank==0)return dark?0xffecac86:0xffa64824;
        if(rank<4)return dark?0xfff3f1eb:0xff20262a;
        if(rank<9)return dark?0xffc2ccc8:0xff465652;
        return dark?0xff9ea9b0:0xff68767e;
    }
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
        List<Word> pool=new ArrayList<>();
        float available=w-30;
        for(Map.Entry<String,Integer> entry:counts.entrySet()){
            if(i>=52)break;
            Word word=new Word();
            word.slug=entry.getKey();word.rank=i++;
            String label=state.topic(word.slug);
            if(!used.add(label))label=word.slug;
            double ratio=Math.pow(entry.getValue()/(float)max,.84);
            float cap=Math.min(w*.114f,w<490?40:52);
            word.font=(float)(13+(cap-13)*ratio);
            float maxWidth=available*(word.rank<3?.77f:.54f)-22;
            word.font=Math.max(13,Math.min(word.font,word.font*maxWidth/Math.max(1,ink.width(label,word.font,word.rank<4))));
            word.label=ink.fit(label,maxWidth,word.font,word.rank<4);
            float tw=ink.width(word.label,word.font,word.rank<4);
            word.w=tw+5+ink.width(""+entry.getValue(),11,false);
            word.h=Math.max(27,word.font*1.18f+2);
            pool.add(word);
        }
        // Pack a few balanced lines around the most common topics. All words
        // keep a horizontal baseline and a little breathing room for tapping.
        List<List<Word>> lines=new ArrayList<>();
        float usedHeight=0,space=w<480?15:23;
        while(!pool.isEmpty()){
            List<Word> row=new ArrayList<>();
            float taken=0,high=0;
            for(Iterator<Word> it=pool.iterator();it.hasNext();){
                Word word=it.next();
                if(taken+word.w>available || usedHeight+word.h>h-20)continue;
                taken+=word.w+space;
                high=Math.max(high,word.h);
                row.add(word);it.remove();
                if(taken>available*.90f)break;
            }
            if(row.isEmpty())break;
            usedHeight+=high+7;
            if(lines.size()%2==0)lines.add(row);else lines.add(0,row);
        }
        float y=(h-usedHeight+7)/2;
        for(List<Word> row:lines){
            float high=0,span=-space;
            for(Word word:row){high=Math.max(high,word.h);span+=word.w+space;}
            if(row.size()>=3)Collections.swap(row,0,row.size()/2);
            float left=(w-span)/2;
            for(Word word:row){
                word.x=left;word.y=y+(high-word.h)/2;
                words.add(word);left+=word.w+space;
            }
            y+=high+7;
        }
    }
}
