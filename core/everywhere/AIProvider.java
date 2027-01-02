package everywhere;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.util.List;

/** A snapshot of one configured model. Call only from a worker, never the UI thread. */
interface AIProvider {
    enum Task { SUMMARY, REWRITE, SEARCH, TOPICS, CLASSIFY, REVIEW, TEST }
    JsonObject complete(Task task,String instructions,String input) throws IOException;
    List<String> models() throws IOException;
    String label();
    int parallelism();
    void cancel();
}
