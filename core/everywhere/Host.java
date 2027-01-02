package everywhere;

import java.util.function.Consumer;

interface Host {
    default boolean supportsSystemHosts(){return false;}
    default boolean systemHosts(String mappings)throws Exception{return false;}
    default boolean systemDark(){return false;}
    default void applyTheme(boolean dark){}
    default PreviewCache.Decoder decoder(){return null;}
    interface Source { java.io.InputStream open()throws java.io.IOException; }
    interface Target { java.io.OutputStream open()throws java.io.IOException; }
    default void pickMarkdown(Consumer<Source> read){}
    default void saveMarkdown(Consumer<Target> write){}
    default java.io.File modelDirectory() throws Exception { return null; }
    void post(Runnable task, int delayMs);
    void draw();
    void copy(String url);
    void open(String url);
    void prompt(String title, String hint, boolean password, Consumer<String> accept);
    default void edit(String title,String hint,String initial,Consumer<String> accept){
        prompt(title,hint,false,accept);
    }
    void confirm(String message, Runnable yes);
    String seal(String secret) throws Exception;
    String unseal(String encoded) throws Exception;
}
