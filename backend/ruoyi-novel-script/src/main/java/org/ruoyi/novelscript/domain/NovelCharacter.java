package org.ruoyi.novelscript.domain;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 角色实体 (对应 Toonflow 人物卡)
 *
 * @author ruoyi-ai
 */
@Data
@TableName("ns_character")
public class NovelCharacter {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属项目ID */
    private Long projectId;

    /** 角色名称 */
    private String name;

    /** 别名 */
    private String aliases;

    /** 性别 */
    private String gender;

    /** 年龄描述 */
    private String ageDesc;

    /** 外貌描述（视觉化） */
    private String appearance;

    /** 性格特征 */
    private String personality;

    /** 角色类型: protagonist/antagonist/supporting */
    private String roleType;

    /** 角色关系(JSON) */
    private String relationship;

    /** AI生图英文提示词 */
    private String promptEn;

    private LocalDateTime createTime;
}
