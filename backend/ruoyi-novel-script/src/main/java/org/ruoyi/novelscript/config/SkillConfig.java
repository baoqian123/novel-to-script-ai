package org.ruoyi.novelscript.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Skill 提示词配置管理
 * 仿 Toonflow 的 Skill 文件化配置系统
 *
 * 核心设计：将 Prompt 外化为 Markdown 文件，支持热更新和在线编辑
 * 对应 Toonflow data/skills/ 目录
 *
 * @author ruoyi-ai
 */
@Slf4j
@Component
public class SkillConfig {

    /** 内存缓存，避免重复读取文件 */
    private final Map<String, String> skillCache = new ConcurrentHashMap<>();

    /** Skill 文件路径映射 */
    private static final Map<String, String> SKILL_PATH_MAP = Map.of(
        "event_extract", "skills/event_extract.md",
        "character_extract", "skills/character_extract.md",
        "script_generate", "skills/script_generate.md",
        "script_generate_fast", "skills/script_generate_fast.md",
        "script_generate_faithful", "skills/script_generate_faithful.md",
        "script_generate_skeleton", "skills/script_generate_skeleton.md",
        "script_review", "skills/script_review.md",
        "script_polish", "skills/script_polish.md"
    );

    /**
     * 加载 Skill 提示词内容
     * 先从缓存读取，缓存未命中则从文件加载
     */
    public String loadSkill(String skillName) {
        return skillCache.computeIfAbsent(skillName, this::readSkillFile);
    }

    /**
     * 从 classpath 读取 Skill Markdown 文件
     */
    private String readSkillFile(String skillName) {
        String path = SKILL_PATH_MAP.get(skillName);
        if (path == null) {
            log.warn("[SkillConfig] 未知的Skill名称: {}", skillName);
            return "";
        }
        try {
            ClassPathResource resource = new ClassPathResource(path);
            String content = resource.getContentAsString(StandardCharsets.UTF_8);
            log.info("[SkillConfig] 加载Skill成功: {} ({}字符)", skillName, content.length());
            return content;
        } catch (IOException e) {
            log.error("[SkillConfig] 加载Skill失败: {} - {}", skillName, e.getMessage());
            return "";
        }
    }

    /**
     * 刷新 Skill 缓存（用于在线编辑后重新加载）
     * 仿 Toonflow 的 saveSkillContent 接口
     */
    public void refreshCache(String skillName) {
        String content = readSkillFile(skillName);
        if (!content.isEmpty()) {
            skillCache.put(skillName, content);
            log.info("[SkillConfig] Skill缓存已刷新: {}", skillName);
        }
    }

    /** 刷新所有缓存 */
    public void refreshAll() {
        skillCache.clear();
        SKILL_PATH_MAP.keySet().forEach(this::loadSkill);
        log.info("[SkillConfig] 所有Skill缓存已刷新");
    }
}
