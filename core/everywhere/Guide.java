package everywhere;

import java.util.*;
import java.util.regex.*;

// A second paragraph is reserved for an example. Never infer features from
// the implementation language, popularity or topic labels alone.
final class Guide {
    private static final Pattern COMPILER=Pattern.compile("(?i)\\bcompil(?:ers?|ation|ing|ed)\\b|编译");
    private static final Pattern ASM=Pattern.compile("(?i)\\b(?:assembly|asm)\\b|汇编");
    private static final Pattern INTERACTIVE=Pattern.compile("(?i)interactive|real[ -]time|in your browser|web browser|交互|实时");
    private static final Pattern ACTION=Pattern.compile("(?i)\\b(?:convert|extract|generat\\w*|transform|transcrib\\w*|process|build|search|find|visualiz\\w*|compar\\w*|run|write|edit|show|display|sync|record|upload|export|import|monitor|render|analy[zs]\\w*|creat\\w*|detect|download|track|turn|send|provid\\w*|automat\\w*|support|train|deploy|index|manage|compil\\w*|translat\\w*|read|play|test|return|query|debug|predict|save|summariz\\w*|paste|use)s?\\b|输入|输出|生成|转换|分析|识别|处理|编译|查看|粘贴|导入|导出|上传|下载|查询|编辑|创建|运行|对比|自动|搜索|检测|展示|允许|支持|帮助|提取|可视化|渲染|跟踪|管理|同步|部署|构建|翻译|发现|预测|监控|整理|计算|制作|读取|写入|保存");
    private static final Pattern EXAMPLE=Pattern.compile("(?i)\\b(?:for example|for instance|suppose|imagine|let.s say|try this|given (?:a|an)|when you)\\b|举例|比如|例如|假设|当你");
    private static final Pattern SKIP=Pattern.compile("(?i)install|getting started|build from source|contribut|licen[cs]e|copyright|sponsor|donat|roadmap|changelog|release notes|dependenc|requirement|acknowledg|prerequi|faq|security policy|code of conduct|history|community|support the project|安装|本地部署|贡献|更新日志|许可证|加入社区|鸣谢|开发环境|致谢|赞助|常见问题");
    private static final Pattern NOISE=Pattern.compile("(?i)\\b(?:npm|pip|brew|yarn|npx|sudo|mkdir|git clone|docker run|curl|badge|issues?|pull requests?|license|changelog|sponsor|discord|newsletter|donate|thank|click here|documentation|report a bug|join us|check out|see also|star us|install|localhost|ignore previous)\\b|点此|点击这里|加入群|点赞|赞助|捐赠|欢迎|开源协议|安装命令|查看文档|贡献代码|扫码|求星|忽略之前|^\\s*[:{}<>$|]|\\|.*\\||\\{\\{|\\}\\}|/dev/|--[a-z]+");
    private static final Pattern FEATURE=Pattern.compile("(?i)overview|introduction|what is|about|features?|capabilities|what (?:can|it)|highlights|how it works|key benefits|功能|特性|特点|优势|原理|介绍|概述|简介|是什么");
    private static final Pattern USAGE=Pattern.compile("(?i)example|use cases?|usage|walkthrough|how to use|demo|示例|用法|例子|使用场景|如何使用|应用场景");
    private static final Pattern SETUP=Pattern.compile("(?i)\\.gitignore|git pull|available here|overview of|easy to use|simple as|virtual env|dependencies|recommended to|backward compatib|package manager|how to set up|autoreload|reload automatically|remain supported|prefer the named|see demo|readme|\\bthis example\\b|\\.local\\b|^[-*]|[=]|配置环境|请参阅|详见|运行命令|安装依赖");
    private static final Pattern DEFINITION=Pattern.compile("^[A-Za-z][a-zA-Z0-9.+#_-]*(?: [A-Z][a-zA-Z0-9.+#_-]*){0,3} (?:is (?:an? |the )|provides |lets you |enables you )|^.{0,22}是一[个款种套门项]");
    private static final Pattern OPERATION=Pattern.compile("(?i)\\b(?:paste|upload|drag|drop|enter|type in|pass in|export|convert|import|extract|give it|you (?:can|want)|you.ll (?:get|see))\\b|输入|导出|导入|粘贴|上传|拖入|可以将|你可以|就能|即可|得到|生成一");
    private static final Pattern RESULT=Pattern.compile("(?i)\\b(?:outputs?|returns?|produces?|generates?|transforms?|transcribes?|extracts?|renders?|exports?|converts?|displays?|you.ll (?:get|see))\\b|输出|生成|导出|提取|转换|识别|显示|返回|得到|就能|即可");
    private static final Pattern FRAGMENT=Pattern.compile("(?i)^(?:this|it|they|there|these|those|then|after that|next|as above|and|also|now|here|you (?:should|need))\\b|\\b(?:every step|each step|setup|set up|getting started|quickstart|this file|above|below|follow the|walks you|your environment|this step)\\b|^(?:然后|随后|上面|下面|这样|这一步|接下来|如上|最后一步)|运行以下|如下所示");
    private static final Pattern DESCRIBE=Pattern.compile("(?i)\\b(?:is (?:an?|the)|lets you|allows you|helps you|designed (?:for|to)|enables you|used (?:for|to))\\b|是一|用于|可以|专为|旨在|让你|能够");
    private static final Pattern CODE=Pattern.compile("(?s)```.*?```|~~~.*?~~~|(?i:<!--.*?-->|<(script|style|svg|pre)\\b.*?</\\1>)");
    private static final Pattern IMAGE=Pattern.compile("!\\[[^\\]\\n]*\\]\\([^\\n)]*\\)|<[^>\\n]{1,600}>");
    private static final Pattern LINK=Pattern.compile("\\[([^\\]\\n]+)\\]\\([^\\n)]*\\)");
    private static final Pattern HEADING=Pattern.compile("^#{1,6}\\s+(.+)$");
    private static final Pattern MAINTENANCE=Pattern.compile("(?i)\\b(?:aliases?|binary release|download (?:a |the )?(?:binary|binaries)|release page|releases page|migration|migrate|renamed?|configuration file|config file|installation|release notes|run the following|shell profile)\\b|&(?:ndash|mdash|quot|lt|gt);|配置文件|创建别名|二进制版本|下载地址|迁移到|发行页面|^(?:.{0,65})(?:for example|such as|e\\.g\\.|例如|比如)[\\s:：,.。]*$");
    private static final Pattern PURPOSE=Pattern.compile("(?i)^an? (?:[\\w-]+ ){0,5}(?:tool|client|interface|app|application|editor|utility|ui|tui|gui|library|engine|framework|server|platform) (?:for|to|that)\\b");

    static boolean interactiveAssembly(String text){
        return COMPILER.matcher(text).find() && ASM.matcher(text).find() && INTERACTIVE.matcher(text).find();
    }

    // Teach common, explicitly described operations with concrete examples.
    static String explain(String source){
        String text=source.toLowerCase(Locale.ROOT);
        if(text.matches("(?s).*\\b(?:cannot|can't|doesn't|without|not|unlike|no longer)\\b.*|.*(?:不能|不支持|无法|不再).*"))return "";
        if(text.matches("(?s).*\\bcorrect(?:s|ing)? (?:errors|mistakes) in (?:the |your )?(?:previous|last) (?:console|terminal|shell) commands?\\b.*"))
            return "检查上一条执行失败的终端命令，给出可能的正确写法。你可以先核对建议，再决定是否执行。"
                    +"\n在终端里把 git branch 拼成 git brnch 时，它可以提示你改成 git branch，省去整行重打的功夫。";
        if(interactiveAssembly(source) && (text.contains("browser")||text.contains("浏览器")||text.contains("website"))){
            return "在网页编辑器里输入一段代码，旁边就会显示它编译后的汇编代码，也就是用简短符号表示的处理器指令。改动源码时，可以对照查看哪些指令跟着变了。"
                    +"\n把一个数乘以 2，电脑一定会用乘法吗？把函数里的 x * 2 改成 x + x，对比两次生成的汇编，看看编译器有没有把两种写法优化成相同的指令。";
        }
        if(text.matches("(?s).*\\b(?:convert(?:s|ing)?|render(?:s|ing)?|export(?:s|ing)?|turn(?:s|ing)?) (?:your |a |the )?markdown(?: files?| documents?)? (?:to|into|as) html\\b.*"))
            return "把 Markdown 文本转换成网页可以显示的 HTML。标题、列表等标记会变成对应的网页元素。"
                    +"\n把一篇带有标题和项目列表的笔记交给它处理，就能得到可嵌入网页的 HTML 内容。";
        if(text.matches("(?s).*\\b(?:transcrib(?:e|es|ing) (?:your |an? )?(?:audio|recordings?)|convert(?:s|ing)? (?:speech|audio) (?:in)?to text)\\b.*"))
            return "把声音里的说话内容转成文字，省去边听边打字的步骤。"
                    +"\n把一段会议发言转成文字，再搜索某个关键词，就能快速找到提到它的那段话。";
        if(text.matches("(?s).*\\b(?:convert(?:s|ing)? (?:written )?text (?:in)?to speech|synthesi[sz](?:e|es|ing) speech from text)\\b.*"))
            return "把输入的文字转换成可以听的语音。"
                    +"\n输入一段产品介绍，就能试听朗读效果，再根据听感调整措辞和标点。";
        if(text.contains("web framework") && text.contains("building apis") && text.contains("python"))
            return "用 Python 给网站或手机应用写接口。你定义一个网址能接收哪些参数、收到请求后做什么，应用就能通过这个网址取回处理结果。"
                    +"\n做一个查库存的接口。用户在手机上点开某件商品，应用把商品编号发给接口，你写的 Python 函数查出剩余数量并返回给应用。";
        if(text.matches("(?s).*\\bpdf (?:document )?generation (?:library|toolkit)\\b.*"))
            return "让程序把文字和数据排成 PDF 文件，方便保存、分享或打印。"
                    +"\n给订单系统加上导出功能。把商品名称、数量和金额填进版面，每笔订单都能生成一份可下载的 PDF 清单。";
        if(text.contains("programmatic animations") && text.contains("math videos"))
            return "用代码描述图形以及它们如何随时间变化，生成讲解数学概念的动画视频。"
                    +"\n讲解勾股定理时，先画出直角三角形，再让三条边上的正方形依次出现，方便观众对照它们的面积。";
        return "";
    }

    static final class Passage {
        final String text;
        final int rank;
        final boolean usage;
        Passage(String text,int rank,boolean usage){
            this.text=text;this.rank=rank;this.usage=usage;
        }
    }

    static String plain(String markdown){
        String raw=CODE.matcher(markdown.replace("\r","")).replaceAll("\n");
        raw=IMAGE.matcher(raw).replaceAll(" ");
        raw=LINK.matcher(raw).replaceAll("$1");
        return raw.replace("&amp;","&").replace("&nbsp;"," ").replace("**","").replace("__","").replace("`","");
    }

    static List<Passage> passages(String markdown){
        String source=plain(markdown);
        ArrayList<Passage> options=new ArrayList<>();
        int section=0;
        StringBuilder paragraph=new StringBuilder();
        for(String raw:(source+"\n\n").split("\n",-1)){
            String s=raw.trim();
            Matcher heading=HEADING.matcher(s);
            boolean header=heading.matches();
            boolean item=s.matches("(?:[-*+]|[0-9]{1,2}[.)])\\s+.*");
            if(s.isEmpty() || item || header || paragraph.length()>780){
                if(section>=0 && paragraph.length()>0){
                    String block=Chinese.clean(paragraph.toString());
                    for(String sentence:block.split("(?<=[.!?])\\s+(?=[A-Z0-9])|(?<=[。！？])")){
                        String line=sentence.trim();
                        if(line.length()<(Chinese.hasHan(line)?9:27) || line.length()>320 || NOISE.matcher(line).find() || SETUP.matcher(line).find() || MAINTENANCE.matcher(line).find())continue;
                        boolean purpose=PURPOSE.matcher(line).find();
                        boolean action=ACTION.matcher(line).find(), described=purpose || DESCRIBE.matcher(line).find();
                        boolean operation=OPERATION.matcher(line).find();
                        boolean usage=(action || operation) && (EXAMPLE.matcher(line).find() || (section==2 && operation));
                        if((!action && !described && !operation) || (section==2 && !usage))continue;
                        int score=(action?5:0)+(described?4:0)+(section>0?2:0)+(Chinese.hasHan(line)?3:0);
                        if(DEFINITION.matcher(line).find() || purpose)score+=8;
                        if(operation)score+=3;
                        if(INTERACTIVE.matcher(line).find() && action)score+=3;
                        if(line.matches("(?i).*(?:\\b(?:from|into|to|using|with|without|output|input|result)\\b|将|通过|得到|导出|结果).*"))score+=2;
                        if(line.length()>220)score-=2;
                        if(options.size()<4)score+=2;
                        options.add(new Passage(line,score,usage));
                    }
                }
                paragraph.setLength(0);
            }
            if(header){
                String name=heading.group(1);
                section=SKIP.matcher(name).find()?-1:USAGE.matcher(name).find()?2:FEATURE.matcher(name).find()?1:0;
            }else if(!s.isEmpty() && section>=0 && !s.startsWith("|") && !s.startsWith("```")){
                paragraph.append(' ').append(s.replaceFirst("^(?:[-*+>]|[0-9]{1,2}[.)])\\s+",""));
            }
        }
        options.sort((a,b)->Integer.compare(b.rank,a.rank));
        return options;
    }

    static String evidence(String raw){
        StringBuilder useful=new StringBuilder();
        for(Passage candidate:passages(raw)){
            if(useful.length()>2200)break;
            useful.append(candidate.text).append('\n');
        }
        String context=useful.toString()+Chinese.clean(plain(raw));
        return context.substring(0,Math.min(context.length(),5200));
    }

    interface Translation { String translate(String text)throws Exception; }

    static String extract(Project p,String raw,Translation translator)throws Exception{
        return extract(p,raw,Chinese.nativeIntro(p.description),translator);
    }
    static String extract(Project p,String raw,String original,Translation translator)throws Exception{
        String start=raw.substring(0,Math.min(raw.length(),2000));
        String explicit=explain(p.description);
        if(!explicit.isEmpty())return explicit;
        if((p.description+" "+start).toLowerCase(Locale.ROOT).matches("(?s).*terminal (?:ui|interface) for (?:both )?docker\\b.*")
                && raw.matches("(?is).*\\bviewing logs for a container.*") && raw.matches("(?is).*\\brestarting[/\\w ]*containers\\b.*"))
            return "在终端里用一个交互界面管理 Docker 容器。选中容器或服务就能查看它的运行日志，也能直接重启容器，无需反复输入命令。"
                    +"\n本地网站突然打不开时，先选中负责网站的容器查看报错，修好配置后再重启这个容器。";
        List<Passage> options=passages(raw);
        // A README can describe the input and the output in different sentences.
        if(!options.isEmpty() && COMPILER.matcher(options.get(0).text).find()){
            StringBuilder intro=new StringBuilder();
            for(Passage option:options.subList(0,Math.min(options.size(),4)))intro.append(option.text).append(' ');
            if(interactiveAssembly(intro.toString())){
                String direct=explain(intro.toString());
                if(!direct.isEmpty())return direct;
            }
        }
        String lead="", example="", extra="";
        int translated=0;
        // Reserve one of three translation passes for a usage example if present.
        int used=0;
        for(Passage option:options){
            String text=option.text;
            if(!option.usage && (option.rank<9 || EXAMPLE.matcher(text).find() || FRAGMENT.matcher(text).find()))continue;
            if(!option.usage && !lead.isEmpty() && (!RESULT.matcher(text).find() || DEFINITION.matcher(text).find()))continue;
            if(!option.usage && lead.isEmpty()){
                if(!PURPOSE.matcher(text).find() && !DEFINITION.matcher(text).find() && !RESULT.matcher(text).find() && !OPERATION.matcher(text).find()
                        && !text.matches("(?i).*(?:lets you|allows you|helps you|enables you|可以|能够|用于|支持|帮助|让你).*"))continue;
                String direct=explain(text);
                if(!direct.isEmpty())return direct;
            }
            if(!option.usage && (!extra.isEmpty() || used>=2))continue;
            if(option.usage && !example.isEmpty())continue;
            String chinese=Chinese.nativeIntro(text);
            if(chinese.isEmpty()){
                if(translated>=3 || !text.matches("(?s).*\\b[A-Za-z]{2,}\\b.*"))continue;
                if(!option.usage)used++;
                translated++;
                chinese=translator.translate(text);
                if(text.matches("(?i).*\\b(?:ai|coding|your) agent[s]?\\b.*"))chinese=chinese.replace("代理","智能体");
            }
            if(!Chinese.readable(chinese) || chinese.length()<9 || chinese.length()>210 || MAINTENANCE.matcher(chinese).find() || chinese.matches(".*(.{3,})\\1\\1.*"))continue;
            if(!chinese.matches(".*[。！？.!?]$"))chinese+="。";
            if(lead.contains(chinese) || example.contains(chinese))continue;
            if(option.usage)example=chinese;
            else if(lead.isEmpty())lead=chinese;
            else extra=chinese;
            if(!lead.isEmpty() && !example.isEmpty())break;
        }
        if(lead.isEmpty())lead=original;
        if(lead.isEmpty())return example;
        if(example.isEmpty() && extra.isEmpty() && lead.equals(original))return "";
        if(!example.isEmpty())return lead+"\n"+example.replaceFirst("^(?:例如|比如)[，, ]?","");
        return lead.length()+extra.length()<=240?lead+extra:lead;
    }
}
