package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 小说改编项目实体 (对应 Toonflow o_project)
 *
 * @author ruoyi-ai
 */
@Data
@TableName("ns_project")
public class Project {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 项目名称（小说名） */
    private String name;

    /** 项目简介 */
    private String intro;

    /** 小说类型 */
    private String novelType;

    /** 目标风格 */
    private String artStyle;

    /** 总章节数 */
    private Integer totalChapters;

    /** 状态: draft/event_extracted/script_generated */
    private String status;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private String remark;
}
