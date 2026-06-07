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
    private final org.ruoyi.novelscript.agent.QiniuDeepSeekClient llmClient;
    private final org.ruoyi.novelscript.config.SkillConfig skillConfig;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public List<Script> generateScript(Long projectId, int targetTotalEpisodes, Map<String, Object> config) {
        log.info("[Script] 开始生成剧本: projectId={}, targetTotal={}", projectId, targetTotalEpisodes);

        Project project = projectMapper.selectById(projectId);
        if (project == null) throw new RuntimeException("项目不存在");

        // 1. 获取事件列表
        List<NovelEvent> allEvents = eventMapper.selectByProjectId(projectId);
        if (allEvents.isEmpty()) throw new RuntimeException("请先完成事件提取");

        // 2. 检查已有剧本，增量生成。同集号去重：只保留最新一条
        List<Script> existingScripts = scriptMapper.selectByProjectId(projectId);
        int startEp = existingScripts.isEmpty() ? 1 : existingScripts.stream().mapToInt(Script::getEpisodeNum).max().orElse(0) + 1;
        if (startEp > targetTotalEpisodes) {
            log.info("[Script] 所有集数已生成完毕，跳过");
            return existingScripts;
        }
        // 先清空待生成的集号（如果有旧记录），防止重复
        for (int ep = startEp; ep <= targetTotalEpisodes; ep++) {
            Script oldScript = scriptMapper.selectByProjectAndEpisode(projectId, ep);
            if (oldScript != null) {
                scriptMapper.deleteById(oldScript.getId());
                log.info("[Script] 删除第{}集旧记录，准备重新生成", ep);
            }
        }
        // 重新加载去重后的列表
        existingScripts = scriptMapper.selectByProjectId(projectId);
        log.info("[Script] 增量生成: 已有{}集, 从第{}集开始, 目标{}集", existingScripts.size(), startEp, targetTotalEpisodes);

        // 3. 生成故事骨架（已有剧本则复用，避免重复调用 LLM）
        String skeleton;
        if (existingScripts.isEmpty()) {
            skeleton = scriptAgent.generateStorySkeleton(allEvents, config);
            log.info("[Script] 故事骨架生成完成, 长度={}字", skeleton.length());
        } else {
            skeleton = null; // 增量时不重新生成骨架
            log.info("[Script] 增量模式，复用已有骨架");
        }

        // 4. 获取角色列表
        List<NovelCharacter> characters = characterMapper.selectByProjectId(projectId);

        // 5. 按集分配事件并生成剧本
        int eventsPerEpisode = (int) Math.ceil((double) allEvents.size() / targetTotalEpisodes);

        List<Script> scripts = new ArrayList<>(existingScripts);
        String previousSummary = existingScripts.isEmpty() ? null : existingScripts.get(existingScripts.size() - 1).getSummary();

        for (int ep = startEp; ep <= targetTotalEpisodes; ep++) {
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
            script.setSnapshots("[]"); // 初始化空快照数组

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
        // 存快照
        String oldSnaps = script.getSnapshots();
        List<Map<String, String>> snaps = new java.util.ArrayList<>();
        if (oldSnaps != null && !oldSnaps.isEmpty()) {
            try { snaps = objectMapper.readValue(oldSnaps, new com.fasterxml.jackson.core.type.TypeReference<>() {}); } catch (Exception e) { log.warn("[Script] 快照解析失败，重建空列表"); }
        }
        // 保存时记录的是旧内容（更新前的内容），作为快照
        snaps.add(0, Map.of("time", LocalDateTime.now().toString(), "content", script.getContent()));
        // 上限20条，超出删除最早旧版本
        if (snaps.size() > 20) {
            snaps = snaps.subList(0, 20);
        }
        try { script.setSnapshots(objectMapper.writeValueAsString(snaps)); } catch (Exception e) {}
        script.setContent(content);
        script.setStatus("reviewed");
        script.setUpdateTime(LocalDateTime.now());
        // 重新生成 YAML
        Map<String, Object> yamlMap = YamlScriptUtil.scriptToYamlMap(script);
        script.setContentYaml(YamlScriptUtil.toYamlString(yamlMap));
        scriptMapper.updateById(script);
        return script;
    }

    /** 获取版本快照列表（已按时间倒序，最新在最前） */
    public List<Map<String, String>> getSnapshots(Long scriptId) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null) return List.of();
        String json = script.getSnapshots();
        if (json == null || json.isEmpty()) return List.of();
        try {
            List<Map<String, String>> snaps = objectMapper.readValue(json, new com.fasterxml.jackson.core.type.TypeReference<>() {});
            // 按时间倒序排序
            snaps.sort((a, b) -> b.getOrDefault("time", "").compareTo(a.getOrDefault("time", "")));
            return snaps;
        } catch (Exception e) { return List.of(); }
    }

    /** 回滚到指定快照 */
    public Script rollbackSnapshot(Long scriptId, int snapshotIndex) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null) throw new RuntimeException("剧本不存在");
        var snaps = getSnapshots(scriptId);
        if (snapshotIndex < 0 || snapshotIndex >= snaps.size()) throw new RuntimeException("快照不存在");
        script.setContent(snaps.get(snapshotIndex).get("content"));
        script.setStatus("reviewed");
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

    @Override
    public Script polishScript(Long scriptId, String instruction) {
        Script script = scriptMapper.selectById(scriptId);
        if (script == null) throw new RuntimeException("剧本不存在");
        if (script.getContent() == null || script.getContent().isBlank())
            throw new RuntimeException("剧本内容为空，请先生成剧本");

        // 加载润色 skill
        String skill = skillConfig.loadSkill("script_polish");
        if (skill.isEmpty()) {
            skill = "你是一位资深短剧编剧。请根据用户的润色要求优化以下剧本，保持剧情结构不变，只改进文字表达、对白节奏和情绪张力。";
        }

        String input = String.format(
            "【润色要求】%s\n\n【原剧本】\n%s",
            instruction, script.getContent()
        );

        // 存快照（润色前的内容）
        String oldSnaps = script.getSnapshots();
        List<Map<String, String>> snaps = new java.util.ArrayList<>();
        if (oldSnaps != null && !oldSnaps.isEmpty()) {
            try { snaps = objectMapper.readValue(oldSnaps, new com.fasterxml.jackson.core.type.TypeReference<>() {}); }
            catch (Exception e) {
                log.warn("[Script] 快照JSON反序列化失败，重建空列表: {}", e.getMessage());
            }
        }
        snaps.add(0, Map.of("time", LocalDateTime.now().toString(), "content", script.getContent(), "label", "润色前"));
        if (snaps.size() > 20) snaps = snaps.subList(0, 20);
        try { script.setSnapshots(objectMapper.writeValueAsString(snaps)); } catch (Exception e) {
            log.warn("[Script] 快照JSON序列化失败: {}", e.getMessage());
        }

        // 调用 LLM 润色
        String result = llmClient.chat(skill, input);

        script.setContent(result);
        script.setStatus("reviewed");
        script.setUpdateTime(LocalDateTime.now());
        Map<String, Object> yamlMap = YamlScriptUtil.scriptToYamlMap(script);
        script.setContentYaml(YamlScriptUtil.toYamlString(yamlMap));
        scriptMapper.updateById(script);
        return script;
    }

    @Override
    public String exportSrt(Long projectId) {
        List<Script> scripts = scriptMapper.selectByProjectId(projectId);
        if (scripts.isEmpty()) return "";

        StringBuilder srt = new StringBuilder();
        int seq = 1;

        for (Script script : scripts) {
            int durationPerScene = script.getDurationTarget() != null ? script.getDurationTarget() : 120;
            String content = script.getContent();
            if (content == null || content.isBlank()) continue;

            // 提取台词行：匹配 "角色名：台词内容" 或 "角色名: 台词内容"
            java.util.regex.Pattern lineP = java.util.regex.Pattern.compile(
                "^([^△#\\-\\s<].+?)[：:](.+)", java.util.regex.Pattern.MULTILINE);
            java.util.regex.Matcher m = lineP.matcher(content);

            List<String[]> dialogues = new java.util.ArrayList<>();
            while (m.find()) {
                String speaker = m.group(1).trim();
                String line = m.group(2).trim();
                if (!speaker.startsWith("人物") && !speaker.startsWith("OS") && !speaker.startsWith("V.S")
                    && speaker.length() < 10 && line.length() > 1) {
                    dialogues.add(new String[]{speaker, line});
                }
            }

            if (dialogues.isEmpty()) continue;

            // 自动分配时间轴：按对白数量均分单集时长
            int totalMs = durationPerScene * 1000;
            int perLineMs = totalMs / dialogues.size();

            for (int i = 0; i < dialogues.size(); i++) {
                String[] d = dialogues.get(i);
                int startMs = i * perLineMs;
                int endMs = (i == dialogues.size() - 1) ? totalMs : (i + 1) * perLineMs;

                srt.append(seq++).append("\n");
                srt.append(formatSrtTime(startMs)).append(" --> ").append(formatSrtTime(endMs)).append("\n");
                srt.append(d[0]).append("：").append(d[1]).append("\n\n");
            }

            // 集间分隔
            srt.append(seq++).append("\n");
            srt.append(formatSrtTime(totalMs)).append(" --> ").append(formatSrtTime(totalMs + 2000)).append("\n");
            srt.append("【").append(script.getScriptName()).append(" 完】").append("\n\n");
        }

        return srt.toString();
    }

    /** 毫秒 → SRT 时间格式: HH:MM:SS,mmm */
    private String formatSrtTime(int totalMs) {
        int h = totalMs / 3600000;
        int m = (totalMs % 3600000) / 60000;
        int s = (totalMs % 60000) / 1000;
        int ms = totalMs % 1000;
        return String.format("%02d:%02d:%02d,%03d", h, m, s, ms);
    }
}
