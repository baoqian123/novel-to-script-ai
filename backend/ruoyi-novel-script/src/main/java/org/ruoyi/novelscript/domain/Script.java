package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 剧本实体 (对应 Toonflow o_script)
 *
 * @author ruoyi-ai
 */
@Data
@TableName("ns_script")
public class Script {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 剧本名称 */
    private String scriptName;

    /** 集数 */
    private Integer episodeNum;

    /** 剧本正文(Markdown) */
    private String content;

    /** 剧本YAML结构化数据 */
    private String contentYaml;

    /** 剧情梗概 */
    private String summary;

    /** 出场角色(JSON) */
    private String charactersJson;

    /** 目标时长(秒) */
    private Integer durationTarget;

    /** 状态: draft/reviewed/published */
    private String status;

    /** AI 监督审核自动修正次数 */
    private Integer fixCount;

    /** 版本快照 JSON: [{"time":"...","content":"..."},...] */
    private String snapshots;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
