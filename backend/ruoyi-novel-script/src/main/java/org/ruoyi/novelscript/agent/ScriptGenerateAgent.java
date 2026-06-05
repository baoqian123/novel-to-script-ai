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
        // 硬性约束：只输出简体国标常用汉字 + 标准中文标点，禁用生僻异体字、全角特殊符号、emoji、不可见字符
        sb.append("\n\n【硬性约束】只使用简体中文国标常用汉字（GB2312/GBK范围内的CJK统一汉字）和标准中文标点，不要输出任何生僻字、异体字、全角英文、emoji表情、私用区字符、零宽字符、控制字符。");
        String resp = sanitizeChinese(llm.chat(skill, sb.toString()));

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

    /**
     * 清洗 AI 输出：只保留简体中文常用字符，剔除生僻字/全角特殊符号/不可见控制字符
     * 从源头杜绝乱码方块
     */
    private static String sanitizeChinese(String text) {
        if (text == null || text.isEmpty()) return text;
        return text
            // 剔除除换行/回车/制表以外的所有控制字符 (0x00-0x1F 不含 \n\r\t)
            .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]", "")
            // 剔除零宽字符
            .replaceAll("[\\u200B-\\u200F\\uFEFF\\u2028\\u2029]", "")
            // 剔除全角特殊符号(保留中文标点)、私用区字符
            .replaceAll("[\\uE000-\\uF8FF\\uFFF0-\\uFFFF]", "")
            // 剔除无法渲染的 Unicode 补充平面字符（保留 CJK 扩展 A-G 区）
            .replaceAll("[^\\u0009\\u000A\\u000D\\u0020-\\u007E"       // 基本 ASCII + 控制(仅tab换行回车空格)
                + "\\u4E00-\\u9FFF"   // CJK 统一汉字
                + "\\u3400-\\u4DBF"   // CJK 扩展A
                + "\\u2000-\\u206F"   // 通用标点
                + "\\u3000-\\u303F"   // CJK 标点符号
                + "\\uFF00-\\uFFEF"   // 全角/半角形式
                + "\\uFE10-\\uFE1F"   // 竖排形式
                + "]", "");
    }
}
