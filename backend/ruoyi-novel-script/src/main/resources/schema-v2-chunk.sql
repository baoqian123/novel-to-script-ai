-- ============================================================
-- v2.0.0 分块处理：断点续传 + 进度持久化
-- 支持整本百万字小说分批导入
-- ============================================================

-- 分块进度表（断点续传核心）
CREATE TABLE IF NOT EXISTS ns_chunk_progress (
    id               BIGINT AUTO_INCREMENT PRIMARY KEY,
    project_id       BIGINT       NOT NULL COMMENT '所属项目ID',
    total_blocks     INT          NOT NULL DEFAULT 0 COMMENT '总块数',
    completed_block_index INT     NOT NULL DEFAULT -1 COMMENT '已完成块序号(-1=未开始)',
    total_char_count INT          NOT NULL DEFAULT 0 COMMENT '原文总字数',
    processed_char_count INT      NOT NULL DEFAULT 0 COMMENT '已处理字数',
    status           VARCHAR(20)  NOT NULL DEFAULT 'pending' COMMENT 'pending/processing/completed/failed',
    stage            VARCHAR(20)  NOT NULL DEFAULT 'chunking' COMMENT '当前阶段: chunking/extracting/merging',
    error_message    TEXT         NULL COMMENT '错误信息',
    checkpoint_data  JSON         NULL COMMENT '进度快照(中间数据)',
    create_time      DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time      DATETIME     NULL ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_project_id (project_id),
    INDEX idx_status (status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分块处理进度表';
