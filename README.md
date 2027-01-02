# GitHubEverywhere 2.0.0 · 开源项目发现

GitHubEverywhere 是一款中文桌面和安卓应用。它直接连接 GitHub，按兴趣标签和最近浏览过的项目推荐公开仓库。使用时不需要自建服务器。点击项目链接时才会调用系统关联的 GitHub 客户端或浏览器。

> 下文的多模型功能需要从当前源码构建。已发布的 2.0.0 安装包仅支持 DeepSeek。

## 安装

- Windows 64 位用户运行 [GitHubEverywhere-Setup-2.0.0.exe](https://github.com/LinkCutY/GitHubEverywhere/releases/download/v2.0.0/GitHubEverywhere-Setup-2.0.0.exe) 安装包，按向导安装到当前用户目录，不需要管理员权限，完成后可从开始菜单或桌面启动。包内已有 Java 运行环境，安装程序未进行商业代码签名。可在“设置 → 应用”或开始菜单中卸载，卸载不会删除收藏、历史和设置。
- Android 8.0 或更高版本请下载 [GitHubEverywhere-Android-2.0.0.apk](https://github.com/LinkCutY/GitHubEverywhere/releases/download/v2.0.0/GitHubEverywhere-Android-2.0.0.apk)。本版应用标识为 `io.github.linkcuty.everywhere`，版本号为 2.0.0，版本代码为 8。系统可能要求允许文件管理器安装应用。

**从 1.x 迁移**　两个平台的 2.0.0 都可以和旧版并存。请先保留旧版，打开旧版的“收藏 → 导出”，再到新版的“收藏 → 导入”选择同一份 Markdown，确认收藏数及标签。支持旧版导出文件内附的项目资料与中文摘要。历史、设置和密钥不会随文件迁移，DeepSeek 密钥需在新版设置中重新填写。

## 使用

推荐页按顺序排列项目卡片，卡片高度随中文介绍自动调整。向下滚动可以在任意位置停留和回看，接近列表末尾会自动追加下一批。点击详情、收藏或复制时，以所在卡片为准。键盘快捷键针对当前阅读的卡片，顶部数字显示它在本批中的位置。

| 操作 | Windows | Android |
| --- | --- | --- |
| 连续滚动 | 滚轮、鼠标拖动、↑ 或 ↓ | 上下拖动或快速滑动 |
| 滚动一屏 | 空格、Page Down 或 Page Up | 快速滑动后轻触停止 |
| 获取下一批 | 接近末尾自动加载，也可点“换一批”直接跳到新项目 | 接近末尾自动加载，也可点顶部刷新图标 |
| 搜索项目 | 点击搜索框或按 Ctrl+F | 点击顶部搜索框 |
| 按更新时间筛选 | 搜索框右侧的“更新时间” | 搜索框右侧的“更新时间” |
| 收藏导入、导出和词云 | “我的收藏”顶部 | “收藏”顶部 |
| 看完整介绍和精确计数 | 回车或点击封面、详情 | 点击封面或详情 |
| 收藏、取消收藏 | 按 S 或点击收藏按钮 | 点击收藏按钮 |
| 复制项目地址 | Ctrl+C 或复制按钮 | 点击两个重叠方框 |
| 修改兴趣 | 左侧“管理标签” | 顶部调节图标或设置里的“兴趣标签” |
| 返回 | Esc 或左上角返回 | 系统返回手势或左上角返回 |

默认选择 Python、人工智能、开发工具，可在兴趣标签里更改。可从 13 类共 225 个预选话题中选择，支持最多 30 个标签，可输入“机器学习”等常用中文标签，也可以输入 GitHub 话题名。清空后按浏览偏好和热门程度推荐。

每批目标为 20 个项目。推荐从多个星标区间取候选，单独查找 1～99 星的仓库。选择兴趣后，每批随机安排约 2～7 个兴趣外项目，出现位置随批次变化。排序限制历史和收藏权重，近期看过的同类主题、同一作者及连续出现的相近项目会降权。冷门项目也可以出现在首页。推荐排除已浏览、已收藏和已屏蔽的项目。候选不足或接口限流时数量和比例会变化。

## 发现更多项目

- **每日精选** 按设备本地日期加载，每天首次点开时结合所选话题、历史和收藏优选 10 个项目。优先选择没有在上一份精选和当前推荐列表出现的项目。结果会保存在本机，同一天再打开沿用原来的列表。更改标签、时间范围会重新选取，屏蔽会移除对应条目。若筛选后候选不足或 GitHub 限流，数量可能减少。
- **随机漫游** 在 1～84 颗星的仓库中随机选择星标区间和结果页，再打乱展示顺序。这个模式保留屏蔽和时间筛选，选项目时不参考兴趣、浏览历史和收藏。点“随机漫游”可重新抽取。
- **找相似** 在卡片封面右上角和项目详情页。GitHubEverywhere 提取仓库话题、名称和简介中的用途关键词，在 GitHub 查找相关仓库，再按功能重合度排序，排除原项目。点击返回可回到之前的列表。
- **推荐理由** 位于卡片左上角。有共同话题时展示相关收藏或浏览过的项目，也会标注兴趣推荐和探索新领域。
- **截图和 GIF** 自动从 README 提取，点图片可以放大。图像来自项目作者提供的文档，GitHubEverywhere 不会运行仓库中的代码。只读取支持的 GitHub 图片地址，限制为每张 8 MiB，优先选取演示图片，跳过徽章、小图标和超大画面。未找到合适图片时直接显示文字。默认预加载当前和后两张卡片的图片。
- **设置 → 外观与预览** 可选跟随系统、浅色、深色，切换后保存在本机。同一个面板可以关闭图片自动加载以节省流量。

## 搜索、筛选和屏蔽

搜索框支持关键词、完整仓库名（如 `compiler-explorer/compiler-explorer`）、仓库链接和 `#python` 等话题。常用中文话题会映射为 GitHub 话题名。普通搜索默认支持模糊匹配，结合常用标签、已加载的仓库名和本机收藏、历史处理缺字、近似拼写和相邻字母颠倒。例如 `pythno` 可匹配 `python`。未收录的仓库名不一定能自动纠正。精确仓库名和显式话题保持原意。结果按相关性排列为连续卡片，滑到底端继续加载。搜索允许找回看过和收藏过的项目。返回时恢复原来的推荐位置。

点 **AI 搜索** 可用中文描述需求，例如“我想在本地给视频自动生成字幕”。启用 AI 模型时，每次提交需求会调用一次接口生成检索词，再从 GitHub 获取真实项目并排序。继续翻页沿用这次的检索词。未启用模型或接口不可用时会提示改用本地关键词匹配。普通搜索的模糊匹配不调用 AI。所有列表仍遵循摘要设置，开启整批预生成会额外产生摘要用量。

“更新于”采用仓库最近推送时间，转换为设备本地时间。点击“更新时间”，可以选择近 7 天、近 30 天、近 90 天、近一年，或输入 `2026-01-01`、`2026-01-01 12:30`。快捷选项按选择当时计算起点，应用只保留严格晚于这个时间的项目。筛选同时作用于搜索和推荐，重启后保留。选择“不限时间”即可取消。[GitHub 的更新时间筛选说明](https://docs.github.com/en/search-github/searching-on-github/searching-for-repositories#search-by-when-a-repository-was-created-or-last-updated)

点击卡片上的“屏蔽”，该项目会从推荐及搜索中移除。收藏和历史中的条目会保留。可在“设置”中的“屏蔽管理”里恢复。

## 收藏与词云

- 在收藏顶部点“导出”，使用系统文件选择器保存 UTF-8 编码的 Markdown。导出范围为全部收藏，包含链接、已有的中文简介或摘要、星标、派生数量、时间和话题。文档注释内含离线恢复所需的项目资料，不含 API 密钥、屏蔽清单或浏览历史。
- 点“导入”选择不超过 16 MB 的 Markdown 文件，支持标准的 GitHub 仓库链接和裸网址。按仓库全名忽略大小写去重，不覆盖已有收藏。导入 GitHubEverywhere 导出的文件可以离线还原项目。普通链接会把对应的仓库名分批发给 GitHub 补充公开资料，文件正文不会发送。暂时缺少资料时会保留链接，可在收藏页点“补全资料”重试。
- “词云”按收藏项目统计每个 GitHub 话题，一项收藏的同一个标签只计一次。高频词字号更大。下面列出全部话题与数量，点词语或列表可筛选出对应的收藏，点“全部收藏”取消筛选。

## 自定义标签

在兴趣标签页点上方的输入栏，输入一句需求，例如“我想识别照片中的物体”。启用 AI 后，提交的兴趣文本会发送给默认模型，可能产生费用。联想还会使用 [GitHub 话题搜索](https://docs.github.com/en/rest/search/search#search-topics) 和本地词库。未启用模型或接口不可用时仍可使用本地匹配、公开搜索或手动输入。AI 建议的话题可能比较冷门，搜索不一定有结果。可在下拉列表选择多项，最后点“保存兴趣”。

## 看懂项目卡片

“能做什么”介绍项目接受哪些输入、完成什么操作以及用户得到的结果。有可靠用法时，下方的“举个例子”会展示一次具体操作。比如 Compiler Explorer 可以把源码和编译后的汇编指令并排显示，方便比较把 `x * 2` 改成 `x + x` 后指令有没有变化。

没填密钥也能看功能说明。GitHubEverywhere 会先识别简介中写明的常见用途，用内置中文说明配上示例。对其他项目，在卡片或详情页停留约 0.65 秒后，它会尝试联网读取该项目的公开 README，在本机筛选和翻译功能、使用场景及示例。显示“正在读文档”时可以继续滚动。生成的说明会缓存在本机，仓库更新后重新提取。

并非每份文档都能提供具体用法。没有可靠例子时，卡片会省略示例框。文档缺失、请求失败或内容不足时，仍显示已有的简介或项目信息。“简介译文”只代表作者简介的中文翻译。

## 中文显示和离线翻译

推荐页、项目详情、收藏和浏览历史都使用中文简介。英文简介由内置模型在本机翻译，已有中文的简介优先使用中文段落，翻译结果在本机缓存。无需填写密钥。首次翻译需要加载模型，安卓首次使用还需要约 120 MB 存储空间解包语言模型。发现新项目仍需要网络。

仓库名、作者名、链接、编程语言、许可证和部分技术术语保留原名。常用标签使用中文显示，搜索时仍使用 GitHub 话题标识。离线模型仅针对英译中，可能出现误译。若没有可用译文，应用只展示语言、主题和许可证等项目信息。点击 GitHub 链接可查看作者发布的原文。

## AI 模型与中文摘要

在 **设置 → AI 模型与摘要 → 管理模型** 添加配置。首次保存时会询问是否启用，以后可以编辑、删除或选为默认。默认模型负责中文摘要、讲具体点、AI 搜索和兴趣标签联想。停用 AI 后仍可浏览、收藏、使用本机翻译和文档提取。

| 服务 | 基础地址 | 配置方式 |
| --- | --- | --- |
| DeepSeek | 固定为 `https://api.deepseek.com` | 填写自己的 [API 密钥](https://platform.deepseek.com/api_keys)，默认沿用 2.0.0 的模型名，可从列表重选 |
| OpenAI 兼容 | 例如 `https://api.openai.com/v1` | 填写可信服务商提供的 HTTPS 地址和密钥，保留版本路径，省略 `/chat/completions`。需要支持 Chat Completions 和 JSON 内容 |
| Ollama | 默认 `http://127.0.0.1:11434` | 先启动 Ollama 并安装模型。点击“获取列表”或手填含版本标签的名称。基础地址不含 `/api` |

“获取列表”会请求所填地址，部分兼容服务仅支持手动填写模型。**测试连接会发送一次简短的对话请求，可能计费**，确认后才发送。测试结果包含用时及错误提示。测试和获取列表都不会改变正在使用的配置。

Ollama 只允许本机回环地址使用 HTTP，且不发送密钥。安卓上的 `127.0.0.1` 指手机自身。连接电脑或其他设备须使用受信任的 HTTPS 服务，密钥可选。请核对服务地址，修改地址后需重新填写密钥。密钥使用 Windows DPAPI 或 Android Keystore 和 AES-GCM 加密。在同一设备和应用数据目录中打开 2.0.0 的数据时，会自动迁移旧 DeepSeek 配置，保留收藏、阅读位置和已有摘要。

- **整批预生成**默认开启。加载、搜索、换批或追加时会为每批约 20 个项目安排摘要。启用模型或重启也会补齐当前批次缺少的摘要。未读项目也可能计费。上方的“摘要 8/20”表示当前批次已有 8 份摘要。
- **停留时生成**会在阅读约 0.65 秒后才请求当前项目。切换到该模式或手动换批时会撤下排队的自动任务。已发送的请求仍可能计费，费用以所选服务商为准。[DeepSeek 计费说明](https://api-docs.deepseek.com/zh-cn/quick_start/pricing/)
- 同时读取最多 4 份项目文档，优先处理当前卡片及后续项目。每个配置可设摘要并发数（1～5）及请求超时（5～300 秒）。本机 Ollama 默认并发 1，超时 120 秒。摘要包含中文简介、话题译名、功能和示例，资料不足时说明会较短。
- 已生成的摘要按仓库和最近推送时间缓存。切换模型后复用已有结果，详情页标明来源。点“讲具体点”并确认会将旧摘要和项目资料发给当前模型，可能再次计费。成功后替换原文，失败则保留。
- 密钥无效、无权限或余额不足时会暂停摘要队列。遇到 HTTP 429 会降低并发并稍后重试一次。超时或切换时已中断的请求可以手动重试。应用不会自动把请求转交给其他服务商。

GitHub 收到检索词、仓库名、时间筛选和文档、图片请求。AI 搜索或话题联想会将提交的需求发给默认模型。如果本地回退未提取出话题，输入的原文也会用于 GitHub 搜索。请勿输入密码、密钥等隐私内容。生成摘要时默认模型收到公开项目名称、语言、话题、原始简介和 README 节选。完整的本地浏览与收藏清单不作为提示词发送。项目发现使用 [GitHub 仓库搜索接口](https://docs.github.com/en/rest/search/search#search-repositories)。优先读取默认分支的 README.md，失败时使用 [README 接口](https://docs.github.com/en/rest/repos/contents#get-a-repository-readme)，仍不可用时根据简介生成。

收藏保存的是仓库信息和链接，不会下载源代码。两个客户端的收藏、历史、密钥和摘要各自独立。Windows 数据位于 %LOCALAPPDATA%\GitHubEverywhere\everywhere.json，Android 使用应用私有存储。清空浏览历史会保留收藏和兴趣标签。卸载安卓应用会删除其本地数据。

## GitHub 访问加速

可在设置里点“测速并导入”。确认后应用向系统 DNS 和阿里公共 DNS 查询 github.com、api.github.com、raw.githubusercontent.com 与 user-images.githubusercontent.com。只测试这些域名返回的公网 IPv4 地址。测速使用直接的 HTTPS 请求，经正常证书验证后按耗时择优。测速会直连候选地址，使用受管网络时请先确认允许直连。

- 默认只写入应用私有的 github.hosts。重新测速时整批替换，若没有可用地址则清除旧结果。有效期为 6 小时，连接失败会回到系统网络。点“清除应用地址”可立即停用。该功能不会改变 AI 模型的连接方式，也不能解除 GitHub 限流。
- Windows 另有可选的“写入系统 hosts”。它影响整台电脑，需要确认并接受系统管理员授权。写入前在系统 hosts 同目录留存备份，只更新由 GitHubEverywhere 标记的段落。已有手工记录冲突时停止写入。系统记录不会随应用内地址过期，请在网络变动或卸载前点击“撤销系统修改”。安卓无需 root，不修改系统文件。
- [GitHub 的 IP 地址会变化](https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/about-githubs-ip-addresses)。是否能加速取决于当前网络。能正常访问时建议继续使用默认网络。

## 从源码构建

在 Windows PowerShell 或 PowerShell 7 中进入源码根目录。使用包含 javac、jar、keytool、jpackage 的 64 位 JDK 25。安卓构建需要设置 ANDROID_HOME 并安装 Android 平台 36、Build Tools 36.0.0。已包含 Gson 2.11.0 和对应的 Apache 2.0 许可证。

源码包含 [Helsinki-NLP 的英译中模型](https://huggingface.co/Helsinki-NLP/opus-mt-en-zh) 和 [Xenova 的量化文件](https://huggingface.co/Xenova/opus-mt-en-zh)，用 [ONNX Runtime 1.22.0](https://github.com/microsoft/onnxruntime/tree/v1.22.0) 执行本地推理。许可说明见 lib/translation。DeepSeek 响应按[结构化输出](https://api-docs.deepseek.com/zh-cn/guides/json_mode/)解析。

```powershell
.\build.ps1 -Target Test
.\build.ps1 -Target Windows
.\build.ps1 -Target Android
.\build.ps1 -Target All
```

构建输出在 dist 目录。若旧客户端还在运行，构建脚本会另存到带版本号的目录。打开新版前请关闭旧版。首次构建 APK 时在 .signing 下生成签名文件和随机密码，请私下备份整个目录。发布覆盖更新时需要同一签名。源码压缩包不含签名私钥。

Windows 安装包由 NSIS 3 脚本 `installer/GitHubEverywhere.nsi` 生成：先完成 `-Target Windows` 构建得到 `dist/GitHubEverywhere` 应用目录，再安装 NSIS 3 并运行 `makensis installer\GitHubEverywhere.nsi`，输出 `dist/GitHubEverywhere-Setup-2.0.0.exe`。安装包只包含解压后的应用目录和 AGPL 许可证，不包含签名私钥。

可选联网测试会检查推荐分布、搜索、README 和图片。AccessCheck 还会查询阿里公共 DNS 并对候选线路测速，测试记录只写入临时目录。均无需 DeepSeek 密钥。

```powershell
$classpath = Get-Content build/classpath.txt
java -cp $classpath everywhere.Live
java -cp $classpath everywhere.LiveSearch
java -cp $classpath everywhere.AccessCheck
java --enable-native-access=ALL-UNNAMED -cp $classpath everywhere.LiveModes
```

- core/everywhere 包含推荐、联网、存储、页面与绘图逻辑。
- desktop/everywhere 包含 Windows 窗口、输入、剪贴板和密钥保护。
- android/everywhere 包含 Activity、手势、画布和 Android Keystore。
- tests/everywhere 包含离线回归测试、联网测试、界面预览和图标打包。

[AIProvider 接入说明和收藏分类示例](docs/AIProvider.md) 供开发者复用。多模型测试使用模拟响应和本机 HTTP 服务，覆盖请求构造、解析、切换、缓存及配置迁移，无需真实付费密钥。离线测试还会对比每次模拟响应 100 毫秒时，20 个项目串行处理和整批预生成的耗时。该对比用于验证调度，不代表实际网络速度。

网络组件使用 OkHttp、Okio 和 Kotlin 标准库，版本及许可文本见 lib/net。

## 许可证

GitHubEverywhere 以 [GNU Affero 通用公共许可证第 3 版（AGPL-3.0）](LICENSE) 发布。分发修改后的版本，或将其作为网络服务提供给他人使用时，需要按该许可证提供对应的完整源码。

`lib/` 目录中的第三方组件仍适用各自的许可证：Gson（Apache-2.0，见 `lib/GSON-LICENSE.txt`）、ONNX Runtime（MIT，见 `lib/translation/ORT-LICENSE.txt` 及 `ORT-ThirdPartyNotices.txt`）、OPUS-MT 英译中模型（Apache-2.0，见 `lib/translation/NOTICE.txt`）。
