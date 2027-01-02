package everywhere;

import android.graphics.*;

final class DroidInk extends Ink {
    private final Canvas canvas;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG|Paint.SUBPIXEL_TEXT_FLAG);
    private final Path shape = new Path();

    DroidInk(Canvas canvas) { this.canvas = canvas; }
    void save(){canvas.save();}
    void restore(){canvas.restore();}
    private static final class Animation {
        final Movie movie;
        final Bitmap buffer;
        final Canvas offscreen;
        final long started=android.os.SystemClock.uptimeMillis();
        Animation(Movie movie){
            this.movie=movie;
            buffer=Bitmap.createBitmap(movie.width(),movie.height(),Bitmap.Config.ARGB_8888);
            offscreen=new Canvas(buffer);
        }
        Bitmap frame(){
            buffer.eraseColor(0);
            long elapsed=android.os.SystemClock.uptimeMillis()-started;
            movie.setTime((int)(elapsed%Math.max(100,movie.duration())));
            movie.draw(offscreen,0,0);
            return buffer;
        }
    }
    static PreviewCache.Picture decode(byte[] bytes){
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        boolean gif=PreviewCache.gif(bytes);
        if(!PreviewCache.dimensions(options.outWidth,options.outHeight,gif))return null;
        if(gif){
            Movie movie=Movie.decodeByteArray(bytes,0,bytes.length);
            if(movie!=null && PreviewCache.dimensions(movie.width(),movie.height(),true))
                return new PreviewCache.Picture(movie.width(),movie.height(),new Animation(movie),true);
        }
        options.inJustDecodeBounds=false;options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>1640)options.inSampleSize*=2;
        Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(image==null)return null;
        return new PreviewCache.Picture(image.getWidth(),image.getHeight(),image,false);
    }
    void picture(PreviewCache.Picture image,float x,float y,float w,float h){
        Bitmap bitmap=image.motion?((Animation)image.data).frame():(Bitmap)image.data;
        ink(Color.WHITE);pen.setFilterBitmap(true);
        canvas.drawBitmap(bitmap,null,new RectF(x,y,x+w,y+h),pen);
    }
    void translate(float x,float y){canvas.translate(x,y);}
    void scale(float x,float y){canvas.scale(x,y);}
    void clip(float x,float y,float w,float h,float r){
        if(r==0)canvas.clipRect(x,y,x+w,y+h);
        else{
            shape.reset();shape.addRoundRect(x,y,x+w,y+h,r,r,Path.Direction.CW);
            canvas.clipPath(shape);
        }
    }
    void ink(int c){pen.setColor(c);pen.setStyle(Paint.Style.FILL);}
    void box(float x,float y,float w,float h,float r,int c){
        ink(c);canvas.drawRoundRect(x,y,x+w,y+h,r,r,pen);
    }
    void gradient(float x,float y,float w,float h,int c1,int c2){
        ink(Color.WHITE);
        pen.setShader(new LinearGradient(x,y,x,y+h,c1,c2,Shader.TileMode.CLAMP));
        canvas.drawRect(x,y,x+w,y+h,pen);pen.setShader(null);
    }
    void horizontalGradient(float x,float y,float w,float h,int left,int right){
        ink(Color.WHITE);
        pen.setShader(new LinearGradient(x,y,x+w,y,left,right,Shader.TileMode.CLAMP));
        canvas.drawRect(x,y,x+w,y+h,pen);pen.setShader(null);
    }
    void oval(float x,float y,float rx,float ry,int c){
        ink(c);canvas.drawOval(x-rx,y-ry,x+rx,y+ry,pen);
    }
    void path(float weight,int c,float... pts){
        ink(c);shape.reset();shape.moveTo(pts[0],pts[1]);
        for(int i=2;i<pts.length;i+=2)shape.lineTo(pts[i],pts[i+1]);
        if(weight>0){
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(weight);
            pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        } else shape.close();
        canvas.drawPath(shape,pen);
    }
    static final Typeface MEDIUM=Typeface.create("sans-serif-medium",Typeface.NORMAL);
    void font(float size,boolean bold){
        pen.setTypeface(bold?(size>=24?Typeface.DEFAULT_BOLD:MEDIUM):Typeface.DEFAULT);
        pen.setTextSize(size);
    }
    void text(String s,float x,float y,float size,boolean bold,int c){
        ink(c);font(size,bold);canvas.drawText(s,x,y,pen);
    }
    float width(String s,float size,boolean bold){
        font(size,bold);return pen.measureText(s);
    }
}
