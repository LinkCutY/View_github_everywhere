package everywhere;

import java.util.*;
import java.util.regex.*;

// Short fragments, titles and compound software terms are often mistranslated as everyday prose.
final class Glossary {
    private static final LinkedHashMap<String,String> phrases=new LinkedHashMap<>();
    static {
        phrase("reverse engineer anything","对各类软件进行逆向分析");
        phrase("reimagine everything","重新构想它们的实现方式");
        phrase("app behavior","应用行为");
        phrase("native binaries","原生二进制文件");
        phrase("the ai that really does things","能实际执行任务的人工智能助手");
        phrase("any os","支持各种操作系统");
        phrase("any platform","可在多种平台运行");
        phrase("the lobster way","延续龙虾风格");
        phrase("project-based tutorials","项目实战教程");
        phrase("agentic skills framework","智能体技能框架");
        phrase("software development methodology","软件开发方法");
        phrase("command-line audio/video downloader","命令行音视频下载工具");
        phrase("machine learning framework","机器学习框架");
        phrase("agent engineering platform","智能体开发平台");
        phrase("agent platform","智能体平台");
        phrase("animation engine","动画引擎");
        phrase("explanatory math videos","数学讲解视频");
        phrase("web ui","网页界面");
        phrase("web interface","网页界面");
        phrase("command-line tool","命令行工具");
        phrase("command line tool","命令行工具");
        phrase("web framework","网站开发框架");
        phrase("web scraping framework","网页采集框架");
        phrase("image generation","图像生成");
        phrase("code editor","代码编辑器");
        phrase("developer tools","开发工具");
        phrase("programming languages","编程语言");
        phrase("open source projects","开源项目");
        phrase("deep learning","深度学习");
        phrase("machine learning","机器学习");
        phrase("large language models","大语言模型");
        phrase("free and open source","免费开源");
    }
    private static void phrase(String source,String zh){phrases.put(source,zh);}
    private static String shortForm(String raw){
        String lower=raw.toLowerCase(Locale.ROOT).replaceFirst("[.!?]+$","").trim();
        if(phrases.containsKey(lower))return phrases.get(lower);
        String normalized=lower.replaceFirst("^(?:a |an |the )","")
                .replaceFirst(" that works$","").replaceFirst(" for everyone$","");
        String prefix="";
        for(String[] pair:new String[][]{{"curated list of ","精选"},{"feature-rich ","功能丰富的"},
                {"open source ","开源"},{"open-source ","开源"},{"proactive ","主动式"},{"simple ","简洁的"},
                {"lightweight ","轻量级"},{"fast ","高速"}}){
            if(normalized.startsWith(pair[0])){
                normalized=normalized.substring(pair[0].length());
                prefix+=pair[1];
            }
        }
        if(phrases.containsKey(normalized))return prefix+phrases.get(normalized);
        String[] both=normalized.split(" (?:&|and) ");
        if(both.length==2 && phrases.containsKey(both[0]) && phrases.containsKey(both[1]))
            return prefix+phrases.get(both[0])+"和"+phrases.get(both[1]);
        Matcher title=Pattern.compile("(?i)^([a-z0-9_.+ -]+) (web ui|web interface|command-line tool)$").matcher(raw);
        if(title.matches())return title.group(1)+" "+phrases.get(title.group(2).toLowerCase(Locale.ROOT));
        Matcher impl=Pattern.compile("(?i)^(?:all )?algorithms implemented in ([a-z0-9.+#-]+)[.!]?$").matcher(raw);
        if(impl.matches())return "用 "+impl.group(1)+" 实现的各类算法";
        Matcher range=Pattern.compile("(?i)^(?:RE|reverse engineer) .+ from (.+?) (?:down )?to (.+?)[.!]?$").matcher(raw);
        if(range.matches()){
            String from=phrases.get(range.group(1).toLowerCase(Locale.ROOT)),to=phrases.get(range.group(2).toLowerCase(Locale.ROOT));
            if(from!=null && to!=null)return "支持从"+from+"到"+to+"的逆向分析";
        }
        return "";
    }

    static String local(String sentence){
        String text=sentence.replaceAll("(?i)\\s*(?:discord|twitter|website|homepage|docs|demo|github)\\s*[:：]\\s*$","").trim();
        if(text.isEmpty())return " ";
        StringBuilder result=new StringBuilder();
        for(String part:text.split(",\\s+")){
            String translated=shortForm(part);
            if(translated.isEmpty())return "";
            if(result.length()>0)result.append('，');
            result.append(translated);
        }
        return result.append('。').toString();
    }

    static String improve(String result){
        return result.replace("特工","智能体").replace("代理技能","智能体技能").replace("代理工作流程","智能体工作流")
                .replace("开放源码","开源").replace("机学习","机器学习").replace("机机器学习","机器学习")
                .replace("指令线路","命令行").replace("命令线","命令行").replace("音频/视频","音视频")
                .replace("节点和浏览器","Node.js 和浏览器").replace("多式联运模式","多模态模型")
                .replace("推断和培训","推理和训练").replace("部署在云层","部署在云端")
                .replace("全页面插件","全屏滚动插件").replace("快速和简单创建完整屏幕页面","可快速创建全屏页面")
                .replace("指令行工具","命令行工具").replace("推论和培训","推理和训练")
                .replace("网页刮取","网页采集").replace("网络刮取","网页采集")
                .replace("皮顿","Python").replace("库伯涅茨","Kubernetes")
                .replaceAll("(?<=\\p{IsHan})([a-zA-Z])"," $1").replaceAll("([a-zA-Z])(?=\\p{IsHan})","$1 ")
                .replaceAll("\\s+([。；：，、])","$1").trim();
    }
}
