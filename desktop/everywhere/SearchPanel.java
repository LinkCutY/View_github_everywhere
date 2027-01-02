package everywhere;

import java.awt.*;
import java.awt.event.*;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

final class SearchPanel extends JPanel {
    final JTextField field;
    private final Color bg, text, muted, well, accent, soft;
    private final boolean dark;
    static Font type(boolean strong,int size){
        for(String name:new String[]{"Microsoft YaHei UI","Microsoft YaHei","SimSun","Dialog"}){
            Font font=new Font(name,strong?Font.BOLD:Font.PLAIN,size);
            if(font.canDisplayUpTo("中文搜索项目开源Linux")<0)return font;
        }
        return new Font(Font.DIALOG,Font.PLAIN,size);
    }
    SearchPanel(String title,String hint,boolean secret,boolean dark,Consumer<String> done,Runnable close){
        this.dark=dark;
        bg=new Color(dark?0x191c2d:0xffffff);text=new Color(dark?0xf4f4ff:0x16182d);
        muted=new Color(dark?0xb2b8d1:0x58617c);well=new Color(dark?0x101322:0xf6f7fc);
        soft=new Color(dark?0x2b2e48:0xeeeefd);accent=new Color(dark?0xb5abff:0x5c45cd);
        boolean search=title.startsWith("搜索"), smart=title.contains("功能");
        setOpaque(false);setBorder(new EmptyBorder(23,26,21,26));
        setLayout(new BoxLayout(this,BoxLayout.Y_AXIS));
        JPanel head=row();
        head.add(label(smart?"AI 搜索":search?"搜索项目":title,21,true,text));
        head.add(Box.createHorizontalGlue());
        head.add(button("×",false,close,32,32));
        add(head);gap(9);
        String help=search&&!smart?"输入项目名、关键词或 #话题，支持近似拼写和中文标签":hint;
        for(int pos=0;pos<help.length();){
            int end=pos+1;FontMetrics fm=getFontMetrics(type(false,13));
            while(end<help.length() && fm.stringWidth(help.substring(pos,end+1))<466)end++;
            JPanel line=row();line.add(label(help.substring(pos,end),13,false,muted));add(line);
            pos=end;
        }
        gap(18);
        field=secret?new JPasswordField():new JTextField();
        field.setFont(type(false,17));field.setForeground(text);field.setCaretColor(accent);
        field.setOpaque(false);field.setBackground(well);field.setSelectionColor(new Color(0x6652cb));field.setSelectedTextColor(Color.WHITE);
        field.setBorder(new EmptyBorder(0,0,0,0));field.enableInputMethods(true);
        JPanel input=new JPanel(new BorderLayout()){
            protected void paintComponent(Graphics g){
                Graphics2D p=(Graphics2D)g.create();smooth(p);
                p.setColor(well);p.fillRoundRect(0,0,getWidth(),getHeight(),24,24);
                p.setColor(field.isFocusOwner()?accent:soft);p.setStroke(new BasicStroke(1.6f));
                p.drawRoundRect(1,1,getWidth()-3,getHeight()-3,22,22);
                if(search){p.setColor(muted);p.drawOval(17,16,13,13);p.drawLine(29,28,35,34);}
                p.dispose();
            }
        };
        input.setOpaque(false);input.setAlignmentX(LEFT_ALIGNMENT);input.setBorder(new EmptyBorder(7,search?46:14,7,11));
        input.setPreferredSize(new Dimension(474,51));input.setMaximumSize(input.getPreferredSize());
        input.add(field);add(input);
        field.addFocusListener(new FocusAdapter(){
            public void focusGained(FocusEvent e){input.repaint();}
            public void focusLost(FocusEvent e){input.repaint();}
        });
        if(search){
            gap(13);
            JPanel chips=row();chips.add(label("试试",12,false,muted));
            String[] options=smart?new String[]{"本地视频生成字幕","批量整理照片","离线笔记"}:new String[]{"机器学习","开发工具","#rust","Markdown"};
            for(String s:options){
                chips.add(Box.createHorizontalStrut(8));
                int width=chips.getFontMetrics(type(false,13)).stringWidth(s)+23;
                chips.add(button(s,false,()->{field.setText(s);field.requestFocusInWindow();field.selectAll();},width,30));
            }
            add(chips);
        }
        gap(24);
        JPanel actions=row();
        if(search)actions.add(label("Enter 搜索    Esc 关闭",12,false,muted));
        actions.add(Box.createHorizontalGlue());
        Runnable submit=()->{
            String value=secret?new String(((JPasswordField)field).getPassword()):field.getText();
            if(search && value.trim().isEmpty()){field.requestFocusInWindow();return;}
            field.setText("");close.run();done.accept(value);
        };
        field.addActionListener(e->submit.run());
        actions.add(button("取消",false,close,76,38));actions.add(Box.createHorizontalStrut(10));
        actions.add(button(search?"搜索":secret?"保存":"确定",true,submit,96,38));add(actions);
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE,0),"close");
        getActionMap().put("close",new AbstractAction(){public void actionPerformed(ActionEvent e){close.run();}});
    }
    private void gap(int n){add(Box.createVerticalStrut(n));}
    private static void smooth(Graphics2D g){g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);}
    protected void paintChildren(Graphics g){
        Graphics2D p=(Graphics2D)g.create();p.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        super.paintChildren(p);p.dispose();
    }
    protected void paintComponent(Graphics g){
        Graphics2D p=(Graphics2D)g.create();smooth(p);
        p.setColor(bg);p.fillRoundRect(0,0,getWidth(),getHeight(),30,30);
        p.setColor(dark?new Color(0x3e425f):new Color(0xe1e3ef));p.drawRoundRect(0,0,getWidth()-1,getHeight()-1,30,30);
        p.dispose();
    }
    private JPanel row(){
        JPanel panel=new JPanel();panel.setLayout(new BoxLayout(panel,BoxLayout.X_AXIS));
        panel.setOpaque(false);panel.setAlignmentX(LEFT_ALIGNMENT);return panel;
    }
    private JLabel label(String s,int size,boolean strong,Color ink){
        JLabel label=new JLabel(s);label.setFont(type(strong,size));label.setForeground(ink);return label;
    }
    private JButton button(String s,boolean primary,Runnable action,int w,int h){
        JButton b=new JButton(s){
            protected void paintComponent(Graphics canvas){
                Graphics2D p=(Graphics2D)canvas.create();smooth(p);
                boolean over=getModel().isRollover()||isFocusOwner();
                p.setColor(primary?new Color(over?0x7963f3:0x654cde):over?(dark?new Color(0x403d68):new Color(0xdedaff)):soft);
                p.fillRoundRect(0,0,getWidth(),getHeight(),h/2,h/2);p.dispose();super.paintComponent(canvas);
            }
        };
        b.setFont(type(primary,s.equals("×")?20:h>=36?14:13));b.setForeground(primary?Color.WHITE:accent);
        b.setContentAreaFilled(false);b.setBorderPainted(false);b.setFocusPainted(false);b.setOpaque(false);
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.setBorder(new EmptyBorder(0,0,0,0));
        Dimension size=new Dimension(w,h);b.setPreferredSize(size);b.setMinimumSize(size);b.setMaximumSize(size);
        b.addActionListener(e->action.run());return b;
    }
    static void show(Component owner,String title,String hint,boolean secret,boolean dark,String initial,Consumer<String> accept){
        JDialog dialog=new JDialog(SwingUtilities.getWindowAncestor(owner),title,Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setUndecorated(true);
        SearchPanel panel=new SearchPanel(title,hint,secret,dark,accept,dialog::dispose);
        if(!secret){panel.field.setText(initial);panel.field.selectAll();}
        dialog.setContentPane(panel);dialog.pack();
        if(dialog.getGraphicsConfiguration().getDevice().isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT))
            dialog.setShape(new java.awt.geom.RoundRectangle2D.Double(0,0,dialog.getWidth(),dialog.getHeight(),30,30));
        dialog.setLocationRelativeTo(owner);dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        SwingUtilities.invokeLater(panel.field::requestFocusInWindow);
        dialog.setVisible(true);panel.field.setText("");owner.requestFocusInWindow();
    }
}
