package everywhere;

import java.util.*;

// Coordinates are logical pixels on Windows and density-independent pixels on Android.
abstract class Ink {
    abstract void picture(PreviewCache.Picture picture,float left,float top,float width,float height);
    abstract void save();
    abstract void restore();
    abstract void clip(float x,float y,float w,float h,float radius);
    abstract void translate(float x, float y);
    abstract void scale(float sx, float sy);
    abstract void box(float x,float y,float w,float h,float radius,int color);
    abstract void gradient(float x,float y,float w,float h,int top,int bottom);
    abstract void horizontalGradient(float x,float y,float w,float h,int left,int right);
    abstract void oval(float x,float y,float rx,float ry,int color);
    abstract void path(float weight,int color,float... points);
    abstract void text(String text,float x,float baseline,float size,boolean bold,int color);
    abstract float width(String text,float size,boolean bold);

    void dot(float x,float y,float r,int c){ oval(x,y,r,r,c); }
    void line(float x,float y,float xx,float yy,float stroke,int c){ path(stroke,c,x,y,xx,yy); }
    void mid(String s,float x,float y,float sz,boolean b,int c) { text(s,x-width(s,sz,b)/2,y,sz,b,c); }
    void right(String s,float x,float y,float sz,boolean b,int c) { text(s,x-width(s,sz,b),y,sz,b,c); }
    String fit(String s,float max,float size,boolean bold) {
        if(width(s,size,bold)<=max) return s;
        int hi=s.length(), lo=0;
        while(lo<hi){
            int m=(lo+hi+1)/2;
            if(width(s.substring(0,m)+"…",size,bold)>max) hi=m-1;
            else lo=m;
        }
        if(lo>0 && Character.isHighSurrogate(s.charAt(lo-1))) lo--;
        return s.substring(0,lo)+"…";
    }
    List<String> wrap(String s,float max,float size,int limit) {
        return wrap(s,max,size,limit,false);
    }
    List<String> wrap(String s,float max,float size,int limit,boolean bold) {
        List<String> result=new ArrayList<>();
        while(!s.isEmpty() && result.size()<limit) {
            if(width(s,size,bold)<=max) { result.add(s); break; }
            if(result.size()==limit-1){ result.add(fit(s,max,size,bold)); break; }
            int lo=1,hi=s.length();
            while(lo<hi){
                int m=(lo+hi+1)/2;
                if(width(s.substring(0,m),size,bold)>max) hi=m-1;
                else lo=m;
            }
            if(lo>1 && Character.isHighSurrogate(s.charAt(lo-1))) lo--;
            int space=s.lastIndexOf(' ',lo);
            if(space>lo*0.65f && lo<s.length() && s.charAt(lo)<128)lo=space;
            // Keep Chinese punctuation off the beginning of a line and avoid orphaned endings.
            if(lo>9 && s.length()-lo<=3 && lo<s.length() && s.charAt(lo)>0x2e80)lo-=5;
            while(lo>1 && lo<s.length() && "，。；：、？！）】》”’…".indexOf(s.charAt(lo))>=0)lo--;
            while(lo>1 && "(（【《“‘".indexOf(s.charAt(lo-1))>=0)lo--;
            if(lo>1 && Character.isHighSurrogate(s.charAt(lo-1)))lo--;
            result.add(s.substring(0,lo));
            s=s.substring(lo).trim();
        }
        return result;
    }
    void arc(float x,float y,float r,float start,float angle,float weight,int c){
        float[] pts=new float[66];
        for(int i=0;i<=32;i++) {
            double a=start+angle*i/32;
            pts[2*i]=x+r*(float)Math.cos(a);
            pts[2*i+1]=y+r*(float)Math.sin(a);
        }
        path(weight,c,pts);
    }
    void ring(float x,float y,float r,float weight,int c) { arc(x,y,r,0,6.2832f,weight,c); }
    void spark(float x,float y,float r,int c){
        float q=r*.27f;
        path(0,c,x-r,y,x-q,y-q,x,y-r,x+q,y-q,x+r,y,x+q,y+q,x,y+r,x-q,y+q);
    }
    void logo(float x,float y,float size){
        save(); translate(x,y); scale(size/40,size/40);
        clip(0,0,40,40,12);
        gradient(0,0,40,40,0xff8876ff,0xff5941df);
        spark(18,21,14,0xffffffff);
        spark(30,10,5,0xffffdd95);
        spark(30,30,3.3f,0xffdcd9ff);
        restore();
    }
    void icon(String name,float x,float y,float size,int c){
        save();translate(x,y);scale(size/24,size/24);
        float w=1.85f;
        switch(name){
            case "sunrise":
                arc(12,16,5,3.1416f,3.1416f,w,c);
                line(12,3,12,6,w,c);line(4,7,6,9,w,c);line(20,7,18,9,w,c);
                line(2,16,22,16,w,c);line(6,20,18,20,w,c);break;
            case "trend":
                path(w,c,2,17,9,10,13,14,22,5);path(w,c,15,5,22,5,22,12);break;
            case "shuffle":
                path(w,c,3,6,6,6,9,9);path(w,c,15,15,18,18,22,18);path(w,c,19,15,22,18,19,21);
                path(w,c,3,18,6,18,18,6,22,6);path(w,c,19,3,22,6,19,9);break;
            case "folder":
                path(w,c,2,7,3,5,9,5,12,8,21,8,22,9,22,18,21,19,3,19,2,18,2,7);
                line(3,11,21,11,w,c);break;
            case "graph":
                ring(6,12,3,w,c);ring(18,5,3,w,c);ring(18,19,3,w,c);
                line(9,10.5f,15,6.5f,w,c);line(9,13.5f,15,17.5f,w,c);break;
            case "book":
                path(w,c,12,6,8,4,2,4,2,18,8,18,12,20,16,18,22,18,22,4,16,4,12,6,12,20);break;
            case "feedback":
                path(w,c,4,4,20,4,21,5,21,16,20,17,10,17,5,21,5,17,4,17,3,16,3,5,4,4);
                line(8,9,16,9,w,c);line(8,13,12,13,w,c);break;
            case "code":
                path(w,c,7,7,2,12,7,17);path(w,c,17,7,22,12,17,17);line(14,4,10,20,w,c);break;
            case "monitor":
                path(w,c,3,4,21,4,22,5,22,16,2,16,2,5,3,4);line(12,16,12,20,w,c);line(8,20,16,20,w,c);break;
            case "moon":
                arc(12,12,9,-.14f,4.65f,w,c);arc(17.5f,5.9f,6.1f,1,3.11f,w,c);break;
            case "sun":
                ring(12,12,4,w,c);
                for(int i=0;i<8;i++){
                    float dx=(float)Math.cos(i*Math.PI/4),dy=(float)Math.sin(i*Math.PI/4);
                    line(12+dx*8,12+dy*8,12+dx*10,12+dy*10,w,c);
                }
                break;
            case "continuous":
                box(3,3,18,8,2,c);box(3,14,18,7,2,c);break;
            case "single":
                path(w,c,5,3,19,3,19,21,5,21,5,3);line(9,16,15,16,w,c);break;
            case "tiles":
                for(int i=0;i<4;i++)box(3+i%2*10,3+i/2*10,8,8,1.6f,c);break;
            case "left":path(w,c,15,5,8,12,15,19);break;
            case "expand":
                path(w,c,4,10,4,4,10,4);path(w,c,14,4,20,4,20,10);
                path(w,c,4,14,4,20,10,20);path(w,c,14,20,20,20,20,14);break;
            case "search":ring(10,10,7,w,c);line(15,15,21,21,w,c);break;
            case "calendar":
                path(w,c,5,5,19,5,21,7,21,19,19,21,5,21,3,19,3,7,5,5);
                line(3,10,21,10,w,c);line(8,3,8,7,w,c);line(16,3,16,7,w,c);
                dot(8,15,1.3f,c);dot(12,15,1.3f,c);break;
            case "hide":ring(12,12,9,w,c);line(7,12,17,12,w,c);break;
            case "import":case "export":
                path(w,c,3,15,3,20,21,20,21,15);
                line(12,3,12,15,w,c);
                if(name.equals("import"))path(w,c,7,10,12,15,17,10);
                else path(w,c,7,8,12,3,17,8);
                break;
            case "cloud":
                path(w,c,6,19,3,18,2,15,3,12,6,11,7,7,11,5,15,6,17,10,20,11,22,14,21,17,18,19,6,19);
                break;
            case "home":
                ring(12,12,9.4f,w,c);path(w,c,16.2f,7.8f,13.8f,13.8f,7.8f,16.2f,10.2f,10.2f,16.2f,7.8f); break;
            case "saved": case "marked":
                path(name.equals("marked")?0:w,c,5,21,5,4,6,3,18,3,19,4,19,21,12,16.5f,5,21);break;
            case "history":
                arc(12,12,9,3.55f,5.55f,w,c);path(w,c,3,4,3,9,8,9);path(w,c,12,7,12,12,15.7f,14);break;
            case "settings":
                for(int i=0;i<8;i++){
                    double t=i*Math.PI/4;
                    float dx=(float)Math.cos(t),dy=(float)Math.sin(t);
                    line(12+dx*8,12+dy*8,12+dx*9.6f,12+dy*9.6f,3,c);
                }
                ring(12,12,8,w,c);ring(12,12,3,w,c);break;
            case "up":path(2.1f,c,5,15,12,8,19,15);break;
            case "down":path(2.1f,c,5,9,12,16,19,9);break;
            case "right":path(w,c,9,5,16,12,9,19);break;
            case "back":path(w,c,14,5,7,12,14,19);line(7,12,21,12,w,c);break;
            case "copy":
                path(w,c,8,9,9,8,20,8,21,9,21,20,20,21,9,21,8,20,8,9);
                path(w,c,15,5,15,4,14,3,4,3,3,4,3,14,4,15,5,15);break;
            case "fork":
                ring(6,5,2.5f,w,c);ring(18,5,2.5f,w,c);ring(12,19,2.5f,w,c);
                path(w,c,6,8,6,10,8,12,16,12,18,10,18,8);line(12,12,12,16,w,c);break;
            case "star":
                path(0,c,12,1,15.3f,8,23,9,17.4f,14.5f,18.8f,22,12,18.5f,5.2f,22,6.6f,14.5f,1,9,8.7f,8);break;
            case "plus":line(5,12,19,12,w,c);line(12,5,12,19,w,c);break;
            case "open":path(w,c,9,5,5,5,4,6,4,19,5,20,18,20,19,19,19,15);path(w,c,13,4,20,4,20,11);line(20,4,10,14,w,c);break;
            case "ai":spark(10,13,10,c);spark(19,5,4,c);spark(19,20,3,c);break;
            case "refresh":arc(12,12,8.5f,-.48f,5.8f,w,c);path(w,c,20,2,20,8,14,8);break;
            case "check":path(2.2f,c,4,12,9,17,20,6);break;
            case "edit":path(w,c,4,20,5,15,17,3,21,7,9,19,4,20);line(14,6,18,10,w,c);break;
            case "sliders":
                line(3,7,8,7,w,c);line(13,7,21,7,w,c);ring(10,7,2.5f,w,c);
                line(3,17,12,17,w,c);line(17,17,21,17,w,c);ring(14,17,2.5f,w,c);break;
            case "box":
                path(w,c,3,7,12,2,21,7,21,17,12,22,3,17,3,7,12,12,21,7);line(12,12,12,22,w,c);break;
            case "key":
                ring(15.5f,8.5f,5.6f,w,c);line(11,13,3,21,w,c);line(6,18,9,21,w,c);line(9,15,11,17,w,c);break;
        }
        restore();
    }
}
