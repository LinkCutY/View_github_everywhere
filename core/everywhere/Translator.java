package everywhere;

import ai.onnxruntime.*;
import com.google.gson.stream.JsonReader;
import java.io.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

// Local Marian EN -> simplified Chinese. Sessions and the token dictionary are shared
// across cards and accessed by a single background worker.
final class Translator implements AutoCloseable {
    static final String[] FILES = {"tokenizer.json","encoder_model_quantized.onnx","decoder_model_merged_quantized.onnx"};
    private static final int ZH = 5, EOS = 0, PAD = 65000;
    private final String[] pieces = new String[PAD+1];
    private final float[] scores = new float[PAD+1];
    private final Map<String,Integer> ids = new HashMap<>(90000);
    private int longest;
    private final OrtEnvironment env=OrtEnvironment.getEnvironment();
    private final OrtSession encoder,decoder;

    Translator(File directory) throws Exception {
        try(JsonReader reader=new JsonReader(new BufferedReader(new InputStreamReader(
                new FileInputStream(new File(directory,FILES[0])),StandardCharsets.UTF_8)))){
            reader.beginObject();
            while(reader.hasNext()){
                if(!reader.nextName().equals("model")){reader.skipValue();continue;}
                reader.beginObject();
                while(reader.hasNext()){
                    if(!reader.nextName().equals("vocab")){reader.skipValue();continue;}
                    reader.beginArray();
                    for(int i=0;i<pieces.length;i++){
                        reader.beginArray();
                        String piece=pieces[i]=reader.nextString();
                        scores[i]=(float)reader.nextDouble();
                        reader.endArray();
                        if(i>=2 && i<PAD && scores[i]>-90 && piece.charAt(0)<0x3000){
                            ids.put(piece,i);
                            longest=Math.max(longest,piece.length());
                        }
                    }
                    reader.endArray();
                }
                reader.endObject();
            }
            reader.endObject();
        }
        if(!">>cmn_Hans<<".equals(pieces[ZH]))throw new IOException("词表不匹配");
        try(OrtSession.SessionOptions opts=new OrtSession.SessionOptions()){
            opts.setIntraOpNumThreads(2);
            opts.setInterOpNumThreads(1);
            opts.setMemoryPatternOptimization(false);
            encoder=env.createSession(new File(directory,FILES[1]).getAbsolutePath(),opts);
            try {decoder=env.createSession(new File(directory,FILES[2]).getAbsolutePath(),opts);}
            catch(Exception e){encoder.close();throw e;}
        }
    }

    // Unigram SentencePiece: use the highest-scoring complete path for each word.
    private long[] encode(String raw){
        ArrayList<Integer> out=new ArrayList<>();
        out.add(ZH);
        String text=Normalizer.normalize(raw,Normalizer.Form.NFKC).trim();
        for(String part:text.split("\\s+")){
            String word="▁"+part;
            int n=word.length();
            float[] best=new float[n+1];
            Arrays.fill(best,Float.NEGATIVE_INFINITY);
            best[0]=0;
            int[] from=new int[n+1],tok=new int[n+1];
            for(int j=0;j<n;j++){
                if(best[j]==Float.NEGATIVE_INFINITY)continue;
                int after=j+Character.charCount(word.codePointAt(j));
                if(best[after]<best[j]-30){
                    best[after]=best[j]-30;
                    from[after]=j;tok[after]=1;
                }
                for(int k=after;k<=Math.min(n,j+longest);k++){
                    Integer id=ids.get(word.substring(j,k));
                    if(id!=null && best[k]<best[j]+scores[id]){
                        best[k]=best[j]+scores[id];from[k]=j;tok[k]=id;
                    }
                }
            }
            int start=out.size();
            for(int j=n;j>0;j=from[j])out.add(start,tok[j]);
            if(out.size()>=240)break;
        }
        long[] result=new long[Math.min(240,out.size())+1];
        for(int i=0;i<result.length-1;i++)result[i]=out.get(i);
        result[result.length-1]=EOS;
        return result;
    }

    String translate(String english) throws Exception {return translate(english,"");}
    String translate(String english,String title) throws Exception {
        String text=Chinese.clean(english).replaceAll("[\\p{So}\\uFE0F]+"," ").trim();
        if(text.isEmpty())return "";
        String name=title.replace('-',' ');
        Pattern brand=title.length()>=3 ? Pattern.compile("(?i)(?<![\\w.])(?:"+Pattern.quote(title)+"|"+Pattern.quote(name)+")(?!\\w)") : null;
        StringBuilder output=new StringBuilder();
        for(String sentence:text.split("(?<=[!?。！？])\\s*|(?<=\\.)\\s+(?=[A-Z])")){
            String part=sentence.trim();
            if(part.isEmpty())continue;
            if(Chinese.readable(part)){output.append(part);continue;}
            String local=Glossary.local(part);
            if(!local.isEmpty()){output.append(local.trim());continue;}
            if(!part.matches("(?s).*[a-zA-Z]{2}.*"))continue;
            String preserved="";
            if(brand!=null && !part.toUpperCase(Locale.ROOT).contains("XYZ")){
                Matcher occurrence=brand.matcher(part);
                if(occurrence.find()){
                    preserved=occurrence.group();
                    part=occurrence.replaceAll("XYZ");
                }
            }
            long[] tokens=encode(part);
            long[] mask=new long[tokens.length];Arrays.fill(mask,1L);
            try(OnnxTensor input=OnnxTensor.createTensor(env,new long[][]{tokens});
                OnnxTensor attention=OnnxTensor.createTensor(env,new long[][]{mask})){
                Map<String,OnnxTensor> args=new HashMap<>();
                args.put("input_ids",input);
                args.put("attention_mask",attention);
                try(OrtSession.Result encoded=encoder.run(args)){
                    String result=decode((OnnxTensor)encoded.get(0),attention,Math.min(tokens.length*3+12,200));
                    if(!preserved.isEmpty()){
                        String restored=result.replaceAll("(?i)X\\s*Y\\s*Z",Matcher.quoteReplacement(preserved));
                        if(!restored.contains(preserved))restored=preserved+" · "+restored;
                        result=restored;
                    }
                    result=result.replace('▁',' ').replaceAll(" +"," ").trim()
                            .replaceAll("(?<=[\\u3400-\\u9fff，。？！、])\\s+(?=[\\u3400-\\u9fff，。？！、])","")
                            .replaceAll("(?<=[\\u3400-\\u9fff]),\\s*","，").replaceAll("\\.$","。");
                    if(!result.isEmpty()){
                        output.append(result);
                        if(!"。！？!?".contains(result.substring(result.length()-1)))output.append("。");
                    }
                }
            }
        }
        return Glossary.improve(output.toString());
    }

    private String decode(OnnxTensor hidden,OnnxTensor mask,int limit)throws Exception{
        Map<String,OnnxTensor> input=new HashMap<>();
        input.put("encoder_hidden_states",hidden);
        input.put("encoder_attention_mask",mask);
        StringBuilder out=new StringBuilder();
        OrtSession.Result first=null,previous=null;
        try(OnnxTensor empty=OnnxTensor.createTensor(env,FloatBuffer.allocate(0),new long[]{1,8,0,64});
            OnnxTensor start=OnnxTensor.createTensor(env,new boolean[]{false});
            OnnxTensor cached=OnnxTensor.createTensor(env,new boolean[]{true})){
            int token=PAD;
            float[] logits=new float[PAD+1];
            int repeated=0;
            for(int step=0;step<limit;step++){
                if(Thread.currentThread().isInterrupted())throw new InterruptedException();
                input.put("use_cache_branch",step==0?start:cached);
                for(String name:decoder.getInputNames()){
                    if(!name.startsWith("past_key_values."))continue;
                    OrtSession.Result source=name.contains(".encoder.")?first:previous;
                    input.put(name,source==null?empty:(OnnxTensor)source.get("present."+name.substring(16)).get());
                }
                try(OnnxTensor last=OnnxTensor.createTensor(env,new long[][]{{token}})){
                    input.put("input_ids",last);
                    OrtSession.Result next=decoder.run(input);
                    if(previous!=null && previous!=first)previous.close();
                    if(step==0)first=next;
                    previous=next;
                    ((OnnxTensor)next.get(0)).getFloatBuffer().get(logits);
                }
                int best=EOS;
                for(int i=2;i<PAD;i++)if(logits[i]>logits[best])best=i;
                if(best==EOS)break;
                repeated=best==token?repeated+1:0;
                if(repeated>=3)break;
                out.append(pieces[best]);
                token=best;
            }
            return out.toString();
        }finally{
            if(previous!=null && previous!=first)previous.close();
            if(first!=null)first.close();
        }
    }

    public void close()throws OrtException{
        try{encoder.close();}finally{decoder.close();}
    }
}
