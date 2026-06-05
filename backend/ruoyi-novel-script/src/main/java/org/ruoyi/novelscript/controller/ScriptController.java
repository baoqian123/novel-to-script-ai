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
import org.ruoyi.novelscript.mapper.ScriptMapper;
import org.ruoyi.novelscript.service.IScriptService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletResponse;
import org.ruoyi.novelscript.utils.YamlScriptUtil;
import org.springframework.web.bind.annotation.*;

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
    private final ScriptMapper scriptMapper;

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

    /**
     * SSE 流式生成剧本。
     * 不使用 SseEmitter（Windows 中文 JDK 上 StringHttpMessageConverter 默认 GBK），
     * 直接写 OutputStream + UTF-8 字节，彻底根治乱码。
     */
    @PostMapping(value = "/generate-stream")
    public void generateStream(@RequestBody Map<String, Object> req, HttpServletResponse response) {
        Long projectId = Long.valueOf(req.get("projectId").toString());
        int epNum = Integer.parseInt(req.getOrDefault("episodeNum", "1").toString());
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) req.getOrDefault("config", Map.of());
        String strategy = (String) config.getOrDefault("strategy", "default");

        response.setContentType("text/event-stream");
        response.setCharacterEncoding("UTF-8");

        try {
            jakarta.servlet.ServletOutputStream out = response.getOutputStream();

            // 写 SSE 辅助方法：直接写 UTF-8 字节，绕过所有 Spring 编码层
            java.util.function.BiConsumer<String, String> sendSse = (event, data) -> {
                try {
                    StringBuilder sb = new StringBuilder();
                    if (event != null && !event.isEmpty()) sb.append("event:").append(event).append("\n");
                    sb.append("data:").append(data != null ? data : "").append("\n\n");
                    out.write(sb.toString().getBytes(StandardCharsets.UTF_8));
                    out.flush();
                } catch (Exception ignored) {}
            };

            List<NovelEvent> events = eventMapper.selectByProjectId(projectId);
            List<NovelCharacter> chars = characterMapper.selectByProjectId(projectId);
            int totalEps = Integer.parseInt(req.getOrDefault("totalEpisodes", "3").toString());
            int from = (epNum - 1) * events.size() / totalEps;
            int to = Math.min(epNum * events.size() / totalEps, events.size());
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
                totalEps, config.getOrDefault("episodeDuration", 120), epNum));
            input.append("【事件】\n").append(epEvents.stream().map(e ->
                String.format("- %s（%s，%ds）", e.getEventDesc(), e.getEmotionTags(), e.getEstDuration())
            ).collect(Collectors.joining("\n"))).append("\n\n");
            input.append("【原著】\n").append(chapters.stream().map(c ->
                "第" + c.getChapterIndex() + "章 " + c.getChapterTitle() + "\n" + c.getChapterContent()
            ).collect(Collectors.joining("\n\n")));
            if (input.length() > 10000) input = new StringBuilder(input.substring(0, 10000) + "\n...(截断)");
            input.append("\n\n【硬性约束】只使用简体中文国标常用汉字和标准中文标点。");

            sendSse.accept("start", "开始生成第" + epNum + "集...");
            StringBuilder full = new StringBuilder();
            streamingClient.streamChat(skill, input.toString(), chunk -> {
                String clean = chunk.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F\\u200B-\\u200F\\uFEFF\\u2028\\u2029\\uE000-\\uF8FF]", "");
                full.append(clean);
                sendSse.accept("chunk", clean);
            });
            sendSse.accept("done", full.toString());

            // 保存到数据库
            try {
                String content = full.toString();
                Script existingScript = scriptService.getScripts(projectId)
                    .stream().filter(s -> s.getEpisodeNum() != null && s.getEpisodeNum() == epNum)
                    .findFirst().orElse(null);
                if (existingScript != null) {
                    scriptService.updateScript(existingScript.getId(), content);
                } else {
                    Script newScript = new Script();
                    newScript.setProjectId(projectId);
                    newScript.setScriptName("第" + epNum + "集");
                    newScript.setEpisodeNum(epNum);
                    newScript.setContent(content);
                    newScript.setDurationTarget((Integer) config.getOrDefault("episodeDuration", 120));
                    newScript.setStatus("draft");
                    newScript.setFixCount(0);
                    newScript.setCreateTime(java.time.LocalDateTime.now());
                    newScript.setSnapshots("[]");
                    newScript.setContentYaml(YamlScriptUtil.toYamlString(YamlScriptUtil.scriptToYamlMap(newScript)));
                    scriptMapper.insert(newScript);
                }
            } catch (Exception ignored) {}
        } catch (Exception e) {
            try { response.sendError(500, e.getMessage()); } catch (Exception ignored) {}
        }
    }

    /** 智能润色单集剧本 */
    @PostMapping("/{scriptId}/polish")
    public Script polishScript(@PathVariable Long scriptId, @RequestBody Map<String, String> request) {
        String instruction = request.getOrDefault("instruction", "优化措辞，增强对白张力");
        return scriptService.polishScript(scriptId, instruction);
    }

    /** 导出 SRT 字幕 */
    @GetMapping(value = "/export-srt/{projectId}", produces = "text/plain;charset=UTF-8")
    public ResponseEntity<byte[]> exportSrt(@PathVariable Long projectId) {
        String srt = scriptService.exportSrt(projectId);
        byte[] bytes = srt.getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=subtitles.srt")
            .contentType(new MediaType("text", "plain", StandardCharsets.UTF_8))
            .body(bytes);
    }
}
