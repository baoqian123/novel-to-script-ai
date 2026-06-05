package org.ruoyi.novelscript.agent;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.ruoyi.novelscript.domain.NovelEvent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 剧本生成 Agent（核心）
 * 仿 Toonflow 三层Agent体系，简化为两阶段：
 * 阶段1：故事骨架 → 阶段2：逐集剧本编
 *
 * @author ruoyi-ai
 */
@Slf4j
@Component
public class ScriptGenerateAgent {

    private final ChatModel chatModel;
    private final SkillConfig skillConfig;

    public ScriptGenerateAgent(@Qualifier("novelScriptChatModel") ChatModel chatModel,
                               SkillConfig skillConfig) {
        this.chatModel = chatModel;
        this.skillConfig = skillConfig;
    }

    /**
     * 阶段1：生成故事骨架（仿 Toonflow script_execution_skeleton.md）
     */
    public String generateStorySkeleton(List<NovelEvent> events, Map<String, Object> config) {
        String skeletonSkill = skillConfig.loadSkill("script_generate_skeleton");

        String eventsText = events.stream()
            .map(e -> String.format("| 第%s章 | %s | %s | %s | %s | %d秒 | %s |",
                e.getChapterId(), e.getCharactersInvolved(), e.getEventDesc(),
                e.getMainLineRelevance(), e.getInfoDensity(), e.getEstDuration(), e.getEmotionTags()))
            .collect(Collectors.joining("\n"));

        String userInput = String.format(
            "【项目配置】\n- 总集数：%d集\n- 单集时长：%d秒\n- 风格：%s\n\n【事件表】\n%s\n\n请根据以上信息生成故事骨架。",
            config.getOrDefault("totalEpisodes", 10),
            config.getOrDefault("episodeDuration", 120),
            config.getOrDefault("artStyle", "竖屏短剧"),
            eventsText
        );

        String response = chatModel.chat(
            List.of(
                SystemMessage.from(skeletonSkill),
                UserMessage.from(userInput)
            )
        ).aiMessage().text();

        log.info("[ScriptAgent] 故事骨架生成完成, 长度={}字", response.length());
        return response;
    }

    /**
     * 阶段2：编写单集剧本（仿 Toonflow script_execution_script.md）
     */
    public ScriptResult generateOneEpisode(
            int episodeNum, String episodeTitle,
            List<NovelEvent> episodeEvents,
            List<Chapter> sourceChapters,
            List<NovelCharacter> characters,
            Map<String, Object> config,
            String skeletonContext,
            String previousSummary) {

        String scriptSkill = skillConfig.loadSkill("script_generate");

        String eventsText = episodeEvents.stream()
            .map(e -> String.format("- [%s章] %s（情绪：%s，%d秒）",
                e.getChapterId(), e.getEventDesc(), e.getEmotionTags(), e.getEstDuration()))
            .collect(Collectors.joining("\n"));

        String charsText = characters.stream()
            .map(c -> String.format("- %s（%s/%s）：%s",
                c.getName(), c.getGender(), c.getRoleType(), c.getAppearance()))
            .collect(Collectors.joining("\n"));

        String sourceText = sourceChapters.stream()
            .map(c -> String.format("=== 第%d章 %s ===\n%s", c.getChapterIndex(), c.getChapterTitle(), c.getChapterContent()))
            .collect(Collectors.joining("\n\n"));

        if (sourceText.length() > 15000) {
            sourceText = sourceText.substring(0, 15000) + "\n...(已截断)";
        }

        StringBuilder userInput = new StringBuilder();
        userInput.append(String.format(
            "【项目配置】\n- 总集数：%d集\n- 单集时长：%d秒\n- 风格：%s\n\n",
            config.getOrDefault("totalEpisodes", 10),
            config.getOrDefault("episodeDuration", 120),
            config.getOrDefault("artStyle", "竖屏短剧")
        ));
        userInput.append(String.format("【当前任务】第%d集：%s\n\n", episodeNum, episodeTitle));
        if (previousSummary != null) {
            userInput.append("【上一集摘要】\n").append(previousSummary).append("\n\n");
        }
        userInput.append("【本集事件】\n").append(eventsText).append("\n\n");
        userInput.append("【出场角色】\n").append(charsText).append("\n\n");
        if (skeletonContext != null) {
            // 截取骨架关键部分
            String shortSkeleton = skeletonContext.length() > 2000 ?
                skeletonContext.substring(0, 2000) + "\n...(骨架后续部分已省略)" : skeletonContext;
            userInput.append("【故事骨架(节选)】\n").append(shortSkeleton).append("\n\n");
        }
        userInput.append("【原著章节】\n").append(sourceText);

        String response = chatModel.chat(
            List.of(
                SystemMessage.from(scriptSkill),
                UserMessage.from(userInput.toString())
            )
        ).aiMessage().text();

        return parseScriptResponse(response, episodeNum, episodeTitle);
    }

    private ScriptResult parseScriptResponse(String response, int episodeNum, String episodeTitle) {
        ScriptResult result = new ScriptResult();
        result.setEpisodeNum(episodeNum);
        result.setEpisodeTitle(episodeTitle);
        result.setFullContent(response);

        // 分离梗概和正文
        if (response.contains("剧情梗概")) {
            String[] parts = response.split("---", 2);
            if (parts.length >= 2) {
                result.setSummary(parts[0].trim());
                result.setScriptBody(parts[1].trim());
            }
        }
        if (result.getSummary() == null) {
            result.setSummary(response.length() > 300 ? response.substring(0, 300) + "..." : response);
            result.setScriptBody(response);
        }
        return result;
    }

    @Data
    public static class ScriptResult {
        private int episodeNum;
        private String episodeTitle;
        private String summary;
        private String scriptBody;
        private String fullContent;
    }
}
