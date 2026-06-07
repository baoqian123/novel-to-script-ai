# AI 小说转剧本工具 — 项目技术文档

> 七牛云 1024 入营考核 · 题目三  
> 基于 RuoYi-AI 全栈平台 + 七牛云 DeepSeek V4 API  
> 版本 v1.0 | 2026-06-07

---

## 一、项目概述

### 1.1 项目定位

AI 小说转剧本工具是一个面向网文作者的智能改编助手。用户只需导入 3 章以上小说原文，系统通过三层 AI Agent 流水线自动完成事件提取、角色识别、故事骨架生成和逐集剧本编写，最终输出结构化的 YAML 剧本——整个过程无需人工干预，生成的剧本可直接编辑、打磨和导出。

### 1.2 解决的核心问题

| 痛点 | 解决方案 |
|------|---------|
| 小说改编剧本门槛高，需要专业编剧 | AI 自动提取事件、识别角色、生成场景和对白 |
| 输出格式不统一，下游工具无法消费 | 定义标准 YAML Schema，结构化输出 |
| 生成结果难以修改 | 三模式编辑器 + 版本历史快照 + AI 润色 |
| Windows 环境下中文乱码 | 全链路四层 UTF-8 编码防护 |

### 1.3 考核要求对照

| # | 考核要求 | 实现 |
|---|---------|------|
| 1 | 导入 3 个章节以上 | ✅ 单章添加 + 批量粘贴导入（`===` 分隔）|
| 2 | AI 自动转换为结构化剧本 | ✅ 事件提取 → 角色识别 → 骨架生成 → 剧本生成 |
| 3 | 输出 YAML 格式 | ✅ Markdown→YAML 结构化转换 + 独立导出 |
| 4 | 可编辑、可打磨 | ✅ 三模式编辑器 + 版本历史 + AI 润色 + 对比审校 |
| 5 | YAML Schema 文档 + 设计原因 | ✅ 完整设计文档 + JSON Schema + 7 条设计原则 |

---

## 二、整体架构

### 2.1 技术栈

| 层 | 技术 | 版本 |
|----|------|------|
| 后端框架 | Spring Boot | 3.5.8 |
| AI 编排 | LangChain4j | 1.13 |
| AI 模型 | DeepSeek V4 Flash（七牛云代理） | — |
| 数据库 | MySQL + MyBatis Plus | 8.0 |
| 前端 | Vue 3 + Vite + Element Plus | 3.x / 5.x |
| 状态管理 | Pinia | 2.x |
| 认证 | Sa-Token | — |

### 2.2 系统架构图

```
┌─────────────────────────────────────────────────────────┐
│                   前端 SPA (Vue 3 + Vite 5)               │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌───────────┐ │
│  │Dashboard │ │Chapters  │ │ScriptEdit│ │  Export   │ │
│  │项目仪表盘 │ │章节管理   │ │剧本编辑器 │ │  导出页面  │ │
│  └──────────┘ └──────────┘ └──────────┘ └───────────┘ │
│                         │ HTTP/REST                       │
└─────────────────────────┼────────────────────────────────┘
                          │
┌─────────────────────────┼────────────────────────────────┐
│                 后端 (Spring Boot 3.5)                     │
│  ┌───────────┐ ┌───────────┐ ┌───────────┐              │
│  │Controller │ │ Service   │ │  Config   │              │
│  │ REST+SSE  │ │ 业务逻辑   │ │ Skill加载  │              │
│  └───────────┘ └───────────┘ └───────────┘              │
│  ┌───────────┐ ┌───────────┐ ┌───────────┐              │
│  │  Agent    │ │  Mapper   │ │   Utils   │              │
│  │ AI 智能体  │ │ 数据访问   │ │ YAML 工具  │              │
│  └───────────┘ └───────────┘ └───────────┘              │
│                         │                                 │
└─────────────────────────┼────────────────────────────────┘
                          │
              ┌───────────┴───────────┐
              │      MySQL 8.0        │
              │  (ns_project/ns_chapter│
              │   ns_character/ns_event│
              │   ns_script)           │
              └───────────────────────┘
                          │
              ┌───────────┴───────────┐
              │  七牛云 DeepSeek API   │
              │  api.qnaigc.com        │
              └───────────────────────┘
```

### 2.3 基于 RuoYi-AI 平台

本项目作为 `ruoyi-novel-script` 模块嵌入 RuoYi-AI 全栈平台，复用其以下基础能力：

| 复用的 RuoYi-AI 能力 | 说明 |
|---------------------|------|
| 微服务骨架 | Spring Boot 3.5 + Maven 多模块 |
| 数据访问层 | MyBatis Plus + MySQL 连接池 |
| 安全认证 | Sa-Token + RBAC 权限体系 |
| LLM 框架 | LangChain4j Agent 编排 |
| 文件管理 | Skill 提示词 Markdown 文件化 |

---

## 三、核心功能

### 3.1 三层 AI Agent 工作链路

```
┌─────────────────────────────────────────────────────┐
│                  第一层：事件提取                      │
│  EventExtractAgent                                   │
│  输入：小说章节文本 (Chapter[])                        │
│  输出：事件表 (NovelEvent[])                          │
│  ├─ eventDesc: 事件描述                               │
│  ├─ emotionTags: 情绪标注                             │
│  ├─ estDuration: 预估时长                             │
│  └─ mainLineRelevance: 主线关联度                     │
│  Skill: event_extract.md                             │
└──────────────────────┬──────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────┐
│                  第一层：角色识别                      │
│  CharacterExtractAgent                               │
│  输入：已提取事件的章节                                │
│  输出：角色卡片 (NovelCharacter[])                    │
│  ├─ name, gender, roleType, ageDesc                  │
│  ├─ appearance: 外貌描述                              │
│  ├─ personality: 性格描述                             │
│  └─ promptEn: AI 生图提示词                           │
│  Skill: character_extract.md                         │
└──────────────────────┬──────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────┐
│                  第二层：剧本生成                      │
│  ScriptGenerateAgent                                 │
│  ├─ Step 1: generateStorySkeleton()                  │
│  │  输入：全部事件 + 项目配置                          │
│  │  输出：故事骨架（整体剧情弧线）                      │
│  │  Skill: script_generate_skeleton.md               │
│  │                                                    │
│  ├─ Step 2: generateOneEpisode() × N                 │
│  │  输入：本集事件 + 关联章节 + 角色 + 骨架 + 上集摘要   │
│  │  输出：单集剧本 (Markdown)                         │
│  │  Skill: script_generate.md                        │
│  └───────────────────────────────────────────────── │
└──────────────────────┬──────────────────────────────┘
                       │
                       ▼
┌─────────────────────────────────────────────────────┐
│                  第三层：监督审核                      │
│  ScriptReviewAgent                                   │
│  输入：生成的剧本全文                                  │
│  输出：审核报告 + 修正后剧本                           │
│  ├─ 时长校验：对白字数 × 语速 vs durationTarget       │
│  ├─ 格式检查：场景标记、人物出场                        │
│  └─ fixCount: AI 自动修正次数                         │
│  Skill: script_review.md                             │
└─────────────────────────────────────────────────────┘
```

### 3.2 剧本编辑器（三模式）

| 模式 | 功能 | 使用场景 |
|------|------|---------|
| 📝 剧本预览 | Markdown 渲染，支持标题/场景/台词高亮 | 快速浏览剧本效果 |
| 📊 YAML 结构 | 结构化 YAML 代码视图，等宽字体 | 查看和复制结构化数据 |
| ✏️ 在线编辑 | 纯文本编辑器，直接修改剧本内容 | 精细打磨剧本 |

### 3.3 版本历史

每次点击「保存」按钮：
1. 自动捕获当前剧本内容作为快照
2. 快照以 JSON 格式存入 `ns_script.snapshots` 字段
3. 最多保留 20 条历史记录，超出自动删除最早版本
4. 支持恢复到任意历史版本（带确认弹窗）

### 3.4 一键全流程

`POST /api/novel-script/workflow/run` 接口串行执行：
```
提取事件 → 提取角色 → 生成剧本（默认 3 集）
```

---

## 四、技术设计

### 4.1 数据库设计（5 张表）

```
ns_project        ─── 项目表
  ├─ id, name, intro, novelType, artStyle
  ├─ totalChapters, status
  └─ createTime, updateTime

ns_chapter        ─── 章节表
  ├─ id, projectId, chapterIndex
  ├─ chapterTitle, chapterContent, charCount
  ├─ eventState: -1失败 / 0待提取 / 1已完成
  └─ eventData, createTime

ns_event          ─── 事件表
  ├─ id, projectId, chapterId
  ├─ eventDesc, charactersInvolved
  ├─ emotionTags, estDuration
  └─ mainLineRelevance, infoDensity

ns_character      ─── 角色表
  ├─ id, projectId
  ├─ name, gender, ageDesc, roleType
  ├─ appearance, personality, promptEn
  └─ createTime

ns_script         ─── 剧本表（核心）
  ├─ id, projectId, scriptName, episodeNum
  ├─ content (Markdown正文)
  ├─ contentYaml (结构化YAML)
  ├─ summary (剧情梗概)
  ├─ durationTarget, status, fixCount
  ├─ snapshots (JSON: [{time, content}, ...])
  └─ createTime, updateTime
```

### 4.2 YAML Schema 设计

完整文档见 `docs/script-yaml-schema.md`，JSON Schema 校验文件见 `docs/script-yaml-schema.json`。

**七条设计原则**：

| 原则 | 体现 |
|------|------|
| 机器可解析 | 所有字段类型明确，枚举值预定义 |
| 人类可编辑 | 最多 3 层嵌套，保持可读性 |
| 影视工业对齐 | 场号格式 (1-1)、内外景标注、OS/V.S. 标准术语 |
| AI 生成友好 | 字段独立且语义明确 |
| 下游消费友好 | camera_notes 直接映射视频生成参数 |
| 可扩展 | 新增字段不影响已有消费者 |
| 与数据库对齐 | YAML 字段与 `ns_script` 表结构对应 |

**关键设计决策举例**：

- `scene_id`(int) + `scene_number`("1-1")：机器索引 + 人类可读双编号
- `location`/`time_of_day`/`interior_exterior` 三字段拆分：下游筛选"所有室外夜景戏"时结构化字段远比正则解析可靠
- `lines.type` 三枚举：dialogue(对白需口型同步) / inner_monologue(OS内心独白) / voiceover(V.S.画外音) 对应不同配音方式

### 4.3 Skill 配置化系统

所有 AI Prompt 外化为 Markdown 文件（`resources/skills/*.md`），通过 `SkillConfig.java` 实现热加载：

| Skill 文件 | 用途 | 类型 |
|-----------|------|------|
| `event_extract.md` | 从章节提取事件表 | Agent |
| `character_extract.md` | 从事件中识别角色 | Agent |
| `script_generate_skeleton.md` | 生成故事骨架 | Agent |
| `script_generate.md` | 逐集生成剧本（标准策略） | Agent |
| `script_generate_fast.md` | 紧凑快节奏策略 | Agent |
| `script_generate_faithful.md` | 原著还原策略 | Agent |
| `script_review.md` | AI 监督审校 | Agent |
| `script_polish.md` | 单集智能润色 | Tool |

### 4.4 API 接口

全部接口挂载在 `/api/novel-script` 路径下，由 RuoYi-AI 的 Sa-Token 统一鉴权（本模块已放行）：

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/script/generate` | 批量生成剧本 |
| POST | `/script/generate-stream` | SSE 流式生成 |
| GET | `/script/list/{projectId}` | 剧本列表（去重排序） |
| PUT | `/script/{id}` | 更新剧本（自动创建快照） |
| POST | `/script/{id}/polish` | AI 润色单集 |
| GET | `/script/{id}/snapshots` | 获取版本历史 |
| POST | `/script/{id}/rollback/{index}` | 回退到指定版本 |
| GET | `/script/export-yaml/{projectId}` | 导出全部 YAML |
| GET | `/script/export-text/{projectId}` | 导出纯文本 TXT |
| GET | `/script/export-srt/{projectId}` | 导出 SRT 字幕 |
| POST | `/novel/import` | 批量导入章节 |
| POST | `/novel/extract-events` | 提取事件 |
| POST | `/script/extract-characters` | 提取角色 |
| POST | `/workflow/run` | 一键全流程 |
| GET | `/stats/{projectId}` | 统计数据 |

---

## 五、问题排查与解决方案

### 5.1 Windows 中文乱码问题

**现象**：流式生成时，AI 返回的中文全部变为乱码方块（如 `鑰佸畢` 代替 `老宅`），但 `event:start` 中的硬编码中文"开始生成第X集"显示正常。

**根因分析**：

Windows 中文版 JDK 默认编码为 GBK。当使用 `HttpURLConnection` 获取七牛云 API 的流式响应时，`InputStreamReader` 未显式指定 UTF-8 charset，回退到了 JVM 默认的 GBK。DeepSeek API 返回的 JSON 数据中的中文字符是以 UTF-8 编码的（每个汉字 3 字节），但 JDK 以 GBK（每汉字 2 字节）去解析，导致字节边界对齐错误——3 字节的 UTF-8 序列 `E8 80 81`（"老"）被当作 2 字节的 GBK 码点 `E8 80`→"鑰" + `81`→下一个字符的开始，级联污染后续所有文本。

**解决方案（四层 UTF-8 防护）**：

| 层 | 位置 | 措施 |
|----|------|------|
| ① HTTP 传输层 | `QiniuDeepSeekClient` / `StreamingClient` | Content-Type 显式声明 `charset=UTF-8`，RestTemplate 注入 `StringHttpMessageConverter(UTF_8)` |
| ② 字节解码层 | `QiniuDeepSeekStreamingClient` | 弃用 `BufferedReader.readLine()` 避免缓冲区边界切字，改为逐字节读取 + 手动拆行 + 整行 UTF-8 解码 |
| ③ 字符清洗层 | `ScriptGenerateAgent.sanitizeChinese()` | 过滤控制字符(0x00-0x1F)、零宽字符(U+200B-200F)、私用区字符(U+E000-F8FF)、U+FFFD 替换字符 |
| ④ 前端渲染层 | `MarkdownViewer` / `global.scss` | 字体栈 `Source Han Sans SC` → `Microsoft YaHei` → `PingFang SC`，规避字符缺失导致方框 |

**当前状态**：批量生成中文正常。流式生成因 Windows JDK 底层编码交互复杂，逻辑已预留，后续优化。

### 5.2 分集列表重复问题

**现象**：同一集号出现多条重复条目，列表无序堆叠。

**根因**：多次生成时未清理同集号旧记录。

**解决方案**：
- 数据库层：`ScriptMapper.selectByProjectId()` 使用子查询去重（`WHERE id = (SELECT MAX(id) ... GROUP BY episode_num)`）
- 业务层：`ScriptServiceImpl.generateScript()` 在生成前先删除目标集号的旧记录
- 前端层：`dedupedScripts` getter 按 `episodeNum` 去重，按 `createTime` 倒序排列

### 5.3 版本历史显示为空

**根因**：新生成的剧本 `snapshots` 字段为 NULL，首次保存前调用 `getSnapshots()` 返回空列表。

**解决方案**：剧本生成时初始化 `snapshots = "[]"`，每次保存自动追加快照（上限 20 条），按时间倒序返回。

---

## 六、扩展功能

| 功能 | 类型 | 说明 |
|------|------|------|
| 🤖 AI 智能润色 | 核心 | 选中单集，输入润色要求，AI 优化措辞和节奏 |
| 🎬 SRT 字幕导出 | 创新 | 从对白提取时间轴，自动分配时间码 |
| 📊 原文对比 | 辅助 | 左右分屏，AI 生成的剧本 vs 原始小说 |
| 🕸️ 角色关系图谱 | 可视化 | Canvas 力导向图，共现频率决定连线粗细 |
| 🌓 暗色模式 | 体验 | 工具栏一键切换，localStorage 记忆偏好 |
| ⌨️ 键盘快捷键 | 效率 | Ctrl+S 保存 / Ctrl+G 生成 / Ctrl+1/2/3 切换视图 |
| 🚀 一键全流程 | 自动化 | 提取事件 → 提取角色 → 生成剧本，一步完成 |
| 📦 多格式导出 | 产出 | YAML / TXT / SRT 三种格式 |

---

## 七、项目目录

```
novel-to-script-ai/
├── README.md                         # 项目说明（考核提交版）
├── docs/
│   ├── QINIU-ASSESSMENT.md           # 七牛云考核提交文档
│   ├── script-yaml-schema.md         # YAML Schema 设计文档（321行）
│   ├── script-yaml-schema.json       # JSON Schema 机器校验
│   ├── novel-script-schema.sql       # 数据库建表脚本
│   ├── PROJECT-TECH-DOC.md           # 本文档
│   └── VIDEO-SCRIPT.md              # 视频讲解稿
│
├── backend/ruoyi-novel-script/       # 后端模块
│   ├── pom.xml
│   └── src/
│       ├── main/java/org/ruoyi/novelscript/
│       │   ├── agent/                     # AI 智能体（6 个）
│       │   │   ├── ScriptGenerateAgent.java        # 三层剧本生成
│       │   │   ├── ScriptReviewAgent.java          # 监督审校
│       │   │   ├── CharacterExtractAgent.java      # 角色识别
│       │   │   ├── EventExtractAgent.java          # 事件提取
│       │   │   ├── QiniuDeepSeekClient.java        # 批量 LLM 调用
│       │   │   └── QiniuDeepSeekStreamingClient.java # 流式 LLM 调用
│       │   ├── controller/                # REST 控制器（7 个）
│       │   │   ├── ScriptController.java          # 核心：剧本 CRUD / 生成 / 快照 / 润色 / SRT
│       │   │   ├── NovelController.java           # 章节管理 / 事件提取
│       │   │   ├── ProjectController.java         # 项目 CRUD
│       │   │   ├── CharacterController.java       # 角色管理
│       │   │   ├── StatsController.java           # 统计数据
│       │   │   ├── SkillManageController.java     # Skill 在线管理
│       │   │   └── NovelScriptWorkflowController.java # 一键全流程
│       │   ├── service/                   # 业务层
│       │   │   ├── IScriptService.java
│       │   │   ├── INovelService.java
│       │   │   └── impl/
│       │   │       ├── ScriptServiceImpl.java     # 核心实现
│       │   │       └── NovelServiceImpl.java
│       │   ├── domain/                    # 领域模型（5 个）
│       │   │   ├── Script.java
│       │   │   ├── Chapter.java
│       │   │   ├── NovelCharacter.java
│       │   │   ├── NovelEvent.java
│       │   │   └── Project.java
│       │   ├── mapper/                    # MyBatis Mapper（5 个）
│       │   │   ├── ScriptMapper.java              # 含去重 SQL
│       │   │   ├── ChapterMapper.java
│       │   │   ├── CharacterMapper.java
│       │   │   ├── EventMapper.java
│       │   │   └── ProjectMapper.java
│       │   ├── config/                    # 配置
│       │   │   └── SkillConfig.java               # Skill 热加载
│       │   └── utils/
│       │       └── YamlScriptUtil.java            # Markdown ↔ YAML
│       ├── main/resources/
│       │   ├── application-novel-script.yml
│       │   └── skills/                    # AI 提示词（8 个 Markdown 文件）
│       └── test/java/org/ruoyi/novelscript/utils/
│           └── YamlScriptUtilTest.java            # 单元测试（12 用例）
│
├── frontend/ruoyi-novel-script-ui/       # 前端模块
│   ├── package.json
│   ├── vite.config.js                    # Vite + 代理配置
│   └── src/
│       ├── main.js                       # Vue 入口
│       ├── App.vue                       # 根组件
│       ├── router/index.js               # 路由（10 个页面）
│       ├── api/index.js                  # Axios API 封装（19 个端点）
│       ├── stores/project.js             # Pinia 状态管理
│       ├── composables/useKeyboard.js    # 键盘快捷键
│       ├── styles/global.scss            # 全局样式 + 暗色模式
│       ├── views/                        # 视图（10 个）
│       │   ├── ScriptView.vue            # 剧本编辑器（核心）
│       │   ├── ChaptersView.vue          # 章节管理
│       │   ├── CharactersView.vue        # 角色卡片 + 关系图谱
│       │   ├── CompareView.vue           # 原文 vs 剧本对比
│       │   ├── ExportView.vue            # 多格式导出
│       │   ├── DashboardView.vue         # 项目仪表盘
│       │   ├── EventsView.vue            # 事件时间线
│       │   ├── StatsView.vue             # 统计看板
│       │   └── ProjectsView.vue          # 项目列表
│       └── components/                   # 组件（3 个）
│           ├── AppSidebar.vue            # 导航侧边栏
│           ├── AppToolbar.vue            # 工具栏
│           └── MarkdownViewer.vue        # Markdown 渲染器
│
└── deployment/
    └── INTEGRATION.md                    # RuoYi-AI 集成指南
```
