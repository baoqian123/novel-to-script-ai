package org.ruoyi.novelscript.agent;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 事件提取 Agent
 * 仿 Toonflow CleanNovel + event_extract Skill
 *
 * @author ruoyi-ai
 */
@Slf4j
@Component
public class EventExtractAgent {

    private final ChatModel chatModel;
    private final SkillConfig skillConfig;

    public EventExtractAgent(@Qualifier("novelScriptChatModel") ChatModel chatModel,
                             SkillConfig skillConfig) {
        this.chatModel = chatModel;
        this.skillConfig = skillConfig;
    }

    /**
     * 提取单章事件（仿 Toonflow processChapter）
     */
    public String extractChapterEvent(int chapterIndex, String chapterTitle, String chapterContent) {
        String eventSkill = skillConfig.loadSkill("event_extract");

        String userInput = String.format(
            "请根据以下小说章节内容生成事件摘要：\n" +
            "章节编号：%d\n章节标题：%s\n章节内容：\n%s",
            chapterIndex, chapterTitle, chapterContent
        );

        String response = chatModel.chat(
            List.of(
                SystemMessage.from(eventSkill),
                UserMessage.from(userInput)
            )
        ).aiMessage().text();

        log.info("[EventExtract] 章节{}事件提取完成", chapterIndex);
        return response;
    }

    /**
     * 解析事件行
     * 格式: | 第X章 {标题} | {角色} | {核心事件} | {主线关系} | {信息密度} | {预估集长} | {情绪强度} |
     */
    public Map<String, String> parseEventLine(String eventLine) {
        String content = eventLine.replaceAll("^\\|", "").replaceAll("\\|$", "").trim();
        String[] parts = content.split("\\s*\\|\\s*");
        if (parts.length < 7) {
            log.warn("[EventExtract] 事件行字段不足: {}", parts.length);
            return Map.of("raw", eventLine);
        }
        return Map.of(
            "chapter", parts[0].trim(),
            "characters", parts[1].trim(),
            "coreEvent", parts[2].trim(),
            "mainLineRelevance", parts[3].trim(),
            "infoDensity", parts[4].trim(),
            "estDuration", parts[5].trim(),
            "emotionTags", parts[6].trim()
        );
    }
}
