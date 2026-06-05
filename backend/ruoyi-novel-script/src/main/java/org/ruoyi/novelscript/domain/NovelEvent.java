package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 事件实体 (对应 Toonflow 事件数据)
 *
 * @author ruoyi-ai
 */
@Data
@TableName("ns_event")
public class NovelEvent {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属章节ID */
    private Long chapterId;

    /** 所属项目ID */
    private Long projectId;

    /** 事件名称 */
    private String eventName;

    /** 事件描述 */
    private String eventDesc;

    /** 涉及角色 */
    private String charactersInvolved;

    /** 主线关联度: strong/medium/weak */
    private String mainLineRelevance;

    /** 信息密度: high/medium/low */
    private String infoDensity;

    /** 预估时长(秒) */
    private Integer estDuration;

    /** 情绪标签 */
    private String emotionTags;

    private LocalDateTime createTime;
}
