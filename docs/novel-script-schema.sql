-- =============================================
-- AI小说转剧本工具 - 数据库表结构
-- 仿 Toonflow 设计，适配 ruoyi-ai 框架
-- =============================================

-- 1. 项目表 (对应 Toonflow 的 o_project)
DROP TABLE IF EXISTS ns_project;
CREATE TABLE ns_project (
    id          BIGINT          NOT NULL AUTO_INCREMENT  COMMENT '项目ID',
    name        VARCHAR(200)    DEFAULT NULL              COMMENT '项目名称（小说名）',
    intro       TEXT            DEFAULT NULL              COMMENT '项目简介',
    novel_type  VARCHAR(50)     DEFAULT NULL              COMMENT '小说类型（玄幻/都市/言情等）',
    art_style   VARCHAR(100)    DEFAULT NULL              COMMENT '目标风格（如竖屏短剧/横屏网剧）',
    total_chapters INT          DEFAULT 0                 COMMENT '总章节数',
    status      VARCHAR(20)     DEFAULT 'draft'           COMMENT '状态: draft/event_extracted/script_generated',
    create_by   VARCHAR(64)     DEFAULT NULL              COMMENT '创建者',
    create_time DATETIME        DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time DATETIME        DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    remark      VARCHAR(500)    DEFAULT NULL              COMMENT '备注',
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='小说改编项目表';

-- 2. 小说章节表 (对应 Toonflow 的 o_novel)
DROP TABLE IF EXISTS ns_chapter;
CREATE TABLE ns_chapter (
    id              BIGINT      NOT NULL AUTO_INCREMENT  COMMENT '章节ID',
    project_id      BIGINT      NOT NULL                  COMMENT '所属项目ID',
    chapter_index   INT         NOT NULL                  COMMENT '章节序号（从1开始）',
    chapter_title   VARCHAR(500) DEFAULT NULL             COMMENT '章节标题',
    chapter_content LONGTEXT    DEFAULT NULL              COMMENT '章节正文内容',
    char_count      INT         DEFAULT 0                 COMMENT '字数统计',
    event_state     TINYINT     DEFAULT 0                 COMMENT '事件提取状态: 0未提取 1已完成 -1失败',
    event_data      TEXT        DEFAULT NULL              COMMENT '提取的事件数据(JSON)',
    error_reason    VARCHAR(500) DEFAULT NULL             COMMENT '失败原因',
    create_time     DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_project_chapter (project_id, chapter_index)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='小说章节表';

-- 3. 角色表 (对应 Toonflow 的资产-角色)
DROP TABLE IF EXISTS ns_character;
CREATE TABLE ns_character (
    id              BIGINT      NOT NULL AUTO_INCREMENT  COMMENT '角色ID',
    project_id      BIGINT      NOT NULL                  COMMENT '所属项目ID',
    name            VARCHAR(100) NOT NULL                 COMMENT '角色名称',
    aliases         VARCHAR(500) DEFAULT NULL             COMMENT '别名（逗号分隔）',
    gender          VARCHAR(10)  DEFAULT NULL             COMMENT '性别: male/female/unknown',
    age_desc        VARCHAR(50)  DEFAULT NULL             COMMENT '年龄描述',
    appearance      TEXT        DEFAULT NULL              COMMENT '外貌描述（视觉化）',
    personality     TEXT        DEFAULT NULL              COMMENT '性格特征',
    role_type       VARCHAR(20)  DEFAULT 'supporting'     COMMENT '角色类型: protagonist/antagonist/supporting',
    relationship    TEXT        DEFAULT NULL              COMMENT '与其他角色关系(JSON)',
    prompt_en       TEXT        DEFAULT NULL              COMMENT 'AI生图英文提示词',
    create_time     DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色信息表';

-- 4. 事件表 (对应 Toonflow 的事件系统)
DROP TABLE IF EXISTS ns_event;
CREATE TABLE ns_event (
    id              BIGINT      NOT NULL AUTO_INCREMENT  COMMENT '事件ID',
    chapter_id      BIGINT      NOT NULL                  COMMENT '所属章节ID',
    project_id      BIGINT      NOT NULL                  COMMENT '所属项目ID',
    event_name      VARCHAR(200) NOT NULL                 COMMENT '事件名称',
    event_desc      TEXT        DEFAULT NULL              COMMENT '事件描述(30-60字)',
    characters_involved VARCHAR(500) DEFAULT NULL         COMMENT '涉及角色(逗号分隔)',
    main_line_relevance VARCHAR(20) DEFAULT 'medium'      COMMENT '主线关联度: strong/medium/weak',
    info_density    VARCHAR(10)  DEFAULT 'medium'         COMMENT '信息密度: high/medium/low',
    est_duration    INT         DEFAULT 30                COMMENT '预估时长(秒)',
    emotion_tags    VARCHAR(200) DEFAULT NULL             COMMENT '情绪标签(逗号分隔)',
    create_time     DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (id),
    INDEX idx_chapter (chapter_id),
    INDEX idx_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='章节事件表';

-- 5. 剧本表 (对应 Toonflow 的 o_script)
DROP TABLE IF EXISTS ns_script;
CREATE TABLE ns_script (
    id              BIGINT      NOT NULL AUTO_INCREMENT  COMMENT '剧本ID',
    project_id      BIGINT      NOT NULL                  COMMENT '所属项目ID',
    script_name     VARCHAR(200) NOT NULL                 COMMENT '剧本名称(如"第1集-重生")',
    episode_num     INT         DEFAULT 1                 COMMENT '集数',
    content         LONGTEXT    DEFAULT NULL              COMMENT '剧本正文(Markdown格式)',
    content_yaml    LONGTEXT    DEFAULT NULL              COMMENT '剧本YAML结构化数据',
    summary         TEXT        DEFAULT NULL              COMMENT '剧情梗概(200-300字)',
    characters_json TEXT        DEFAULT NULL              COMMENT '本集出场角色(JSON)',
    duration_target INT         DEFAULT 120               COMMENT '目标时长(秒)',
    status          VARCHAR(20) DEFAULT 'draft'           COMMENT '状态: draft/reviewed/published',
    create_time     DATETIME    DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    update_time     DATETIME    DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (id),
    INDEX idx_project (project_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='剧本表';
