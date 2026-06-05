package org.ruoyi.novelscript.agent;

import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.ruoyi.novelscript.domain.NovelEvent;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ScriptGenerateAgent {

    private final QiniuDeepSeekClient llm;
    private final SkillConfig skillConfig;

    public String generateStorySkeleton(List<NovelEvent> events, Map<String, Object> config) {
        String skill = skillConfig.loadSkill("script_generate_skeleton");
        String eventsText = events.stream().map(e -> String.format("| %s章 | %s | %s | %s | %s | %ds | %s |",
            e.getChapterId(), e.getCharactersInvolved(), e.getEventDesc(),
            e.getMainLineRelevance(), e.getInfoDensity(), e.getEstDuration(), e.getEmotionTags()))
            .collect(Collectors.joining("\n"));
        String input = String.format("【项目配置】\n- 总集数：%d集\n- 单集时长：%d秒\n- 风格：%s\n\n【事件表】\n%s\n\n请生成故事骨架。",
            config.getOrDefault("totalEpisodes", 10), config.getOrDefault("episodeDuration", 120),
            config.getOrDefault("artStyle", "竖屏短剧"), eventsText);
        return llm.chat(skill, input);
    }

    public ScriptResult generateOneEpisode(int epNum, String epTitle,
            List<NovelEvent> epEvents, List<Chapter> chapters, List<NovelCharacter> chars,
            Map<String, Object> config, String skeleton, String prevSummary) {
        String strategy = (String) config.getOrDefault("strategy", "default");
        String skillName = switch (strategy) {
            case "fast" -> "script_generate_fast";
            case "faithful" -> "script_generate_faithful";
            default -> "script_generate";
        };
        String skill = skillConfig.loadSkill(skillName);
        String eventsText = epEvents.stream().map(e -> String.format("- [%s章] %s（%s，%ds）",
            e.getChapterId(), e.getEventDesc(), e.getEmotionTags(), e.getEstDuration()))
            .collect(Collectors.joining("\n"));
        String charsText = chars.stream().map(c -> String.format("- %s（%s/%s）：%s",
            c.getName(), c.getGender(), c.getRoleType(), c.getAppearance()))
            .collect(Collectors.joining("\n"));
        String sourceText = chapters.stream()
            .map(c -> "=== 第" + c.getChapterIndex() + "章 " + c.getChapterTitle() + " ===\n" + c.getChapterContent())
            .collect(Collectors.joining("\n\n"));
        if (sourceText.length() > 15000) sourceText = sourceText.substring(0, 15000) + "\n...(截断)";

        StringBuilder sb = new StringBuilder();
        sb.append(String.format("【项目配置】\n- 总集数：%d\n- 单集时长：%d秒\n- 风格：%s\n\n",
            config.getOrDefault("totalEpisodes", 10), config.getOrDefault("episodeDuration", 120),
            config.getOrDefault("artStyle", "竖屏短剧")));
        sb.append(String.format("【当前】第%d集：%s\n\n", epNum, epTitle));
        if (prevSummary != null) sb.append("【上集摘要】\n").append(prevSummary).append("\n\n");
        sb.append("【事件】\n").append(eventsText).append("\n\n【角色】\n").append(charsText).append("\n\n");
        if (skeleton != null) sb.append("【骨架】\n").append(skeleton.length() > 2000 ? skeleton.substring(0, 2000) : skeleton).append("\n\n");
        sb.append("【原著】\n").append(sourceText);
        String resp = llm.chat(skill, sb.toString());

        ScriptResult r = new ScriptResult();
        r.episodeNum = epNum; r.episodeTitle = epTitle; r.fullContent = resp;
        if (resp.contains("剧情梗概")) { String[] parts = resp.split("---", 2); if (parts.length >= 2) { r.summary = parts[0].trim(); r.scriptBody = parts[1].trim(); } }
        if (r.summary == null) { r.summary = resp.length() > 300 ? resp.substring(0, 300) + "..." : resp; r.scriptBody = resp; }
        return r;
    }

    @Data
    public static class ScriptResult {
        private int episodeNum; private String episodeTitle;
        private String summary; private String scriptBody; private String fullContent;
    }
}
