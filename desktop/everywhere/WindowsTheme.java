package everywhere;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;
import javax.swing.*;
import javax.swing.plaf.ColorUIResource;
import java.awt.Color;
import static java.lang.foreign.ValueLayout.*;

final class WindowsTheme {
    // AppsUseLightTheme is the user's application preference, independent of the taskbar.
    static boolean dark(){
        try(Arena a=Arena.ofConfined()){
            SymbolLookup api=SymbolLookup.libraryLookup(System.getenv("SystemRoot")+"\\System32\\Advapi32.dll",a);
            java.lang.invoke.MethodHandle get=Linker.nativeLinker().downcallHandle(
                    api.find("RegGetValueW").orElseThrow(),FunctionDescriptor.of(JAVA_INT,ADDRESS,ADDRESS,ADDRESS,JAVA_INT,ADDRESS,ADDRESS,ADDRESS));
            MemorySegment key=a.allocateFrom("Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",StandardCharsets.UTF_16LE);
            MemorySegment name=a.allocateFrom("AppsUseLightTheme",StandardCharsets.UTF_16LE);
            MemorySegment data=a.allocate(JAVA_INT),size=a.allocateFrom(JAVA_INT,4);
            int result=(int)get.invokeExact(MemorySegment.ofAddress(-2147483647L),key,name,0x10,MemorySegment.NULL,data,size);
            return result==0 && data.get(JAVA_INT,0)==0;
        }catch(Throwable unavailable){return false;}
    }
    static void dialogs(boolean dark){
        for(String key:new String[]{"Panel","OptionPane","Label","TextField","PasswordField","Button","ComboBox","List","ScrollPane","Viewport","ToolBar","FileChooser","Table","ToggleButton"}){
            ColorUIResource fg=dark?new ColorUIResource(0xe9ecfa):null;
            UIManager.put(key+".foreground",fg);
            UIManager.put(key+".caretForeground",fg);
            UIManager.put(key+".background",dark?new ColorUIResource(key.endsWith("Field")?0x303449:0x1b1d2d):null);
        }
        UIManager.put("OptionPane.messageForeground",dark?new Color(0xe9ecfa):null);
        UIManager.put("Button.gradient",dark?java.util.Arrays.asList(.3f,0f,new Color(0x3c4059),new Color(0x343854),new Color(0x33354a)):null);
    }
}
