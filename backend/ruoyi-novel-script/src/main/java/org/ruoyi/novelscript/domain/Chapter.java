package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 小说章节实体 (对应 Toonflow o_novel)
 *
 * @author ruoyi-ai
 */
@Data
@TableName("ns_chapter")
public class Chapter {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 章节序号 */
    private Integer chapterIndex;

    /** 章节标题 */
    private String chapterTitle;

    /** 章节正文 */
    private String chapterContent;

    /** 字数统计 */
    private Integer charCount;

    /** 事件提取状态: 0未提取 1完成 -1失败 */
    private Integer eventState;

    /** 事件数据(JSON) */
    private String eventData;

    /** 失败原因 */
    private String errorReason;

    private LocalDateTime createTime;
}
