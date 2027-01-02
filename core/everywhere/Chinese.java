package everywhere;

import java.util.*;
import java.util.regex.*;

final class Chinese {
    private static final Map<String,String> WORDS = new LinkedHashMap<>();
    private static final Pattern HAN = Pattern.compile("[\\u3400-\\u9fff]");
    private static final Pattern LATIN = Pattern.compile("[A-Za-z][A-Za-z0-9.+#_-]*");
    private static final Pattern OTHER_SCRIPT = Pattern.compile("[\\u3040-\\u30ff\\uac00-\\ud7af\\u0400-\\u052f\\u0600-\\u06ff]");
    private static final Pattern LINK = Pattern.compile("(?i)https?://[^\\s，。！）]+|:[a-z0-9_+-]{2,}:");
    static {
        put("chinese=中文 english=英语 news=资讯 agent-skills=智能体技能 skills=技能 subtitles=字幕 offline=离线使用");
        put("vector-database=向量数据库 browser-extension=浏览器扩展 design-system=设计系统 microservices=微服务 serverless=无服务器计算 caching=缓存 github-actions=GitHub·Actions debugging=调试 monitoring=监控 logging=日志 ci-cd=持续集成与交付 terminal=终端 big-data=大数据 android-app=安卓应用 cross-platform=跨平台 image-processing=图像处理 video-editing=视频剪辑 3d-printing=3D·打印 workflows=工作流 note-taking=笔记 knowledge-management=知识管理 file-sharing=文件分享 personal-finance=个人理财 email=邮件 calendar=日历 graphics=图形学 rendering=渲染 icons=图标 pixel-art=像素画 physics=物理 embedded=嵌入式 raspberry-pi=树莓派 robotics=机器人 iot=物联网 networking=网络 privacy=隐私 encryption=加密 home-automation=智能家居 mathematics=数学 scientific-computing=科学计算 astronomy=天文学 physics-simulation=物理仿真 finance=金融 object-detection=目标检测 spring-boot=Spring·Boot unreal-engine=虚幻引擎");
        for(String word:"Ollama Llama ONNX Dart Lua R Julia Elixir Zig Angular TailwindCSS GraphQL SQLite Elasticsearch Pandas Tauri Qt Godot 3D VR Arduino ESP32".split(" "))WORDS.put(word.toLowerCase(Locale.ROOT),word);
        put("ai=人工智能 developer-tools=开发工具 machine-learning=机器学习 web=网页开发 llm=大语言模型 open-source=开源 game-development=游戏开发 self-hosted=自行部署 c-plus-plus=C++ data-science=数据科学 cli=命令行 automation=自动化 design=设计 database=数据库 deep-learning=深度学习 productivity=效率工具 hardware=硬件");
        put("algorithm=算法 algorithms=算法 algos=算法 algorithm-competitions=算法竞赛 algorithms-implemented=算法实现 sorting-algorithms=排序算法 sorts=排序 searches=搜索 data-structures=数据结构 computer-science=计算机科学 practice=练习 learn=学习 learning=学习 interview=面试 education=教育 tutorial=教程 tutorials=教程 books=书籍 beginner-project=入门项目 project=项目 projects=项目 programming=编程 coding=编程 development=开发 engineering=工程 framework=框架 components=组件 tools=工具 tool=工具 library=程序库 awesome=精选 awesome-list=精选清单 free=免费 community-driven=社区驱动");
        put("agents=智能体 agent=智能体 ai-agent=智能体 ai-agents=智能体 agentic-ai=智能体 agentic-framework=智能体框架 agent-skills=智能体技能 agentic-skills=智能体技能 agentic-workflow=智能体工作流 agent-infrastructure=智能体基础设施 ai-agent-skills=智能体技能 ai-art=智能绘画 ai-coding=智能编程 ai-search=智能搜索 ai-tools=人工智能工具 ai-workflows=智能工作流 ai-video-generator=智能视频生成 assistant=助手 skills=技能 skill-library=技能库 multiagent=多智能体 workflow=工作流 workflow-automation=工作流自动化 brainstorming=头脑风暴 context-engineering=上下文工程 llms=大语言模型 llm-tools=大模型工具 genai=生成式人工智能 generative-ai=生成式人工智能 nlp=自然语言处理 natural-language-processing=自然语言处理 ml=机器学习 neural-network=神经网络 deep-neural-networks=深度神经网络 pretrained-models=预训练模型 model-hub=模型中心 computer-vision=计算机视觉 knowledge-graph=知识图谱 system-prompts=系统提示词 prompts=提示词 prompt-engineering=提示词工程 low-code=低代码 no-code=无代码");
        put("audio=音频 video=视频 image=图像 images=图像 animation=动画 video-automation=视频自动化 video-workflow=视频工作流 short-video=短视频 audiobook=有声书 dubbing=配音 subtitles=字幕 downloader=下载工具 content-creation=内容创作 voice-cloning=声音克隆 voice-generation=语音生成 speech-recognition=语音识别 speech-to-text=语音转文字 text-to-speech=文字转语音 transcription=转写 image-generation=图像生成 diffusion=扩散模型 text2image=文生图 txt2img=文生图 image2image=图生图 img2img=图生图 upscaling=超分辨率 music=音乐 streaming=流式传输 translate=翻译 translation=翻译 explanatory-math-videos=数学讲解视频");
        put("security=安全 cybersecurity=网络安全 infosec=信息安全 authorization=授权 access-control=访问控制 permissions=权限 permission=权限 least-privilege=最小权限 authentication=身份验证 code-analysis=代码分析 code-search=代码搜索 system-design=系统设计 spec=规范 spec-driven=规范驱动开发 data=数据 data-analysis=数据分析 data-visualization=数据可视化 data-apps=数据应用 data-extraction=数据提取 data-generator=数据生成 dashboards=数据看板 business-intelligence=商业智能 distributed=分布式 local-first=本地优先 cloud-native=云原生 async=异步 testing=测试 mock=模拟数据 server=服务器 client=客户端 frontend=前端 backend=后端 fullstack=全栈 enterprise=企业版 personal=个人项目");
        put("browser=浏览器 browser-automation=浏览器自动化 browser-agent=浏览器智能体 headless-browser=无头浏览器 remote-browser=远程浏览器 cloud-browser=云端浏览器 browser-infrastructure=浏览器基础设施 web-apps=网页应用 web-automation=网页自动化 webdevelopment=网站开发 web-search=网页搜索 web-data=网页数据 crawler=爬虫 crawling=网页抓取 scraper=网页采集 scraping=网页采集 web-scraper=网页采集 web-crawler=网页爬虫 web-scraping=网页采集 webscraping=网页采集 selectors=选择器 search=搜索 visualization=可视化 documentation=文档 docs=文档 desktop=桌面应用 mobile=移动应用 plugin=插件 plugins=插件 extension=扩展 game=游戏 games=游戏 chat=聊天 chatbot=聊天机器人");
        put("cpp=C++ c-sharp=C# golang=Go nodejs=Node.js nextjs=Next.js react-native=React·Native python3=Python3 stable-diffusion=Stable·Diffusion claude-code=Claude·Code deepseek=DeepSeek openai=OpenAI pytorch=PyTorch tensorflow=TensorFlow");
        for (String s:("Python Rust TypeScript Android React Go Java Linux Flutter iOS Vue Docker Kotlin API Swift JavaScript C CSS HTML SQL PHP Ruby Haskell Scala CMake Markdown Unity JSON YAML XML LLM GitHub Git GitLab MCP RAG CUDA WebGL PDF Node.js npm Bash Shell Redis MySQL PostgreSQL MongoDB AI HTTP HTTPS REST UI GUI SDK RPC Kubernetes DevOps AWS Azure macOS Windows PyTorch Transformers Django Flask FastAPI Svelte Laravel Rust JavaFX CLI OpenCV VSCode C++ C# .NET WebSocket WebSockets GPT ChatGPT Claude Gemini Codex OpenClaw Cursor LangChain ComfyUI HuggingFace Vim Neovim OpenAPI Electron Figma FFmpeg Streamlit Vite Chrome Firefox JWT OAuth GPU CPU NLP SSH VPN CDN TCP UDP IP URL TTS SSE XML CSV SQL JSON UTF-8 MP4 ZIP iPadOS SwiftUI TensorFlow Discord YouTube Reddit Linux ReactJS WebAssembly").split(" ")) {
            WORDS.putIfAbsent(s.toLowerCase(Locale.ROOT),s);
        }
    }

    private static void put(String entries){
        for(String pair:entries.split(" ")){
            String[] parts=pair.split("=");
            WORDS.put(parts[0],parts[1].replace('·',' '));
        }
    }

    static boolean known(String slug){return WORDS.containsKey(slug);}
    static String topic(String slug) { return WORDS.getOrDefault(slug,slug); }
    static String slug(String input) {
        String s=input.trim().replaceFirst("^#","").toLowerCase(Locale.ROOT);
        for(Map.Entry<String,String> e:WORDS.entrySet())if(e.getValue().equalsIgnoreCase(s))return e.getKey();
        return s.replaceAll("\\s+","-");
    }
    static String labels(Collection<String> topics) {
        LinkedHashSet<String> result=new LinkedHashSet<>();
        for(String s:topics)result.add(topic(s));
        return String.join("  ·  ",result);
    }
    static String clean(String raw) {
        return LINK.matcher(raw).replaceAll(" ").replaceAll("\\s+"," ").trim();
    }
    static boolean hasHan(String s){return HAN.matcher(s).find();}
    // Project and framework names can be embedded in Chinese sentences. Reject foreign prose
    // even when mixed into an otherwise Chinese response or restored from an earlier version.
    static boolean readable(String s){
        if(s==null || s.isEmpty() || !hasHan(s) || OTHER_SCRIPT.matcher(s).find())return false;
        Matcher m=LATIN.matcher(s);
        int prev=-1, run=0;
        while(m.find()){
            String word=m.group();
            if (word.matches("(?i)the|a|an|this|that|is|are|with|for|using|and|from|to|of|you|your|in|on|can|by|has|it|build|supports|based|simple|easy|use|open-source|library|application|framework|project|tool|development|free|available|please|allows|provides"))return false;
            if(prev<0 || !s.substring(prev,m.start()).trim().isEmpty())run=0;
            if(++run>=4)return false;
            prev=m.end();
        }
        return true;
    }
    static String nativeIntro(String raw){
        String s=clean(raw);
        if(readable(s))return s;
        if(!hasHan(s))return "";
        StringBuilder zh=new StringBuilder();
        for(String clause:s.split("(?<=[。！？])|\\s*[|｜]\\s*")){
            if(readable(clause))zh.append(clause.trim());
        }
        return zh.toString();
    }
    static String facts(Project p){
        List<String> topics=new ArrayList<>();
        for(String slug:p.topics) {
            String label=topic(slug);
            if(hasHan(label) && !topics.contains(label))topics.add(label);
            if(topics.size()>=3)break;
        }
        String language=p.language.isEmpty()?"":"主要使用 "+p.language+" 开发。";
        String summary=topics.isEmpty()?"":"相关方向包括"+String.join("、",topics)+"。";
        return language+summary+"项目采用 "+p.license+" 许可证。";
    }
}
