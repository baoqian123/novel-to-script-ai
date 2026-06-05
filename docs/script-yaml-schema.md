# 剧本 YAML Schema 设计文档

> 版本：v1.0  
> 适用场景：AI小说转剧本工具 — 结构化剧本输出  
> 设计参考：Toonflow 剧本格式 + 影视工业标准剧本格式

---

## 一、Schema 全景

```yaml
meta:                   # 元信息
  script_name:          # 剧本名称（如"剑来 EP01：风起青萍"）
  episode_num:          # 集数编号
  project_id:           # 所属项目ID
  duration_target_sec:  # 目标时长（秒）
  word_count:           # 台词总字数
  created_at:           # 创建时间

synopsis:               # 剧情梗概（200-300字）

characters:             # 本集出场角色列表
  - name:               # 角色名
    role_type:          # protagonist / antagonist / supporting
    appearance:         # 外貌简述
    first_appearance_scene:  # 首次出场场景号

scenes:                 # 场景列表
  - scene_id:           # 场景编号（从1递增）
    scene_number:       # 场号（如 "1-1" 表示第1集第1场）
    location:           # 场景地点
    time_of_day:        # 时间：日/夜/晨/黄昏
    interior_exterior:  # 内外景：内/外
    characters_in_scene:  # 本场出场角色列表
    action_descriptions:  # 动作/画面描写（△标记内容）
      - "环境描述：..."
      - "人物动作：..."
    lines:              # 台词列表
      - character:      # 说话人
        line:           # 台词内容
        type:           # dialogue / inner_monologue(OS) / voiceover(V.S.)
        emotion:        # 情绪标注（可选）
    camera_notes:       # 镜头建议
      shot_type:        # 景别：全景/中景/近景/特写
      movement:         # 运镜：静止/推进/拉远/跟踪/摇镜
      duration_sec:     # 预估本场时长（秒）
    transition:         # 转场方式：硬切/淡入/叠化/闪白
```

---

## 二、字段设计原因详解

### 2.1 `meta` — 元信息

| 字段 | 类型 | 设计原因 |
|------|------|----------|
| `script_name` | string | **必需。** 唯一标识一个剧本文件。采用"{作品名} EP{NN}：{集标题}"格式，支持批量导出时按名称检索 |
| `episode_num` | int | **必需。** 数字编号便于排序、比对上集剧情、自动计算总集数 |
| `project_id` | int | 关联数据库中的项目记录，支持"一个项目多集剧本"的数据追溯 |
| `duration_target_sec` | int | 使用**秒**而非分钟，避免浮点数精度问题，且与AI视频生成工具（如Seedance）的毫秒级时长对齐 |
| `word_count` | int | 台词统计，用于校验是否满足"150字/分钟"的语速约束。**不输出到最终剧本**，仅作内部校验 |
| `created_at` | datetime | ISO 8601格式，支持按时间排序和版本追溯 |

### 2.2 `synopsis` — 剧情梗概

**设计原因：**
- 独立于场景列表，方便下游工具（视频生成、配音调度）快速获取本集全局信息
- 200-300字约束：足够描述核心冲突+情感弧线+关键转折，但不过度冗长影响阅读效率
- 参考 Toonflow 剧本格式中"## 剧情梗概"段落的定位

### 2.3 `characters` — 出场角色列表

**设计原因：**

| 字段 | 设计原因 |
|------|----------|
| `name` | 角色唯一标识，与角色资产库 `ns_character.name` 对应 |
| `role_type` | 枚举值 `protagonist/antagonist/supporting`，下游分镜生成时根据角色类型分配镜头权重 |
| `appearance` | 简述而非完整外貌，避免重复存储（完整外貌在角色资产表中） |
| `first_appearance_scene` | **场景级索引。** 方便下游定位"角色首次出场时机"，用于生成角色登场镜头 |

> **为什么不把角色信息嵌入场景？**  
> 一个角色跨多场戏，嵌入会导致数据冗余。独立列表 + 场景内引用角色名是最优解。

### 2.4 `scenes` — 场景列表

这是 Schema 的核心部分，设计考量最多：

#### 2.4.1 场景编号体系：`scene_id` vs `scene_number`

```
scene_id: 1          # 全局自增，唯一ID，数据库主键对齐
scene_number: "1-1"  # 集-场 格式，人类可读，符合影视行业惯例
```

**设计原因：**
- `scene_id`（int）：机器处理用，排序、索引、去重
- `scene_number`（string）：人类阅读用，格式 `{集号}-{场号}`，如 `3-5` 表示第3集第5场
- 双编号体系参考了 Toonflow 的做法和 Final Draft 等行业工具的场号标注

#### 2.4.2 `location` / `time_of_day` / `interior_exterior`

三个字段拆分而非合并，原因：

```
# 不好（合并）
scene_header: "咖啡厅 日/内"

# 好（拆分）
location: "咖啡厅"
time_of_day: "日"
interior_exterior: "内"
```

- **机器可查询**：下游需要筛选"所有夜景戏"或"所有室外戏"时，结构化字段远优于正则解析
- **AI视频生成**：光线（日/夜）和空间（内/外）是视频模型的核心参数，需要独立传入
- **统计用途**：可自动生成"夜景占比30%"之类的制作报告

#### 2.4.3 `action_descriptions` — 动作描写列表

**设计原因：**
- 采用**数组而非长文本**，每条是一个完整的动作/环境描述
- 对应剧本中 `△` 标记的内容
- 下游AI视频生成工具可以逐条解析，每条对应一个镜头片段的描述

**为什么不用一个长文本？**
```yaml
# 不好
action: "△咖啡厅里人声嘈杂。△主角推门走进来。△他环顾四周。"
# 好
action_descriptions:
  - "咖啡厅内人声嘈杂，暖黄灯光洒在木质桌面上"
  - "主角推门走进来，门铃叮咚作响"
  - "他站在门口环顾四周，目光在角落的某个位置停住"
```
数组结构方便下游逐帧处理，每条描述对应一个画面状态的变化。

#### 2.4.4 `lines` — 台词列表

| 字段 | 类型 | 设计原因 |
|------|------|----------|
| `character` | string | 说话人名称，与 `characters` 列表中的 `name` 对应 |
| `line` | string | 台词原文，保留原始语言不翻译 |
| `type` | enum | `dialogue`（对白）/ `inner_monologue`（内心独白OS）/ `voiceover`（画外音V.S.）——三种类型对应不同的配音和口型处理方式 |
| `emotion` | string? | 可选的情绪标注，用于TTS配音时的情感参数调节 |

**台词类型的设计原因：**
- `dialogue`：角色嘴唇开合，需要口型同步
- `inner_monologue`（OS）：角色嘴唇不动，内心声音
- `voiceover`（V.S.）：画外音，可能说话人不在画面中

这三种类型的区分对AI视频生成至关重要——错误标注会导致口型与声音不匹配。

#### 2.4.5 `camera_notes` — 镜头建议

**设计原因：**
- 这是一个**可选**字段，由AI在生成剧本时自动填充建议值
- `shot_type`（景别）和 `movement`（运镜）是AI视频生成工具的直接输入参数
- `duration_sec` 帮助控制节奏：纯画面场景最长15秒，对话场景每段20-60秒

**为什么不强制填写？**  
AI生成的镜头建议不一定精确，保留为"建议"层级，方便人工导演在后期修正。

#### 2.4.6 `transition` — 转场方式

**设计原因：**
- 枚举值 `硬切/淡入/叠化/闪白/闪黑` 直接映射到视频剪辑操作
- 默认值为 `硬切`（最短最直接）
- 其他转场有特定使用场景：`闪白`→幻觉/回忆切换、`闪黑`→意识丧失

---

## 三、完整示例

以下是一个完整的 YAML 剧本示例：

```yaml
meta:
  script_name: "重生之都市仙尊 EP01：重生归来"
  episode_num: 1
  project_id: 1
  duration_target_sec: 120
  word_count: 287
  created_at: "2025-06-05T10:30:00"

synopsis: >
  仙尊陈玄在渡劫失败后重生回到500年前的都市少年时期。
  本集建立主角前世记忆与现世困境的冲突——他带着仙尊的记忆
  醒来，却发现家族正面临破产危机。在确认重生事实后，
  陈玄决定利用前世记忆改变命运，第一件事就是揭穿商业对手的阴谋。

characters:
  - name: "陈玄"
    role_type: "protagonist"
    appearance: "少年模样，眼神却透着与年龄不符的深邃，穿着洗得发白的校服"
    first_appearance_scene: 1
  - name: "陈父"
    role_type: "supporting"
    appearance: "中年男人，面容憔悴，西装虽旧但整洁"
    first_appearance_scene: 2
  - name: "赵经理"
    role_type: "antagonist"
    appearance: "西装革履，油头粉面，笑容虚伪"
    first_appearance_scene: 3

scenes:
  - scene_id: 1
    scene_number: "1-1"
    location: "陈玄的卧室"
    time_of_day: "晨"
    interior_exterior: "内"
    characters_in_scene:
      - "陈玄"
    action_descriptions:
      - "清晨阳光透过旧窗帘的缝隙照在少年脸上"
      - "陈玄猛然睁开眼，瞳孔中闪过一抹金色光芒"
      - "他缓缓坐起身，低头看着自己稚嫩的双手，眼神复杂——这是500年前的自己"
      - "环顾狭小破旧的卧室，墙上贴着泛黄的课表，桌上摆着高二的课本"
    lines:
      - character: "陈玄"
        line: "我...回来了？"
        type: "dialogue"
        emotion: "震惊、不可置信"
      - character: "陈玄"
        line: "500年了...老天爷，你让我重来一次。"
        type: "inner_monologue"
        emotion: "深沉、坚毅"
    camera_notes:
      shot_type: "特写"
      movement: "静止"
      duration_sec: 25
    transition: "硬切"

  - scene_id: 2
    scene_number: "1-2"
    location: "陈家客厅"
    time_of_day: "晨"
    interior_exterior: "内"
    characters_in_scene:
      - "陈玄"
      - "陈父"
    action_descriptions:
      - "客厅陈设简陋但整洁，陈父坐在旧沙发上，面前摊着一堆账单"
      - "陈父眉头紧锁，手指微微发抖，电话里传来催债的声音"
      - "陈玄从卧室走出来，看到这一幕，眼神一凛"
    lines:
      - character: "陈父"
        line: "再宽限几天...我知道，我知道..."
        type: "dialogue"
        emotion: "疲惫、无奈"
      - character: "陈玄"
        line: "爸，公司出什么事了？"
        type: "dialogue"
        emotion: "冷静、明知故问"
    camera_notes:
      shot_type: "中景"
      movement: "静止"
      duration_sec: 20
    transition: "叠化"

  - scene_id: 3
    scene_number: "1-3"
    location: "陈氏公司会议室"
    time_of_day: "日"
    interior_exterior: "内"
    characters_in_scene:
      - "陈玄"
      - "陈父"
      - "赵经理"
    action_descriptions:
      - "会议室光线明亮但气氛压抑，长桌两侧坐着公司高管"
      - "赵经理站在投影幕前，嘴角挂着一丝不易察觉的冷笑"
      - "陈玄跟随父亲走进会议室，目光扫过在场所有人，最终停在赵经理身上"
      - "陈玄微微眯眼——前世就是这个人在三个月后吞并了陈家产业"
    lines:
      - character: "赵经理"
        line: "陈总，银行的最后期限就是今天了。不如把股份转让给赵氏集团？"
        type: "dialogue"
        emotion: "表面关心，实则威胁"
      - character: "陈父"
        line: "给我三天时间，我去想办法..."
        type: "dialogue"
        emotion: "无力、恳求"
      - character: "陈玄"
        line: "不用三天。赵经理，你暗中收购公司股票的事，需要我现在说出来吗？"
        type: "dialogue"
        emotion: "冷静、一击致命"
    camera_notes:
      shot_type: "全景"
      movement: "推进到近景"
      duration_sec: 45
    transition: "硬切"
```

---

## 四、设计原则总结

| 原则 | 说明 | 对应设计 |
|------|------|----------|
| **机器可解析** | 所有字段类型明确，枚举值预定义，下游工具可直接消费 | 所有 enum 字段 |
| **人类可编辑** | 保持 YAML 的可读性，不引入过度嵌套 | 最多3层嵌套 |
| **影视工业对齐** | 术语和使用习惯与行业标准一致 | 场号格式、内外景标注 |
| **AI生成友好** | 字段独立且语义明确，方便大模型准确填充 | 拆分 location/time/IE |
| **下游消费友好** | 结构直接映射到 AI 视频生成工具的参数体系 | camera_notes、transition |
| **可扩展** | 保留扩展空间，新增字段不影响已有消费者 | `camera_notes` 为可选 |
| **与数据库对齐** | YAML字段与 `ns_script` / `ns_character` 表结构对应 | 实体映射 |

---

## 五、与 Toonflow 的对比

| 维度 | Toonflow 做法 | 本 Schema 做法 | 原因 |
|------|-------------|---------------|------|
| 输出格式 | XML (`<scriptItem>`) | YAML | YAML更适合结构化数据交换，JSON/YAML互转零损耗 |
| 场景标记 | `---` 分隔的Markdown | `scenes` 数组 | 数组结构方便按场检索和编辑 |
| 角色信息 | 分散在 Markdown 各处 | 独立 `characters` 列表 | 去重、全局检索、资产库关联 |
| 镜头信息 | 内嵌在 `videoDesc` 括号中 | 独立 `camera_notes` 对象 | 结构化程度更高，无需正则解析 |
| 台词类型 | 格式标记（OS/V.S.） | `type` 枚举字段 | 语义明确，避免格式约定歧义 |
