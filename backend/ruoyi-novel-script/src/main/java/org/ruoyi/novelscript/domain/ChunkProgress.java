package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分块处理进度 — 断点续传的核心
 *
 * 每处理完一个文本块就更新进度。
 * 导入中断后可以从最后完成的块之后继续，不用从头重新解析整本。
 *
 * @author ruoyi-ai
 * @since v2.0.0
 */
@Data
@TableName("ns_chunk_progress")
public class ChunkProgress {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 总共分了多少块 */
    private Integer totalBlocks;

    /** 已完成处理的块序号（从0开始，-1表示尚未开始） */
    private Integer completedBlockIndex;

    /** 原文总字符数 */
    private Integer totalCharCount;

    /** 已处理字符数（累加） */
    private Integer processedCharCount;

    /** 状态: pending(待开始) / processing(处理中) / completed(已完成) / failed(失败) */
    private String status;

    /** 当前阶段: chunking(分块中) / extracting(提取中) / merging(合并中) */
    private String stage;

    /** 错误信息（仅在 status=failed 时有值） */
    private String errorMessage;

    /** 进度快照 JSON，存储当前阶段的关键中间数据 */
    private String checkpointData;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
