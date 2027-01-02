package everywhere;

import com.google.gson.*;
import java.util.*;

public final class Project {
    String name, language, description, pushed, license;
    int stars, forks;
    String created="";
    ArrayList<String> topics = new ArrayList<>();
    private transient String explanation;
    private transient Long lastUpdate;

    long timestamp(){
        if(lastUpdate==null)lastUpdate=Updates.fromGitHub(pushed);
        return lastUpdate;
    }
    String updated(){return Updates.local(timestamp());}
    static boolean valid(String name){
        return name!=null && name.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9._-]{1,100}")
                && !name.endsWith("/..") && !name.endsWith("/.");
    }

    String explanation() {
        if(explanation==null)explanation=Guide.explain(description);
        return explanation;
    }

    static String field(JsonObject obj, String key) {
        JsonElement e = obj.get(key);
        return e == null || e.isJsonNull() ? "" : e.getAsString().trim();
    }

    static Project parse(JsonObject item) {
        return parse(item,true);
    }
    static Project parse(JsonObject item,boolean requireLicense) {
        Project p = new Project();
        p.name = field(item, "full_name");
        if (!valid(p.name)) return null;
        p.license = item.has("license") && item.get("license").isJsonObject()?field(item.getAsJsonObject("license"), "spdx_id"):"";
        if (p.license.isEmpty() || p.license.equals("NOASSERTION")){
            if(requireLicense)return null;
            p.license="未注明";
        }
        p.language = field(item, "language");
        p.description = field(item, "description").replaceAll("\\s+", " ");
        p.pushed = field(item, "pushed_at");
        p.created=field(item,"created_at");
        p.stars = item.get("stargazers_count").getAsInt();
        p.forks = item.get("forks_count").getAsInt();
        if (item.has("topics") && item.get("topics").isJsonArray()) {
            for (JsonElement tag : item.getAsJsonArray("topics")) p.topics.add(tag.getAsString().toLowerCase(Locale.ROOT));
        }
        return p;
    }

    String owner() { return name.substring(0, name.indexOf('/')); }
    String title() { return name.substring(name.indexOf('/') + 1); }
    String url() { return "https://github.com/" + name; }
    String version() { return name + "@" + pushed; }
    String summaryId() { return "expanded:" + version(); }
    boolean matches(Collection<String> tags) {
        for (String tag : tags) if (topics.contains(tag) || language.equalsIgnoreCase(tag)
                || language.equalsIgnoreCase(Chinese.topic(tag))) return true;
        return false;
    }
    String translationId() { return version() + ":" + description.hashCode(); }
}
