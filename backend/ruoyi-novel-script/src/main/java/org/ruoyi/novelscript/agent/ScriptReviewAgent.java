package org.ruoyi.novelscript.agent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 剧本监督审核 Agent
 * 仿 Toonflow 三层架构中的监督层（Supervision Layer）
 *
 * 审核规则：
 * ① 角色人设 vs 全局角色库是否冲突
 * ② 单场景总时长与目标 120s 误差是否超 ±20s
 * ③ 台词/画面是否脱离原小说剧情
 *
 * @author ruoyi-ai
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ScriptReviewAgent {

    private final QiniuDeepSeekClient llm;
    private final SkillConfig skillConfig;

    /**
     * 审核剧本，返回修正后的剧本和修正次数
     */
    public ReviewResult review(String scriptContent, List<NovelCharacter> characters,
                                List<Chapter> sourceChapters, int targetDurationSec) {
        String reviewSkill = skillConfig.loadSkill("script_review");

        String charsInfo = characters.stream()
            .map(c -> String.format("- %s(%s/%s): %s, 性格: %s",
                c.getName(), c.getGender(), c.getRoleType(), c.getAppearance(), c.getPersonality()))
            .collect(Collectors.joining("\n"));

        String sourceSummary = sourceChapters.stream()
            .map(ch -> String.format("第%d章 %s: %s",
                ch.getChapterIndex(), ch.getChapterTitle(),
                ch.getChapterContent() != null && ch.getChapterContent().length() > 200
                    ? ch.getChapterContent().substring(0, 200) + "..." : ch.getChapterContent()))
            .collect(Collectors.joining("\n\n"));

        String reviewPrompt = String.format(
            "## 待审核剧本\n\n%s\n\n" +
            "## 全局角色库（参考人设）\n\n%s\n\n" +
            "## 原始小说章节（剧情参考）\n\n%s\n\n" +
            "## 审核参数\n- 目标时长: %d秒\n- 允许误差: ±20秒\n\n" +
            "请按以下3条规则逐项审核，输出审核报告：\n" +
            "1. 角色人设是否与角色库冲突？\n" +
            "2. 场景时长是否在%d-%d秒范围内？\n" +
            "3. 台词/画面是否脱离原著剧情？\n\n" +
            "如果全部通过，输出 PASS。如果有问题，用 FIX 标记并给出修正后的剧本片段。",
            scriptContent, charsInfo, sourceSummary,
            targetDurationSec, targetDurationSec - 20, targetDurationSec + 20);

        String reviewResponse = llm.chat(reviewSkill, reviewPrompt);
        log.info("[ReviewAgent] 审核完成, 响应长度={}", reviewResponse.length());

        // 判断是否需要修正
        boolean hasIssues = reviewResponse.contains("FIX") || reviewResponse.contains("问题")
            || reviewResponse.contains("冲突") || reviewResponse.contains("不符");

        ReviewResult result = new ReviewResult();
        result.reviewReport = reviewResponse;
        result.hasIssues = hasIssues;
        result.originalContent = scriptContent;
        result.finalContent = scriptContent; // 默认不变

        if (hasIssues) {
            // 调用 LLM 进行修正
            String fixPrompt = String.format(
                "你是剧本修正助手。根据以下审核意见，修正剧本中的问题：\n\n" +
                "## 审核意见\n%s\n\n" +
                "## 原始剧本\n%s\n\n" +
                "## 角色库\n%s\n\n" +
                "## 原始小说\n%s\n\n" +
                "请输出修正后的完整剧本（保持原格式，只修改有问题的地方，修复数量控制在最小范围）。" +
                "修改处以 【AI修正：{原因}】 标注。",
                reviewResponse, scriptContent, charsInfo, sourceSummary);

            String fixSkill = skillConfig.loadSkill("script_generate"); // 复用剧本生成 Skill
            String fixedContent = llm.chat(fixSkill, fixPrompt);
            result.finalContent = fixedContent;
            result.fixCount = countFixes(fixedContent);
            log.info("[ReviewAgent] 自动修正 {} 处", result.fixCount);
        }

        return result;
    }

    private int countFixes(String content) {
        int count = 0;
        int idx = 0;
        while ((idx = content.indexOf("【AI修正", idx)) != -1) {
            count++;
            idx += 5;
        }
        return count;
    }

    @lombok.Data
    public static class ReviewResult {
        private String originalContent;
        private String finalContent;
        private String reviewReport;
        private boolean hasIssues;
        private int fixCount;
    }
}
