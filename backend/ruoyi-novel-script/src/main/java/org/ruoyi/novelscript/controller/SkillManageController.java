package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.config.SkillConfig;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Skill 管理 Controller
 * 对应 Toonflow /api/setting/skillManagement/* 路由
 *
 * 支持在线编辑和热更新 Skill 提示词文件
 *
 * @author ruoyi-ai
 */
@RestController
@RequestMapping("/api/novel-script/skill")
@RequiredArgsConstructor
public class SkillManageController {

    private final SkillConfig skillConfig;

    /** 获取Skill内容 */
    @GetMapping("/{skillName}")
    public String getSkill(@PathVariable String skillName) {
        return skillConfig.loadSkill(skillName);
    }

    /** 刷新Skill缓存（在线更新后） */
    @PostMapping("/refresh/{skillName}")
    public String refreshSkill(@PathVariable String skillName) {
        skillConfig.refreshCache(skillName);
        return "ok";
    }

    /** 刷新所有Skill缓存 */
    @PostMapping("/refresh-all")
    public String refreshAll() {
        skillConfig.refreshAll();
        return "ok";
    }

    /** 获取可用Skill列表 */
    @GetMapping("/list")
    public Map<String, String> listSkills() {
        return Map.of(
            "event_extract", "事件提取Skill",
            "character_extract", "角色提取Skill",
            "script_generate", "剧本生成Skill",
            "script_generate_skeleton", "故事骨架Skil",
            "script_review", "剧本审核Skill"
        );
    }
}
