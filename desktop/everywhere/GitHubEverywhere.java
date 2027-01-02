package everywhere;

import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.nio.channels.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.Timer;

public final class GitHubEverywhere extends JPanel implements Host {
    private final App app;
    private final Screen ui;
    private int startY,lastY,scrollPage;
    private boolean dragged;
    private double pending;
    private Timer animation;
    private static FileLock lock;

    GitHubEverywhere(File home){
        app = new App(this,home,new Api());
        applyTheme(app.dark);
        Timer themeWatch=new Timer(4500,e->{if(isShowing() && app.state.theme==0)app.refreshTheme();});
        themeWatch.start();
        ui = new Screen(app);
        setFocusable(true);
        MouseAdapter mouse=new MouseAdapter(){
            public void mousePressed(MouseEvent e){
                if(animation!=null)animation.stop();
                ui.views.start(e.getX(),e.getY());
                ui.beginSlide(e.getX(),e.getY());
                pending=0;dragged=false;startY=lastY=e.getY();requestFocusInWindow();
            }
            public void mouseDragged(MouseEvent e){
                if(!SwingUtilities.isLeftMouseButton(e))return;
                if(ui.views.move(e.getX(),e.getY())){dragged=ui.views.dragging;return;}
                if(app.reader.single()||app.reader.menu)return;
                if(ui.slide(e.getX(),e.getY())){dragged=true;return;}
                if(Math.abs(e.getY()-startY)>4)dragged=true;
                if(dragged){app.scrollBy(lastY-e.getY());lastY=e.getY();}
            }
            public void mouseReleased(MouseEvent e){
                if(SwingUtilities.isRightMouseButton(e)){ui.feedbackAt(e.getX(),e.getY());return;}
                if(!SwingUtilities.isLeftMouseButton(e))return;
                if(ui.views.release(e.getX(),e.getY(),false) || dragged || Math.abs(e.getY()-startY)>8)return;
                Runnable action=ui.hit(e.getX(),e.getY());
                if(action!=null)action.run();
            }
            public void mouseMoved(MouseEvent e){
                ui.hoverX=e.getX();ui.hoverY=e.getY();
                setCursor(Cursor.getPredefinedCursor(ui.hit(ui.hoverX,ui.hoverY)==null?Cursor.DEFAULT_CURSOR:Cursor.HAND_CURSOR));
                repaint();
            }
            public void mouseExited(MouseEvent e){ui.hoverX=ui.hoverY=-1;repaint();}
            public void mouseWheelMoved(MouseWheelEvent e){
                if(app.reader.single())ui.views.wheel(e.getPreciseWheelRotation(),e.isShiftDown());
                else glide(e.getPreciseWheelRotation()*78);
            }
        };
        addMouseListener(mouse);addMouseMotionListener(mouse);addMouseWheelListener(mouse);
        addKeyListener(new KeyAdapter(){
            public void keyPressed(KeyEvent e){
                if(app.reader.menu){
                    if(e.getKeyCode()==KeyEvent.VK_ESCAPE)app.back();
                    return;
                }
                switch(e.getKeyCode()){
                    case KeyEvent.VK_LEFT:if(app.reader.single())ui.views.step(-1,true);break;
                    case KeyEvent.VK_RIGHT:if(app.reader.single())ui.views.step(1,true);break;
                    case KeyEvent.VK_F11:if(app.page==App.HOME && app.zoom==null)app.extra.immersion();break;
                    case KeyEvent.VK_F:if(e.isControlDown())app.promptSearch();break;
                    case KeyEvent.VK_DOWN:glide(72);break;
                    case KeyEvent.VK_UP:glide(-72);break;
                    case KeyEvent.VK_PAGE_DOWN: case KeyEvent.VK_SPACE:glide(Math.max(100,ui.bottom-ui.y-64));break;
                    case KeyEvent.VK_PAGE_UP:glide(-Math.max(100,ui.bottom-ui.y-64));break;
                    case KeyEvent.VK_ESCAPE:case KeyEvent.VK_BACK_SPACE:app.back();break;
                    case KeyEvent.VK_ENTER:if(app.page==App.HOME && app.current()!=null)app.show(app.current());break;
                    case KeyEvent.VK_S:if(app.current()!=null && (app.page==App.HOME||app.page==App.DETAIL))app.favorite(app.current());break;
                    case KeyEvent.VK_C:if(e.isControlDown() && app.current()!=null && (app.page==App.HOME||app.page==App.DETAIL))copy(app.current().url());break;
                }
            }
        });
    }
    void glide(double pixels){
        if(app.reader.single()){ui.views.step(pixels<0?-1:1,false);return;}
        if(scrollPage!=app.page || pending*pixels<0)pending=0;
        scrollPage=app.page;
        pending+=pixels;
        if(animation==null)animation=new Timer(14,e->{
            if(app.reader.single() || scrollPage!=app.page || Math.abs(pending)<0.5){
                pending=0;animation.stop();return;
            }
            int step=(int)Math.copySign(Math.ceil(Math.abs(pending)*.31),pending);
            pending-=step;
            app.scrollBy(step);
        });
        if(!animation.isRunning())animation.start();
    }
    protected void paintComponent(Graphics graphics){
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();
        try { ui.paint(new AwtInk(g),getWidth(),getHeight()); } finally { g.dispose(); }
    }
    public File modelDirectory(){
        String path=System.getProperty("jpackage.app-path");
        return path==null?new File("lib/translation"):new File(new File(path).getParentFile(),"app/translation");
    }
    public void post(Runnable job,int delay){
        if(delay==0){SwingUtilities.invokeLater(job);return;}
        Timer timer=new Timer(delay,e->job.run());timer.setRepeats(false);timer.start();
    }
    public void draw(){repaint();}
    public boolean supportsSystemHosts(){return System.getProperty("jpackage.app-path")!=null;}
    public boolean systemHosts(String mappings)throws Exception{return WindowsHosts.request(mappings);}
    public boolean systemDark(){return WindowsTheme.dark();}
    public void applyTheme(boolean dark){
        setBackground(new Color(dark?Screen.DARK_BG:Screen.LIGHT_BG));
        WindowsTheme.dialogs(dark);
    }
    public PreviewCache.Decoder decoder(){return AwtInk::decode;}
    public void open(String url){
        try{Desktop.getDesktop().browse(URI.create(url));}
        catch(Exception e){app.say("无法打开链接，请复制后访问");}
    }
    public void copy(String url){
        try { Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(url),null);app.say("已复制项目链接"); }
        catch(Exception e){app.say("剪贴板正忙，请重试");}
    }
    public String seal(String value)throws Exception{return WindowsVault.seal(value);}
    private JFileChooser markdownDialog(){
        JFileChooser chooser=new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Markdown 文档","md","markdown"));
        return chooser;
    }
    public void pickMarkdown(Consumer<Source> read){
        JFileChooser chooser=markdownDialog();
        chooser.setDialogTitle("导入 Markdown 收藏");
        if(chooser.showDialog(this,"导入")==JFileChooser.APPROVE_OPTION){
            File file=chooser.getSelectedFile();
            read.accept(()->new FileInputStream(file));
        }
        requestFocusInWindow();
    }
    public void saveMarkdown(Consumer<Target> write){
        JFileChooser chooser=markdownDialog();
        chooser.setSelectedFile(new File("GitHubEverywhere收藏.md"));
        chooser.setDialogTitle("导出 Markdown 收藏");
        if(chooser.showDialog(this,"导出")==JFileChooser.APPROVE_OPTION){
            File selected=chooser.getSelectedFile();
            File file=selected.getName().matches("(?i).*\\.(md|markdown)")?selected:new File(selected.getPath()+".md");
            Runnable save=()->write.accept(()->new FileOutputStream(file));
            if(file.exists())confirm("同名文件已存在，覆盖该文件？",save);
            else save.run();
        }
        requestFocusInWindow();
    }
    public String unseal(String value)throws Exception{return WindowsVault.unseal(value);}
    public void prompt(String title,String hint,boolean secret,Consumer<String> accept){
        SearchPanel.show(this,title,hint,secret,app.dark,"",accept);
    }
    public void edit(String title,String hint,String initial,Consumer<String> accept){
        SearchPanel.show(this,title,hint,false,app.dark,initial,accept);
    }
    public void confirm(String message,Runnable yes){
        int ok=JOptionPane.showOptionDialog(this,message,"GitHubEverywhere",JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE,null,new String[]{"确认","取消"},"取消");
        if(ok==0)yes.run();
        requestFocusInWindow();
    }
    static BufferedImage logo(){
        BufferedImage icon=new BufferedImage(256,256,BufferedImage.TYPE_INT_ARGB);
        Graphics2D g=icon.createGraphics();
        new AwtInk(g).logo(0,0,256);g.dispose();
        return icon;
    }

    public static void main(String[] args){
        if(args.length==2 && WindowsHosts.ACTION.equals(args[0])){
            System.exit(WindowsHosts.run(args[1]));return;
        }
        System.setProperty("java.net.useSystemProxies","true");
        SwingUtilities.invokeLater(()->{
            UIManager.put("OptionPane.messageFont",new Font("Microsoft YaHei UI",Font.PLAIN,15));
            UIManager.put("Button.font",new Font("Microsoft YaHei UI",Font.PLAIN,14));
            File home=new File(System.getenv().getOrDefault("LOCALAPPDATA",System.getProperty("user.home")),"GitHubEverywhere");
            try {
                if(!home.isDirectory() && !home.mkdirs()) throw new IOException();
                lock=new RandomAccessFile(new File(home,"instance.lock"),"rw").getChannel().tryLock();
                if(lock==null){JOptionPane.showMessageDialog(null,"GitHubEverywhere已经打开");return;}
            } catch(IOException e){JOptionPane.showMessageDialog(null,"无法访问本机数据文件夹");return;}
            GitHubEverywhere client=new GitHubEverywhere(home);
            JFrame frame=new JFrame("GitHubEverywhere  ·  开源项目发现");
            frame.setIconImage(logo());frame.setContentPane(client);
            frame.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            frame.addWindowListener(new WindowAdapter(){
                public void windowClosing(WindowEvent e){client.app.close();frame.dispose();System.exit(0);}
            });
            Rectangle screen=GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            frame.setMinimumSize(new Dimension(Math.min(820,screen.width),Math.min(620,screen.height)));
            frame.setSize(Math.min(1136,screen.width),Math.min(858,screen.height));
            frame.setLocationRelativeTo(null);frame.setVisible(true);
            client.requestFocusInWindow();
            client.app.launch();
        });
    }
}
