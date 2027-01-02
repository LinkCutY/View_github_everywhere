package everywhere;

import java.util.*;

final class Topics {
    static final Map<String,List<String>> GROUPS=new LinkedHashMap<>();
    static final Set<String> ALL=new LinkedHashSet<>();
    static {
        group("人工智能","ai machine-learning deep-learning llm ai-agents generative-ai ai-coding chatbot rag mcp computer-vision nlp neural-network prompt-engineering knowledge-graph speech-recognition text-to-speech ai-search ai-tools multiagent");
        group("模型与推理","pytorch tensorflow transformers huggingface langchain openai deepseek claude gemini openclaw chatgpt cuda gpu ollama llama.cpp llama onnx vector-database model-hub");
        group("编程语言","python java javascript typescript rust go c c-plus-plus c-sharp kotlin swift php ruby scala dart haskell lua shell sql r julia elixir zig");
        group("网站与前端","web frontend react vue svelte nextjs angular vite css html webassembly browser browser-extension ui components design-system tailwindcss webgl");
        group("后端与服务","backend fullstack api graphql websocket oauth authentication nodejs django flask fastapi laravel spring-boot microservices distributed serverless caching");
        group("开发与运维","developer-tools cli devops git github github-actions docker kubernetes cloud-native testing debugging monitoring logging automation ci-cd linux self-hosted terminal vscode neovim");
        group("数据与存储","database postgresql mysql sqlite mongodb redis data-science data-analysis data-visualization data-extraction big-data dashboards search elasticsearch pandas web-scraping crawler");
        group("移动与桌面","android ios mobile desktop flutter react-native swiftui electron tauri windows macos android-app cross-platform qt");
        group("图像与影音","image-generation stable-diffusion comfyui image-processing opencv animation video audio ffmpeg music streaming subtitles transcription speech-to-text image video-editing 3d-printing");
        group("效率与生活","productivity workflows markdown note-taking knowledge-management pdf file-sharing personal-finance translation email calendar chat local-first no-code low-code documentation downloader");
        group("游戏与设计","game-development game unity godot unreal-engine graphics rendering 3d vr design figma icons pixel-art physics");
        group("硬件与网络","hardware embedded arduino esp32 raspberry-pi robotics iot networking vpn ssh http security privacy encryption home-automation");
        group("学习与科学","education awesome-list tutorials computer-science algorithms data-structures interview books beginner-project mathematics scientific-computing astronomy physics-simulation finance open-source");
    }
    private static void group(String name,String raw){
        List<String> items=new ArrayList<>();
        for(String t:raw.split(" "))if(valid(t) && ALL.add(t))items.add(t);
        GROUPS.put(name,items);
    }
    static boolean valid(String slug){
        return slug!=null && slug.matches("[a-z0-9][a-z0-9-]{0,49}");
    }
    static List<String> local(String input){
        String s=Chinese.slug(input);
        Set<String> found=new LinkedHashSet<>();
        if(valid(s))found.add(s);
        String text=input.toLowerCase(Locale.ROOT);
        for(String t:ALL){
            String label=Chinese.topic(t).toLowerCase(Locale.ROOT);
            if(t.contains(s) || label.contains(text) || (label.length()>1 && text.contains(label)) ||
                    (t.length()>2 && text.contains(t)))found.add(t);
        }
        String[][] groups={{"图片|绘画|画图|生图|图像","image-generation stable-diffusion comfyui image-processing"},
                {"视频|剪辑|配音","video video-editing ffmpeg subtitles"},
                {"聊天|大模型|智能|机器人","chatbot llm ai-agents rag"},
                {"工具|效率|办公|笔记","productivity automation note-taking markdown"},
                {"爬取|爬虫|抓取","web-scraping crawler browser-automation"},
                {"游戏|好玩","game-development godot unity game"},
                {"手机|安卓","android flutter mobile android-app"},
                {"数据|图表","data-analysis data-visualization data-science"},
                {"识别|视觉|检测","computer-vision opencv object-detection"}};
        for(String[] group:groups)if(text.matches(".*("+group[0]+").*"))Collections.addAll(found,group[1].split(" "));
        for(List<String> group:GROUPS.values())if(group.contains(s)){found.addAll(group);break;}
        return new ArrayList<>(found).subList(0,Math.min(found.size(),8));
    }
    static Map<String,Integer> counts(Collection<Project> projects){
        Map<String,Integer> values=new TreeMap<>();
        for(Project p:projects)for(String slug:new HashSet<>(p.topics))
            if(valid(slug))values.put(slug,values.getOrDefault(slug,0)+1);
        List<String> keys=new ArrayList<>(values.keySet());
        keys.sort((a,b)->Integer.compare(values.get(b),values.get(a)));
        Map<String,Integer> sorted=new LinkedHashMap<>();
        for(String t:keys)sorted.put(t,values.get(t));
        return sorted;
    }
}
