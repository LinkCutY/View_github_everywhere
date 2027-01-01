package starflow;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.os.*;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

public final class MainActivity extends Activity implements Host {
    final Handler main=new Handler(Looper.getMainLooper());
    App app;
    Surface surface;
    FrameLayout root;
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        app=new App(this,getFilesDir(),new Api());
        surface=new Surface(this);
        root=new FrameLayout(this);
        applyTheme(app.dark);root.addView(surface);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(i.left,i.top,i.right,i.bottom);
            } else v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
        if(Build.VERSION.SDK_INT>=33){
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,()->{if(!app.back())finish();});
        }
        app.launch();
    }
    @Override public void onBackPressed(){ if(!app.back())super.onBackPressed(); }
    @Override public void onStop(){app.persist();super.onStop();}
    @Override public void onDestroy(){app.close();main.removeCallbacksAndMessages(null);super.onDestroy();}
    public void draw(){if(surface!=null)surface.invalidate();}
    public PreviewCache.Decoder decoder(){return DroidInk::decode;}
    public boolean systemDark(){
        return (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
            ==android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }
    public void applyTheme(boolean dark){
        int color=dark?0xff10121e:Screen.LIGHT_BG;
        root.setBackgroundColor(color);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:
                View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        getWindow().setStatusBarColor(color);getWindow().setNavigationBarColor(dark?0xff1b1e2e:Screen.WHITE);
    }
    @Override public void onConfigurationChanged(android.content.res.Configuration config){
        super.onConfigurationChanged(config);
        app.refreshTheme();applyTheme(app.dark);
    }
    @Override protected void onResume(){
        super.onResume();
        app.refreshTheme();
        if(app.daily() && app.page==App.HOME && !app.loading && !app.state.dailyKey.equals(app.dailyKey()))app.openDaily();
    }
    private int dialogTheme(){
        return app.dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert;
    }
    public File modelDirectory()throws IOException{
        File directory=new File(getNoBackupFilesDir(),"en-zh-v1");
        if(!directory.isDirectory() && !directory.mkdirs())throw new IOException();
        for(String file:Translator.FILES){
            File dest=new File(directory,file);
            if(dest.isFile())continue;
            File temp=new File(directory,file+".tmp");
            try(InputStream in=getAssets().open("translation/"+file)){
                Files.copy(in,temp.toPath(),StandardCopyOption.REPLACE_EXISTING);
            }
            Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }
        return directory;
    }
    public void post(Runnable job,int delay){main.postDelayed(job,delay);}
    public void open(String url){
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(ActivityNotFoundException ex){app.say("未找到可打开 GitHub 链接的应用");}
    }
    public void copy(String url){
        ClipboardManager cb=getSystemService(ClipboardManager.class);
        cb.setPrimaryClip(ClipData.newPlainText("GitHub",url));
        if(Build.VERSION.SDK_INT<33)app.say("已复制项目链接");
    }
    public String seal(String value)throws Exception{return AndroidVault.seal(value);}
    private Consumer<Source> openFile;
    private Consumer<Target> saveFile;
    public void pickMarkdown(Consumer<Source> read){
        openFile=read;
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),101);}
        catch(ActivityNotFoundException e){openFile=null;app.say("找不到系统文件选择器");}
    }
    public void saveMarkdown(Consumer<Target> write){
        saveFile=write;
        try{startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/markdown").putExtra(Intent.EXTRA_TITLE,"星流收藏.md"),102);}
        catch(ActivityNotFoundException e){saveFile=null;app.say("找不到系统文件选择器");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        Uri uri=data==null?null:data.getData();
        if(result==RESULT_OK && uri!=null && "content".equals(uri.getScheme())){
            if(request==101 && openFile!=null)openFile.accept(()->getContentResolver().openInputStream(uri));
            if(request==102 && saveFile!=null)saveFile.accept(()->getContentResolver().openOutputStream(uri,"wt"));
        }
        openFile=null;saveFile=null;
    }
    public String unseal(String value)throws Exception{return AndroidVault.unseal(value);}
    public void confirm(String msg,Runnable yes){
        new AlertDialog.Builder(this,dialogTheme()).setMessage(msg).setPositiveButton("确认",(d,i)->yes.run())
                .setNegativeButton("取消",null).show();
    }
    public void prompt(String title,String hint,boolean secret,Consumer<String> accept){
        EditText text=new EditText(new ContextThemeWrapper(this,dialogTheme()));
        text.setHint(hint);text.setSingleLine(true);
        text.setInputType(InputType.TYPE_CLASS_TEXT|(secret?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS));
        text.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        int padding=(int)(20*getResources().getDisplayMetrics().density);
        FrameLayout holder=new FrameLayout(this);
        holder.setPadding(padding,padding/2,padding,0);holder.addView(text);
        AlertDialog dlg=new AlertDialog.Builder(this,dialogTheme()).setTitle(title).setView(holder)
                .setPositiveButton(title.startsWith("搜索")?"搜索":secret?"保存":"确定",(d,i)->accept.accept(text.getText().toString())).setNegativeButton("取消",null).create();
        if(secret)dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dlg.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        dlg.show();text.requestFocus();
    }

    final class Surface extends View {
        final Screen ui=new Screen(app);
        float density=getResources().getDisplayMetrics().density;
        float unit=density, carry;
        int previous, flingPage;
        boolean interrupted;
        final OverScroller scroller;
        final GestureDetector gestures;
        Surface(Context context){
            super(context);
            setFocusable(true);setClickable(true);
            scroller=new OverScroller(context);
            gestures=new GestureDetector(context,new GestureDetector.SimpleOnGestureListener(){
                @Override public boolean onDown(MotionEvent e) {
                    interrupted=!scroller.isFinished() && scroller.getCurrVelocity()>80*density;
                    scroller.forceFinished(true);
                    carry=0;
                    return true;
                }
                @Override public boolean onSingleTapUp(MotionEvent e) {
                    if(interrupted)return true;
                    performClick();
                    Runnable tap=ui.hit(e.getX()/unit,e.getY()/unit);
                    if(tap!=null)tap.run();
                    return true;
                }
                @Override public boolean onScroll(MotionEvent e1,MotionEvent e2,float dx,float dy){
                    scrollPixels(dy);
                    return true;
                }
                @Override public boolean onFling(MotionEvent e1,MotionEvent e2,float vx,float vy){
                    if(Math.abs(vy)<Math.abs(vx))return false;
                    int cap=Math.round(4500*unit);
                    previous=0;flingPage=app.page;
                    scroller.fling(0,0,0,Math.max(-cap,Math.min(cap,Math.round(-vy))),
                            0,0,-getHeight()*4,getHeight()*4);
                    postInvalidateOnAnimation();
                    return true;
                }
            });
            gestures.setIsLongpressEnabled(false);
            gestures.setOnDoubleTapListener(null);
        }
        void scrollPixels(float pixels){
            carry+=pixels/unit;
            int delta=Math.round(carry);
            carry-=delta;
            if(delta!=0)app.scrollBy(delta);
        }
        @Override public void computeScroll(){
            if(flingPage!=app.page){scroller.forceFinished(true);return;}
            if(scroller.computeScrollOffset()){
                int at=scroller.getCurrY();
                scrollPixels(at-previous);
                previous=at;
                postInvalidateOnAnimation();
            }
        }
        protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            unit=Math.min(density,Math.min(getHeight()/580f,getWidth()/320f));
            if(unit<=0)return;
            canvas.save();canvas.scale(unit,unit);
            ui.paint(new DroidInk(canvas),getWidth()/unit,getHeight()/unit);
            canvas.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent event) {return gestures.onTouchEvent(event);}
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
