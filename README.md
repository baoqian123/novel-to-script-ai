# AI 小说转剧本工具

> 七牛云 1024 入营考核 · 题目三  
> 将 3 章以上小说文本自动转换为结构化 YAML 剧本

## 🎯 核心能力

```
📖 上传小说 → 🔍 AI 提取事件 → 👤 识别角色 → 📝 生成剧本 → 📦 导出 YAML
```

- 支持 **单章 / 批量导入**（`===` 分隔多章节）
- AI 三阶段 Agent：事件提取 → 故事骨架 → 逐集剧本
- 输出 **Markdown + YAML 双格式**，可在线编辑
- Skill 提示词文件化，可热更新调优
- 仿 [Toonflow](https://github.com/HBAI-Ltd/Toonflow-app)（8200+ Star）Agent 架构

## 🏗️ 技术栈

| 层 | 技术 |
|---|------|
| 后端框架 | RuoYi-AI 3.0 + Spring Boot 3 |
| AI 引擎 | LangChain4j 1.13 + DeepSeek V4（七牛云代理） |
| 数据库 | MySQL + MyBatis Plus |
| 前端 | Vue 3 + Vite + Pinia + Vue Router + Ant Design Vue |
| 认证 | Sa-Token（本模块已放行） |

## 📁 项目结构

```
novel-to-script-ai/
├── README.md
├── docs/
│   ├── script-yaml-schema.md      # YAML Schema 设计文档（含字段设计原因）
│   └── novel-script-schema.sql    # 5 张表的建表语句
├── backend/ruoyi-novel-script/    # 后端模块
│   ├── pom.xml
│   └── src/main/
│       ├── java/org/ruoyi/novelscript/
│       │   ├── agent/        # EventExtract / CharacterExtract / ScriptGenerate
│       │   ├── controller/   # Project / Novel / Script / Skill
│       │   ├── domain/       # Project / Chapter / Script / Character / Event
│       │   ├── mapper/       # 5 个 MyBatis Plus Mapper
│       │   ├── service/      # 3 个 Service 接口 + 实现
│       │   ├── config/       # SkillConfig + NovelScriptModelConfig
│       │   └── utils/        # YamlScriptUtil
│       └── resources/skills/ # 5 个 AI 提示词 Markdown 文件
├── frontend/ruoyi-novel-script-ui/ # Vue3 前端
│   ├── src/views/   # 7 个页面（仪表盘/章节/事件/角色/剧本/导出）
│   ├── src/stores/  # Pinia 状态管理
│   └── src/api/     # Axios API 层
└── deployment/
    └── INTEGRATION.md  # 挂载到 RuoYi-AI 的集成指南
```

## 🚀 快速开始

### 前置条件

- JDK 17 + Maven 3.8+
- MySQL 8.0+
- Node.js 18+（前端）
- RuoYi-AI 3.0.0 项目已启动

### 1. 集成到 RuoYi-AI

参考 [deployment/INTEGRATION.md](deployment/INTEGRATION.md)

### 2. 启动后端

```bash
mvn spring-boot:run -pl ruoyi-admin
```

### 3. 启动前端

```bash
cd frontend/ruoyi-novel-script-ui
npm install && npm run dev
```

### 4. 使用

1. 创建项目 → 导入小说章节
2. 批量提取事件（AI 分析每章）
3. 提取角色 → 生成剧本
4. 预览 / 编辑 / 导出 YAML

## 📄 YAML Schema

详见 [docs/script-yaml-schema.md](docs/script-yaml-schema.md)

- 6 大设计原则（机器可解析 / 人类可编辑 / 影视工业对齐 / AI 生成友好 / 下游消费友好 / 可扩展）
- 完整的 Schema 定义 + 字段设计原因说明
- 3 个场景的完整 YAML 示例

## 🤝 参考致谢

- 架构参考 [Toonflow](https://github.com/HBAI-Ltd/Toonflow-app) 的 Agent 编排体系
- 基于 [RuoYi-AI](https://gitee.com/ageerle/ruoyi-ai) 全栈 AI 开发平台

---

**开发周期**：3 天 | **作者**：七牛云 1024 入营考核
