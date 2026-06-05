package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.domain.Script;
import org.ruoyi.novelscript.service.IScriptService;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
}
