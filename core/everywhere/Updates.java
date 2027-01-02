package everywhere;

import java.time.*;
import java.time.format.*;
import java.util.Locale;

final class Updates {
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm",Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    static long parse(String value){
        String s=value.trim();
        if(s.length()==10)return LocalDate.parse(s).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if(s.endsWith("Z"))return Instant.parse(s).toEpochMilli();
        return LocalDateTime.parse(s,STAMP).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }
    static long fromGitHub(String s){
        if(s==null || s.isEmpty())return 0;
        try{return parse(s);}catch(DateTimeException e){return 0;}
    }
    static String local(long time){
        return time<=0?"暂无记录":STAMP.format(Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()));
    }
    static String filter(long time){
        return time<=0?"":" pushed:>"+Instant.ofEpochMilli(time).toString();
    }
}
