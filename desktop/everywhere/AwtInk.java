package everywhere;

import java.awt.*;
import java.awt.geom.*;
import java.util.*;

final class AwtInk extends Ink {
    Graphics2D g;
    private final Deque<Graphics2D> stack=new ArrayDeque<>();
    static final Map<String, Font> fonts=new HashMap<>();
    AwtInk(Graphics2D graphics){
        g=graphics;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL,RenderingHints.VALUE_STROKE_PURE);
    }
    void save(){stack.push(g);g=(Graphics2D)g.create();}
    void restore(){g.dispose();g=stack.pop();}
    void picture(PreviewCache.Picture image,float x,float y,float w,float h){
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage((Image)image.data,Math.round(x),Math.round(y),Math.round(w),Math.round(h),null);
    }
    static PreviewCache.Picture decode(byte[] bytes)throws Exception{
        try(javax.imageio.stream.ImageInputStream stream=new javax.imageio.stream.MemoryCacheImageInputStream(new java.io.ByteArrayInputStream(bytes))){
            Iterator<javax.imageio.ImageReader> readers=javax.imageio.ImageIO.getImageReaders(stream);
            if(!readers.hasNext())return null;
            javax.imageio.ImageReader reader=readers.next();
            try{
                reader.setInput(stream,true,true);
                boolean gif=PreviewCache.gif(bytes);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if(!PreviewCache.dimensions(w,h,gif))return null;
                if(gif){
                    if(!PreviewCache.dimensions((bytes[6]&255)+256*(bytes[7]&255),(bytes[8]&255)+256*(bytes[9]&255),true))return null;
                    Image animated=new javax.swing.ImageIcon(bytes).getImage();
                    int width=animated.getWidth(null),height=animated.getHeight(null);
                    return PreviewCache.dimensions(width,height,true)?new PreviewCache.Picture(width,height,animated,true):null;
                }
                javax.imageio.ImageReadParam options=reader.getDefaultReadParam();
                int step=Math.max(1,Math.max(w,h)/1080);
                options.setSourceSubsampling(step,step,0,0);
                Image image=reader.read(0,options);
                return new PreviewCache.Picture(image.getWidth(null),image.getHeight(null),image,false);
            }finally{reader.dispose();}
        }
    }
    void clip(float x,float y,float w,float h,float r){g.clip(new RoundRectangle2D.Float(x,y,w,h,r*2,r*2));}
    void translate(float x,float y){g.translate(x,y);}
    void scale(float x,float y){g.scale(x,y);}
    void box(float x,float y,float w,float h,float r,int color){
        g.setColor(new Color(color,true));g.fill(new RoundRectangle2D.Float(x,y,w,h,2*r,2*r));
    }
    void gradient(float x,float y,float w,float h,int c1,int c2){
        g.setPaint(new GradientPaint(x,y,new Color(c1,true),x,y+h,new Color(c2,true)));
        g.fill(new Rectangle2D.Float(x,y,w,h));
    }
    void horizontalGradient(float x,float y,float w,float h,int left,int right){
        g.setPaint(new GradientPaint(x,y,new Color(left,true),x+w,y,new Color(right,true)));
        g.fill(new Rectangle2D.Float(x,y,w,h));
    }
    void oval(float x,float y,float rx,float ry,int color){
        g.setColor(new Color(color,true));g.fill(new Ellipse2D.Float(x-rx,y-ry,2*rx,2*ry));
    }
    void path(float weight,int color,float... pts){
        Path2D p=new Path2D.Float();
        p.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)p.lineTo(pts[i],pts[i+1]);
        g.setColor(new Color(color,true));
        if(weight==0)g.fill(p);
        else{g.setStroke(new BasicStroke(weight,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));g.draw(p);}
    }
    private static final Set<String> installed=new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames(Locale.ENGLISH)));
    private static final String display=installed.contains("DengXian")?"DengXian":"Microsoft YaHei UI";
    static Font font(String s,float size,boolean bold){
        boolean cjk=false;
        for(int j=0;j<s.length();j++)if(s.charAt(j)>0x2e80 && s.charAt(j)!=0xfe0f){cjk=true;break;}
        boolean semibold=!cjk && bold && installed.contains("Segoe UI Semibold");
        String family=cjk?(bold||size>=16?display:"Microsoft YaHei UI"):semibold?"Segoe UI Semibold":"Segoe UI";
        Font f=fonts.computeIfAbsent(family+size+bold,k->new Font(family,bold&&!semibold?Font.BOLD:Font.PLAIN,1).deriveFont(size));
        if(f.canDisplayUpTo(s)!=-1)return fonts.computeIfAbsent("dialog"+size+bold,k->new Font("Dialog",bold?1:0,1).deriveFont(size));
        return f;
    }
    void text(String s,float x,float y,float size,boolean bold,int color){
        g.setFont(font(s,size,bold));g.setColor(new Color(color,true));g.drawString(s,x,y);
    }
    float width(String s,float size,boolean bold){
        return (float)font(s,size,bold).getStringBounds(s,g.getFontRenderContext()).getWidth();
    }
}
