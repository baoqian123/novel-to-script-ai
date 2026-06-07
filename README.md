# 七牛云 1024 入营考核 — 题目三：AI 小说转剧本工具

> **参赛题目**：题目三 — AI 小说转剧本工具  
> **项目名称**：Novel-to-Script AI  
> **基于平台**：[RuoYi-AI](https://github.com/ageerle/ruoyi-ai) — 企业级AI助手平台（MIT 开源协议）  
> **技术栈**：Spring Boot 3 + Vue 3 + LangChain4j + DeepSeek V4 + Element Plus  
> **提交日期**：2026-06-07

---

## 🎥 项目演示视频

> 📹 **演示视频链接**：[点击查看完整操作演示](https://www.bilibili.com/video/BV16SE46bERf/)

<div align="center">

| ⬆️ **点击上方链接观看完整 Demo 视频** |
|:--:|
| 3 分钟走完：创建项目 → 导入章节 → AI 提取 → 生成剧本 → YAML 导出 |
| 含 Windows 中文乱码根因分析 + 四层 UTF-8 防护修复过程 |

</div>

---

## 项目背景

本项目基于开源框架 **RuoYi-AI** 构建。RuoYi-AI 是一个成熟的企业级 AI 全栈平台，提供多智能体协同、Supervisor 模式编排、RAG 知识库、可视化流程编排等基础能力。本工具复用 RuoYi-AI 的 **LangChain4j Agent 框架**、**Skill 配置化系统**、**模型管理** 和 **RBAC 权限体系**，聚焦于「小说 → 剧本」的垂直场景，实现了完整的事件提取→角色识别→骨架生成→剧本编写→结构化 YAML 输出的 AI 工作链路。

---

## 一、题目要求与实现对照

| # | 考核要求 | 实现情况 | 对应模块 |
|---|---------|---------|---------|
| 1 | 导入 3 个章节以上的小说文本 | ✅ 支持手动添加 / 批量粘贴导入，无上限 | `ChaptersView.vue` + `NovelController` |
| 2 | AI 自动转换为结构化剧本 | ✅ 事件提取 → 角色识别 → 骨架生成 → 逐集剧本，全流程 AI 驱动 | `ScriptGenerateAgent` + `EventExtractAgent` |
| 3 | 输出 YAML 格式 | ✅ Markdown→YAML 结构化转换，YAML 独立导出 | `YamlScriptUtil` + `ExportView` |
| 4 | 可编辑、可进一步打磨 | ✅ 三模式编辑器 + 版本历史 + AI 润色 + 对比审校 | `ScriptView.vue` |
| 5 | YAML Schema 文档 | ✅ 完整 Schema 设计文档 + JSON Schema 机器校验 | `docs/script-yaml-schema.md` + `.json` |
| 6 | 说明 Schema 设计原因 | ✅ 每个字段含"设计原因"列，7 条设计原则，Toonflow 对比 | `docs/script-yaml-schema.md` 第二章 |

---

## 二、快速开始

### 环境要求

- JDK 17+、Maven 3.8+
- Node.js 18+、npm 9+
- MySQL 8.0（可选，H2 内存库也可启动）

### 一键启动

```bash
# 1. 启动后端 (端口 6039)
cd ruoyi-ai
mvn spring-boot:run -pl ruoyi-admin

# 2. 启动前端 (端口 5173)
cd ruoyi-novel-script-ui
npm install
npm run dev

# 3. 浏览器打开
# http://localhost:5173
```

### 3 分钟跑通全流程

```
┌──────────────┐    ┌──────────────┐    ┌──────────────┐    ┌──────────────┐
│  1. 创建项目   │ →  │  2. 导入章节   │ →  │  3. 提取分析   │ →  │  4. 生成剧本   │
│  填写名称/风格  │    │  粘贴≥3章原文  │    │  事件+角色提取  │    │  AI 批量生成   │
└──────────────┘    └──────────────┘    └──────────────┘    └──────────────┘
                                                                    ↓
┌──────────────┐    ┌──────────────┐    ┌──────────────┐    ┌──────────────┐
│  8. 导出 YAML  │ ←  │  7. 对比审校   │ ←  │  6. AI 润色    │ ←  │  5. 剧本编辑   │
│  YAML/TXT/SRT │    │  一键全流程    │    │ 润色当前集     │    │ 在线编辑/保存   │
└──────────────┘    └──────────────┘    └──────────────┘    └──────────────┘
```

> 💡 也可以直接在项目仪表盘点击「🚀 一键全流程」按钮，系统自动完成步骤 3-4。

---

## 三、核心 AI 工作链路

```
小说原文 (Chapter[]
    │
    ▼
┌──────────────────────────┐
│ EventExtractAgent         │  ← Skill: event_extract.md
│ 逐章提取事件表             │
│ 输出: NovelEvent[]        │
│ (事件描述/情绪标注/时长)    │
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│ CharacterExtractAgent     │  ← Skill: character_extract.md
│ 从事件中识别角色           │
│ 输出: NovelCharacter[]    │
│ (姓名/外貌/性格/类型)      │
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│ ScriptGenerateAgent       │  ← Skill: script_generate.md
│ 三层生成:                  │     script_generate_skeleton.md
│  1) 故事骨架 (Skeleton)    │
│  2) 逐集分配事件            │
│  3) 生成场景+对白           │
│ 输出: Script (Markdown)   │
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│ ScriptReviewAgent         │  ← Skill: script_review.md
│ 监督审核层:                │
│  - 时长校验                │
│  - 对白/画面比例           │
│  - 剧情连贯性              │
│ 输出: Script (修正后)      │
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│ YamlScriptUtil            │
│ Markdown → 结构化 YAML    │
│ 解析场景/台词/镜头信息      │
│ 输出: YAML String         │
└──────────────────────────┘
```

### Agent 配置化设计

所有 AI Prompt 外化为 Markdown 文件（`resources/skills/*.md`），支持热更新和在线编辑：

| Skill 文件 | 用途 |
|-----------|------|
| `event_extract.md` | 从章节提取事件 |
| `character_extract.md` | 从事件识别角色 |
| `script_generate_skeleton.md` | 生成故事骨架 |
| `script_generate.md` | 逐集生成剧本 |
| `script_review.md` | AI 审校修正 |
| `script_polish.md` | 单集智能润色 |

---

## 四、YAML Schema 设计

### 4.1 Schema 全景

```yaml
meta:                     # 元信息
  script_name: "重生之都市仙尊 EP01：重生归来"
  episode_num: 1
  duration_target_sec: 120
  created_at: "2026-06-07T10:30:00"

synopsis: >               # 剧情梗概（200-300字）
  仙尊陈玄渡劫失败重生500年前，带着记忆醒来发现家族面临破产...

characters:               # 出场角色
  - name: "陈玄"
    role_type: protagonist
    appearance: "少年模样，眼神深邃"
    first_appearance_scene: 1

scenes:                   # 场景列表（核心）
  - scene_id: 1
    scene_number: "1-1"   # {集号}-{场号}，影视行业惯例
    location: "陈玄的卧室"
    time_of_day: "晨"     # 拆分字段，方便筛选"所有夜景戏"
    interior_exterior: "内"  # AI 视频生成核心参数
    characters_in_scene: ["陈玄"]
    action_descriptions:  # 数组而非长文本，每条对应一个画面状态
      - "清晨阳光透过旧窗帘照在少年脸上"
      - "陈玄猛然睁眼，瞳孔闪过金色光芒"
    lines:                # 台词列表
      - character: "陈玄"
        line: "我...回来了？"
        type: dialogue    # dialogue / inner_monologue / voiceover
        emotion: "震惊"   # 可选，用于 TTS 情感参数
    camera_notes:         # 镜头建议（可选，映射视频生成参数）
      shot_type: "特写"
      movement: "静止"
      duration_sec: 25
    transition: "硬切"    # 硬切/淡入/叠化/闪白/闪黑
```

### 4.2 核心设计决策

| 设计决策 | 原因 |
|---------|------|
| **双编号体系** (`scene_id` + `scene_number`) | `scene_id`(int) 机器索引，`scene_number`("1-1") 人类阅读，对齐 Final Draft 等行业工具 |
| **location/time/IE 三字段拆分** | 下游需要筛选"所有室外夜景戏"时，结构化字段远优于正则解析长文本 |
| **action_descriptions 用数组** | 每条对应一个画面状态变化，下游视频生成工具逐条处理，而非一次性输入长文本 |
| **lines.type 三枚举** | `dialogue`(对白需口型同步) / `inner_monologue`(OS内心独白) / `voiceover`(V.S.画外音) 对应不同配音方式 |
| **duration_sec 用秒不用分钟** | 避免浮点精度问题，与 AI 视频生成工具的毫秒级时长对齐 |
| **camera_notes 为可选字段** | AI 生成的镜头建议不一定精确，保留为"建议"层级，人工导演可后期修正 |
| **characters 独立列表** | 一个角色跨多场戏，嵌入场景会冗余。独立列表 + 场景内引用角色名是最优解 |

> 📄 完整设计文档：[docs/script-yaml-schema.md](docs/script-yaml-schema.md)  
> 📋 JSON Schema 校验：[docs/script-yaml-schema.json](docs/script-yaml-schema.json)

---

## 五、技术架构

> 本工具基于 RuoYi-AI 平台构建。RuoYi-AI 提供 **Spring Boot 3.5 微服务骨架**、**MyBatis-Plus ORM**、**Sa-Token 认证**、**LangChain4j Agent 编排** 以及 **Skill 文件化管理** 等基础能力。我们在其之上聚焦「小说转剧本」垂直场景，新增了5个领域模型、5个 Mapper、3个 Service、7个 Controller、6个 AI Agent 和10个前端视图。

```
┌──────────────────────────────────────────────────────────┐
│                    前端 (Vue 3 + Vite 5)                   │
│  ┌─────────┐ ┌──────────┐ ┌────────┐ ┌───────────────┐  │
│  │Pinia Store│ │Element Plus│ │ECharts│ │Composables    │  │
│  │去重/快照  │ │UI 组件库   │ │(预留) │ │快捷键/暗色模式 │  │
│  └─────────┘ └──────────┘ └────────┘ └───────────────┘  │
│                        │ HTTP/Axios                        │
└────────────────────────┼──────────────────────────────────┘
                         │
┌────────────────────────┼──────────────────────────────────┐
│              后端 (Spring Boot 3.5 + LangChain4j)          │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌─────────────┐ │
│  │Controller │ │ Service  │ │  Agent   │ │   Config     │ │
│  │REST + SSE │ │业务逻辑   │ │AI 智能体  │ │Skill 热加载  │ │
│  └──────────┘ └──────────┘ └──────────┘ └─────────────┘ │
│  ┌──────────┐ ┌──────────┐ ┌──────────┐ ┌─────────────┐ │
│  │  Domain  │ │  Mapper  │ │  Utils   │ │  Streaming  │ │
│  │领域模型   │ │数据访问   │ │YAML 工具  │ │UTF-8 流式   │ │
│  └──────────┘ └──────────┘ └──────────┘ └─────────────┘ │
│                        │ JDBC                               │
└────────────────────────┼──────────────────────────────────┘
                         │
                  ┌──────┴──────┐
                  │   MySQL 8   │
                  │ ns_script   │
                  │ ns_chapter  │
                  │ ns_character│
                  │ ns_event    │
                  │ ns_project  │
                  └─────────────┘
```

### 关键技术选型

| 层 | 技术 | 选择原因 |
|----|------|---------|
| AI 模型 | DeepSeek V4 Flash (七牛云 API) | 高性价比，中文能力优秀，支持 8192 tokens |
| LLM 框架 | LangChain4j | Java 生态最成熟的 LLM 框架，Agent 编排能力强 |
| 后端 | Spring Boot 3.5 | 企业级稳定性，MyBatis-Plus 简化 CRUD |
| 前端 | Vue 3 + Vite 5 | 响应式开发体验，Element Plus 企业级组件库 |
| 数据 | MySQL 8.0 | 事务支持，JSON 字段存储快照 |
| 流式 | SSE (Server-Sent Events) | 比 WebSocket 更轻量，单向推送剧本生成进度 |

---

## 六、项目结构

```
ruoyi-ai/
├── docs/
│   ├── script-yaml-schema.md      # YAML Schema 设计文档（含设计原因）
│   ├── script-yaml-schema.json     # JSON Schema 机器校验
│   └── novel-script-schema.sql     # 数据库建表脚本
│
├── ruoyi-modules/ruoyi-novel-script/   # 后端模块
│   └── src/main/
│       ├── java/org/ruoyi/novelscript/
│       │   ├── agent/                   # AI 智能体 (6 个)
│       │   │   ├── ScriptGenerateAgent.java      # 剧本生成
│       │   │   ├── ScriptReviewAgent.java        # AI 审校
│       │   │   ├── CharacterExtractAgent.java    # 角色提取
│       │   │   ├── EventExtractAgent.java        # 事件提取
│       │   │   ├── QiniuDeepSeekClient.java      # LLM 调用（UTF-8）
│       │   │   └── QiniuDeepSeekStreamingClient.java  # SSE 流式
│       │   ├── controller/              # REST API (7 个)
│       │   │   ├── ScriptController.java    # 剧本 CRUD / 生成 / 快照 / 润色 / SRT
│       │   │   ├── NovelController.java     # 章节管理 / 事件提取
│       │   │   ├── ProjectController.java   # 项目管理
│       │   │   ├── CharacterController.java # 角色管理
│       │   │   ├── StatsController.java     # 统计数据
│       │   │   ├── SkillManageController.java   # Skill 管理
│       │   │   └── NovelScriptWorkflowController.java  # 一键全流程
│       │   ├── service/                 # 业务层
│       │   │   └── impl/
│       │   │       ├── ScriptServiceImpl.java   # 核心：生成/去重/快照/润色/SRT
│       │   │       └── NovelServiceImpl.java    # 章节/事件
│       │   ├── domain/                  # 领域模型 (5 个)
│       │   ├── mapper/                  # 数据访问 (5 个，含去重 SQL)
│       │   ├── config/                  # Skill 配置 (热加载 + UTF-8)
│       │   └── utils/
│       │       └── YamlScriptUtil.java  # Markdown ↔ YAML 结构化
│       └── resources/
│           └── skills/                  # AI Prompt 文件 (7 个 .md)
│
└── ruoyi-novel-script-ui/              # 前端模块
    └── src/
        ├── views/                       # 视图 (10 个)
        │   ├── ScriptView.vue           # 剧本编辑器（核心）
        │   ├── ChaptersView.vue         # 章节管理
        │   ├── CharactersView.vue       # 角色卡片 + 关系图谱
        │   ├── CompareView.vue          # 原文 vs 剧本差异高亮
        │   ├── ExportView.vue           # 多格式导出
        │   ├── DashboardView.vue        # 项目仪表盘
        │   ├── EventsView.vue           # 事件时间线
        │   ├── StatsView.vue            # 统计看板
        │   └── ProjectsView.vue         # 项目列表
        ├── components/                  # 组件 (3 个)
        │   ├── AppSidebar.vue           # 导航侧边栏
        │   ├── AppToolbar.vue           # 工具栏（暗色模式/快捷键提示）
        │   └── MarkdownViewer.vue       # Markdown 渲染（防乱码字体）
        ├── stores/project.js            # Pinia 状态管理
        ├── api/index.js                 # Axios API 封装
        ├── composables/useKeyboard.js   # 快捷键
        └── styles/global.scss           # 全局样式 + 暗色模式
```

---

## 七、UTF-8 编码保障体系

为防止 Windows 中文版系统 GBK 默认编码导致的乱码问题，项目在全链路实施了 **四层 UTF-8 防护**：

| 层 | 位置 | 措施 |
|----|------|------|
| **HTTP 传输层** | `QiniuDeepSeekClient` / `StreamingClient` | 请求头 `Content-Type: application/json;charset=UTF-8` + `Accept-Charset: UTF-8`，RestTemplate 注入 `StringHttpMessageConverter(UTF_8)` |
| **字节解码层** | `QiniuDeepSeekStreamingClient` | 弃用 `BufferedReader.readLine()`（缓冲区边界会切断多字节字符），改用逐字节读取 + 手动拆行 + 整行严格 UTF-8 解码 |
| **字符清洗层** | `santizeChunk()` / `sanitizeChinese()` | 过滤 U+FFFD 替换字符、PUA 私用区、零宽字符、控制字符（0x00-0x1F 不含 \\n\\r\\t） |
| **前端渲染层** | `MarkdownViewer` / `global.scss` | 字体栈：`Source Han Sans SC` → `Microsoft YaHei` → `PingFang SC`，规避字符缺失导致方框；TextDecoder 严格模式 + 回退容错 |

---

## 八、功能清单

### 核心功能（考核必选）

- [x] 项目 CRUD 管理
- [x] 章节导入（手动添加 / 批量粘贴）
- [x] AI 事件提取（逐章分析，轮询进度）
- [x] AI 角色识别（姓名/外貌/性格/角色类型）
- [x] AI 剧本生成（骨架 → 逐集生成 → AI 审校）
- [x] SSE 流式生成（实时预览生成内容）
- [x] 结构化 YAML 输出（Markdown → YAML 转换）
- [x] YAML Schema 设计文档 + JSON Schema

### 编辑与打磨

- [x] 三模式编辑器（剧本预览 / YAML 结构 / 在线编辑）
- [x] 版本历史（每次保存自动快照，上限 20 条，支持回退）
- [x] AI 智能润色（选中单集 → 输入要求 → AI 优化）
- [x] 原文 vs 剧本差异高亮（🟢保留 🟡改写 🔴删除 🔵新增）

### 导出

- [x] 全部 YAML 导出
- [x] 纯文本 TXT 导出
- [x] SRT 字幕导出（自动提取对白 + 时间轴）

### 体验增强

- [x] ⌨️ 键盘快捷键（Ctrl+S 保存 / Ctrl+G 生成 / Ctrl+1/2/3 切换视图）
- [x] 🌓 暗色模式（工具栏一键切换，localStorage 记忆，跟随系统偏好）
- [x] 🕸️ 角色关系图谱（Canvas 力导向图，共现连线）
- [x] 📊 统计看板（字数分布柱状图，分集修正计数）
- [x] 🚀 一键全流程（提取事件 → 提取角色 → 生成剧本）
- [x] 分集去重排序（最新置顶，同集号只保留一条）

---

## 九、后续规划

| 优先级 | 功能 | 说明 |
|--------|------|------|
| P0 | 一键全流程增强 | 生成进度实时推送到前端（WebSocket），替代当前轮询模式 |
| P1 | AI 分镜脚本生成 | 剧本 → 分镜表（景别/机位/运镜/光线），颗粒度到电影语言级别 |
| P1 | 角色音色分配 | AI 自动为每个角色匹配合适的 TTS 音色 |
| P2 | Agent 记忆系统 | 向量化记忆 + 自动摘要压缩，实现跨集剧情一致性 |
| P2 | 多备选方案生成 | 同一集生成 3 个备选走向，用户选择最佳版本 |

---

## 十、已知限制

| 限制 | 说明 | 影响 | 计划 |
|------|------|------|------|
| SSE 流式输出中文编码 | Windows JDK 默认 GBK 与 API UTF-8 编码冲突，流式 chunk 中文异常 | 仅影响流式预览，批量生成完全正常 | 后续统一到 WebSocket 推送 |
| 角色关系图谱 | 仅基于描述共现，未解析事件/对白中的互动 | 图谱精度有限 | 引入 NLP 依存分析 |
| 单次生成集数上限 | 限于 20 集，避免 LLM 超时 | 长篇小说需分批生成 | 增加断点续传 |
| 事件提取字段截断 | `mainLineRelevance` 等字段截断至 20 字符 | AI 长描述被裁剪 | 数据库字段扩容 |

> **说明**：作为限时 3 日考核项目，以上限制均在可控范围内。核心功能（批量生成、YAML 输出、编辑打磨）完整可用，详见演示视频。

---

<div align="center">

**七牛云 1024 入营考核 — 题目三提交**

*基于 RuoYi-AI 平台 + DeepSeek V4 + LangChain4j 构建*

</div>
