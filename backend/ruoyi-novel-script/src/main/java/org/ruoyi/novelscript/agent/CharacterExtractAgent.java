package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class CharacterExtractAgent {

    private final QiniuDeepSeekClient llm;
    private final SkillConfig skillConfig;
    private final ObjectMapper om;

    public List<NovelCharacter> extractCharacters(Long projectId, List<Chapter> chapters) {
        String skill = skillConfig.loadSkill("character_extract");
        String allText = chapters.stream()
            .map(c -> "第" + c.getChapterIndex() + "章 " + c.getChapterTitle() + "\n" + c.getChapterContent())
            .collect(Collectors.joining("\n\n---\n\n"));
        if (allText.length() > 30000) allText = allText.substring(0, 30000) + "\n...";
        try {
            String resp = llm.chat(skill, "请从以下小说内容中提取所有重要角色信息，输出JSON格式：\n\n" + allText);
            String json = extractJson(resp);
            List<Map<String, Object>> raw = om.readValue(json, new TypeReference<>() {});
            List<NovelCharacter> chars = new ArrayList<>();
            for (Map<String, Object> r : raw) {
                NovelCharacter c = new NovelCharacter();
                c.setProjectId(projectId);
                c.setName((String) r.get("name"));
                c.setGender((String) r.getOrDefault("gender", "unknown"));
                c.setAgeDesc((String) r.getOrDefault("ageDesc", ""));
                c.setAppearance((String) r.getOrDefault("appearance", ""));
                c.setPersonality((String) r.getOrDefault("personality", ""));
                c.setRoleType((String) r.getOrDefault("roleType", "supporting"));
                c.setPromptEn((String) r.getOrDefault("promptEn", ""));
                chars.add(c);
            }
            return chars;
        } catch (Exception e) { log.error("角色提取失败", e); return List.of(); }
    }

    private String extractJson(String s) { int a = s.indexOf("["), b = s.lastIndexOf("]"); return a >= 0 && b > a ? s.substring(a, b + 1) : "[]"; }
}
