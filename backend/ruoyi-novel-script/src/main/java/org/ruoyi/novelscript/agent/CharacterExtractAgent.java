package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 角色提取 Agent
 * 仿 Toonflow novel_character_extract Skill
 *
 * @author ruoyi-ai
 */
@Slf4j
@Component
public class CharacterExtractAgent {

    private final ChatModel chatModel;
    private final SkillConfig skillConfig;
    private final ObjectMapper objectMapper;

    public CharacterExtractAgent(@Qualifier("novelScriptChatModel") ChatModel chatModel,
                                 SkillConfig skillConfig,
                                 ObjectMapper objectMapper) {
        this.chatModel = chatModel;
        this.skillConfig = skillConfig;
        this.objectMapper = objectMapper;
    }

    public List<NovelCharacter> extractCharacters(Long projectId, List<Chapter> chapters) {
        String charSkill = skillConfig.loadSkill("character_extract");

        String allText = chapters.stream()
            .map(c -> "第" + c.getChapterIndex() + "章 " + c.getChapterTitle() + "\n" + c.getChapterContent())
            .collect(Collectors.joining("\n\n---\n\n"));

        if (allText.length() > 30000) {
            allText = allText.substring(0, 30000) + "\n\n...(后续章节已截断)";
        }

        String userInput = "请从以下小说内容中提取所有重要角色信息：\n\n" + allText +
            "\n\n请严格按照指令输出JSON格式的角色列表。";

        try {
            String response = chatModel.chat(
                List.of(
                    SystemMessage.from(charSkill),
                    UserMessage.from(userInput)
                )
            ).aiMessage().text();

            String json = extractJsonFromResponse(response);
            List<Map<String, Object>> rawList = objectMapper.readValue(json, new TypeReference<>() {});

            List<NovelCharacter> characters = new ArrayList<>();
            for (Map<String, Object> raw : rawList) {
                NovelCharacter c = new NovelCharacter();
                c.setProjectId(projectId);
                c.setName((String) raw.get("name"));
                c.setGender((String) raw.getOrDefault("gender", "unknown"));
                c.setAgeDesc((String) raw.getOrDefault("ageDesc", ""));
                c.setAppearance((String) raw.getOrDefault("appearance", ""));
                c.setPersonality((String) raw.getOrDefault("personality", ""));
                c.setRoleType((String) raw.getOrDefault("roleType", "supporting"));
                c.setPromptEn((String) raw.getOrDefault("promptEn", ""));
                characters.add(c);
            }
            log.info("[CharacterExtract] 提取到 {} 个角色", characters.size());
            return characters;
        } catch (Exception e) {
            log.error("[CharacterExtract] 角色提取失败", e);
            return List.of();
        }
    }

    private String extractJsonFromResponse(String response) {
        int start = response.indexOf("[");
        int end = response.lastIndexOf("]");
        if (start >= 0 && end > start) {
            return response.substring(start, end + 1);
        }
        return "[]";
    }
}
