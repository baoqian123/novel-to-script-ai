package org.ruoyi.novelscript.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 事件提取 Agent
 * 仿 Toonflow CleanNovel + event_extract Skill
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventExtractAgent {

    private final QiniuDeepSeekClient llm;
    private final SkillConfig skillConfig;

    public String extractChapterEvent(int chapterIndex, String chapterTitle, String chapterContent) {
        String skill = skillConfig.loadSkill("event_extract");
        String input = String.format(
            "请根据以下小说章节内容生成事件摘要：\n章节编号：%d\n章节标题：%s\n章节内容：\n%s",
            chapterIndex, chapterTitle, chapterContent
        );
        String result = llm.chat(skill, input);
        log.info("[EventExtract] 章节{}完成", chapterIndex);
        return result;
    }

    public Map<String, String> parseEventLine(String eventLine) {
        String content = eventLine.replaceAll("^\\|", "").replaceAll("\\|$", "").trim();
        String[] parts = content.split("\\s*\\|\\s*");
        if (parts.length < 7) return Map.of("raw", eventLine);
        return Map.of(
            "chapter", parts[0].trim(), "characters", parts[1].trim(),
            "coreEvent", parts[2].trim(), "mainLineRelevance", parts[3].trim(),
            "infoDensity", parts[4].trim(), "estDuration", parts[5].trim(),
            "emotionTags", parts[6].trim()
        );
    }
}
