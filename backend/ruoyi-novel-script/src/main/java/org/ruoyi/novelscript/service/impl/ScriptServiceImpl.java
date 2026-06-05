package org.ruoyi.novelscript.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.agent.CharacterExtractAgent;
import org.ruoyi.novelscript.agent.ScriptGenerateAgent;
import org.ruoyi.novelscript.agent.ScriptReviewAgent;
import org.ruoyi.novelscript.domain.*;
import org.ruoyi.novelscript.mapper.*;
import org.ruoyi.novelscript.service.IScriptService;
import org.ruoyi.novelscript.utils.YamlScriptUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 剧本服务实现（最核心 Service）
 * 仿 Toonflow 三层Agent编排水线
 *
 * @author ruoyi-ai
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ScriptServiceImpl implements IScriptService {

    private final ScriptMapper scriptMapper;
    private final ChapterMapper chapterMapper;
    private final EventMapper eventMapper;
    private final CharacterMapper characterMapper;
    private final ProjectMapper projectMapper;
    private final ScriptGenerateAgent scriptAgent;
    private final CharacterExtractAgent characterAgent;
    private final ScriptReviewAgent reviewAgent;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public List<Script> generateScript(Long projectId, int episodeCount, Map<String, Object> config) {
        log.info("[Script] 开始生成剧本: projectId={}, episodeCount={}", projectId, episodeCount);

        Project project = projectMapper.selectById(projectId);
        if (project == null) throw new RuntimeException("项目不存在");

        // 1. 获取事件列表
        List<NovelEvent> allEvents = eventMapper.selectByProjectId(projectId);
        if (allEvents.isEmpty()) throw new RuntimeException("请先完成事件提取");

        // 2. 生成故事骨架（阶段1）
        String skeleton = scriptAgent.generateStorySkeleton(allEvents, config);
        log.info("[Script] 故事骨架生成完成, 长度={}字", skeleton.length());

        // 3. 获取角色列表
        List<NovelCharacter> characters = characterMapper.selectByProjectId(projectId);

        // 4. 按集分配事件并生成剧本（阶段3）
        int eventsPerEpisode = (int) Math.ceil((double) allEvents.size() / episodeCount);

        List<Script> scripts = new ArrayList<>();
        String previousSummary = null;

        for (int ep = 1; ep <= episodeCount; ep++) {
            int fromIdx = (ep - 1) * eventsPerEpisode;
            int toIdx = Math.min(ep * eventsPerEpisode, allEvents.size());
            List<NovelEvent> epEvents = allEvents.subList(fromIdx, toIdx);

            // 获取相关章节
            Set<Long> chapterIds = epEvents.stream().map(NovelEvent::getChapterId).collect(Collectors.toSet());
            List<Chapter> chapters = chapterMapper.selectBatchIds(chapterIds);

            // 生成单集剧本
            String epTitle = "第" + ep + "集";
            ScriptGenerateAgent.ScriptResult result = scriptAgent.generateOneEpisode(
                ep, epTitle, epEvents, chapters, characters, config, skeleton, previousSummary
            );

            // ===== 监督审核层（仿 Toonflow Supervision Layer）=====
            int targetDuration = (Integer) config.getOrDefault("episodeDuration", 120);
            ScriptReviewAgent.ReviewResult review = reviewAgent.review(
                result.getFullContent(), characters, chapters, targetDuration);
            String finalContent = review.getFinalContent();
            int fixCount = review.getFixCount();
            if (review.isHasIssues()) {
                log.info("[Script] 第{}集审核发现{}个问题，已自动修正{}处", ep,
                    review.getReviewReport().length() > 100 ? review.getReviewReport().substring(0, 100) + "..." : review.getReviewReport(), fixCount);
            } else {
                log.info("[Script] 第{}集审核通过", ep);
            }

            // 保存剧本
            Script script = new Script();
            script.setProjectId(projectId);
            script.setScriptName(result.getEpisodeTitle());
            script.setEpisodeNum(result.getEpisodeNum());
            script.setContent(finalContent);
            script.setSummary(result.getSummary());
            script.setDurationTarget(targetDuration);
            script.setStatus(fixCount > 0 ? "reviewed" : "draft");
            script.setFixCount(fixCount);
            script.setCreateTime(LocalDateTime.now());

            // 生成 YAML
            Map<String, Object> yamlMap = YamlScriptUtil.scriptToYamlMap(script);
            script.setContentYaml(YamlScriptUtil.toYamlString(yamlMap));

            scriptMapper.insert(script);
            scripts.add(script);

            previousSummary = result.getSummary();
            log.info("[Script] 第{}集生成完成", ep);
        }

        // 更新项目状态
        project.setStatus("script_generated");
        projectMapper.updateById(project);

        log.info("[Script] 全部剧本生成完成: projectId={}, count={}", projectId, scripts.size());
        return scripts;
    }

    @Override
    public List<Script> getScripts(Long projectId) {
        return scriptMapper.selectByProjectId(projectId);
    }

    @Override
    public Script getScript(Long scriptId) {
        return scriptMapper.selectById(scriptId);
    }

    @Override
    public Script updateScript(Long scriptId, String content) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null) throw new RuntimeException("剧本不存在");

        script.setContent(content);
        script.setStatus("reviewed");

        // 重新生成 YAML
        Map<String, Object> yamlMap = YamlScriptUtil.scriptToYamlMap(script);
        script.setContentYaml(YamlScriptUtil.toYamlString(yamlMap));

        scriptMapper.updateById(script);
        return script;
    }

    @Override
    public List<Map<String, Object>> exportScriptYaml(Long projectId) {
        List<Script> scripts = getScripts(projectId);
        return scripts.stream()
            .map(YamlScriptUtil::scriptToYamlMap)
            .collect(Collectors.toList());
    }

    @Override
    public String exportScriptText(Long projectId) {
        List<Script> scripts = getScripts(projectId);
        StringBuilder sb = new StringBuilder();
        for (Script script : scripts) {
            sb.append("=".repeat(50)).append("\n");
            sb.append(script.getScriptName()).append("\n");
            sb.append("=".repeat(50)).append("\n\n");
            sb.append(script.getContent()).append("\n\n");
        }
        return sb.toString();
    }

    @Override
    public void extractCharacters(Long projectId) {
        List<Chapter> chapters = chapterMapper.selectExtractedByProjectId(projectId);
        if (chapters.isEmpty()) throw new RuntimeException("请先完成事件提取");

        List<NovelCharacter> characters = characterAgent.extractCharacters(projectId, chapters);

        // 先删除旧角色
        characterMapper.delete(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<NovelCharacter>()
                .eq(NovelCharacter::getProjectId, projectId)
        );

        // 批量插入
        for (NovelCharacter c : characters) {
            characterMapper.insert(c);
        }
        log.info("[Script] 角色提取完成: projectId={}, count={}", projectId, characters.size());
    }
}
