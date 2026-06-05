package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.agent.QiniuDeepSeekStreamingClient;
import org.ruoyi.novelscript.agent.ScriptGenerateAgent;
import org.ruoyi.novelscript.config.SkillConfig;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelCharacter;
import org.ruoyi.novelscript.domain.NovelEvent;
import org.ruoyi.novelscript.domain.Script;
import org.ruoyi.novelscript.mapper.ChapterMapper;
import org.ruoyi.novelscript.mapper.CharacterMapper;
import org.ruoyi.novelscript.mapper.EventMapper;
import org.ruoyi.novelscript.service.IScriptService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;
import java.util.stream.Collectors;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * 剧本管理 Controller（核心）
 * 对应 Toonflow /api/script/* 路由
 *
 * @author ruoyi-ai
 */
@RestController
@RequestMapping("/api/novel-script/script")
@RequiredArgsConstructor
public class ScriptController {

    private final IScriptService scriptService;
    private final QiniuDeepSeekStreamingClient streamingClient;
    private final SkillConfig skillConfig;
    private final ChapterMapper chapterMapper;
    private final CharacterMapper characterMapper;
    private final EventMapper eventMapper;

    /**
     * 生成剧本 - 核心接口
     * 请求体: {
     *   "projectId": 1,
     *   "episodeCount": 3,
     *   "config": { "totalEpisodes": 10, "episodeDuration": 120, "artStyle": "竖屏短剧" }
     * }
     */
    @PostMapping("/generate")
    public List<Script> generateScript(@RequestBody Map<String, Object> request) {
        Long projectId = Long.valueOf(request.get("projectId").toString());
        int episodeCount = Integer.parseInt(request.getOrDefault("episodeCount", "3").toString());
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) request.getOrDefault("config", Map.of());
        return scriptService.generateScript(projectId, episodeCount, config);
    }

    /** 获取项目所有剧本 */
    @GetMapping("/list/{projectId}")
    public List<Script> getScripts(@PathVariable Long projectId) {
        return scriptService.getScripts(projectId);
    }

    /** 获取单个剧本 */
    @GetMapping("/{scriptId}")
    public Script getScript(@PathVariable Long scriptId) {
        return scriptService.getScript(scriptId);
    }

    /** 更新剧本内容（在线编辑） */
    @PutMapping("/{scriptId}")
    public Script updateScript(@PathVariable Long scriptId, @RequestBody Map<String, String> request) {
        return scriptService.updateScript(scriptId, request.get("content"));
    }

    /** 导出YAML格式剧本 */
    @GetMapping("/export-yaml/{projectId}")
    public List<Map<String, Object>> exportYaml(@PathVariable Long projectId) {
        return scriptService.exportScriptYaml(projectId);
    }

    /** 导出纯文本剧本 */
    @GetMapping(value = "/export-text/{projectId}", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<byte[]> exportText(@PathVariable Long projectId) {
        String text = scriptService.exportScriptText(projectId);
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=script.txt")
            .contentType(MediaType.TEXT_PLAIN)
            .body(bytes);
    }

    /**
     * 提取角色信息
     */
    @PostMapping("/extract-characters")
    public String extractCharacters(@RequestBody Map<String, Object> request) {
        Long projectId = Long.valueOf(request.get("projectId").toString());
        scriptService.extractCharacters(projectId);
        return "角色提取完成";
    }

    /** 获取版本快照 */
    @GetMapping("/{scriptId}/snapshots")
    public List<Map<String, String>> getSnapshots(@PathVariable Long scriptId) {
        return scriptService.getSnapshots(scriptId);
    }

    /** 回滚到指定快照 */
    @PostMapping("/{scriptId}/rollback/{index}")
    public Script rollbackSnapshot(@PathVariable Long scriptId, @PathVariable int index) {
        return scriptService.rollbackSnapshot(scriptId, index);
    }

    /** SSE 流式生成剧本 */
    @PostMapping("/generate-stream")
    public SseEmitter generateStream(@RequestBody Map<String, Object> req) {
        Long projectId = Long.valueOf(req.get("projectId").toString());
        int epNum = Integer.parseInt(req.getOrDefault("episodeNum", "1").toString());
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) req.getOrDefault("config", Map.of());
        String strategy = (String) config.getOrDefault("strategy", "default");

        SseEmitter emitter = new SseEmitter(300000L); // 5分钟超时

        new Thread(() -> {
            try {
                List<NovelEvent> events = eventMapper.selectByProjectId(projectId);
                List<NovelCharacter> chars = characterMapper.selectByProjectId(projectId);
                int from = (epNum - 1) * events.size() / Integer.parseInt(req.getOrDefault("totalEpisodes", "3").toString());
                int to = Math.min(epNum * events.size() / Integer.parseInt(req.getOrDefault("totalEpisodes", "3").toString()), events.size());
                List<NovelEvent> epEvents = events.subList(from, to);
                Set<Long> chIds = epEvents.stream().map(NovelEvent::getChapterId).collect(Collectors.toSet());
                List<Chapter> chapters = chapterMapper.selectBatchIds(chIds);

                String skillName = switch (strategy) {
                    case "fast" -> "script_generate_fast";
                    case "faithful" -> "script_generate_faithful";
                    default -> "script_generate";
                };
                String skill = skillConfig.loadSkill(skillName);

                StringBuilder input = new StringBuilder();
                input.append(String.format("【配置】总%d集 每集%d秒\n【当前】第%d集\n",
                    req.getOrDefault("totalEpisodes", 3), config.getOrDefault("episodeDuration", 120), epNum));
                input.append("【事件】\n").append(epEvents.stream().map(e ->
                    String.format("- %s（%s，%ds）", e.getEventDesc(), e.getEmotionTags(), e.getEstDuration())
                ).collect(Collectors.joining("\n"))).append("\n\n");
                input.append("【原著】\n").append(chapters.stream().map(c ->
                    "第" + c.getChapterIndex() + "章 " + c.getChapterTitle() + "\n" + c.getChapterContent()
                ).collect(Collectors.joining("\n\n")));
                if (input.length() > 10000) input = new StringBuilder(input.substring(0, 10000) + "\n...(截断)");

                emitter.send(SseEmitter.event().name("start").data("开始生成第" + epNum + "集..."));
                StringBuilder full = new StringBuilder();
                streamingClient.streamChat(skill, input.toString(), chunk -> {
                    try { emitter.send(SseEmitter.event().name("chunk").data(chunk)); full.append(chunk); }
                    catch (Exception ignored) {}
                });
                emitter.send(SseEmitter.event().name("done").data(full.toString()));
                emitter.complete();
            } catch (Exception e) {
                try { emitter.send(SseEmitter.event().name("error").data(e.getMessage())); emitter.complete(); }
                catch (Exception ignored) {}
            }
        }).start();

        return emitter;
    }
}
