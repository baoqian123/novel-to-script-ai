package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.service.INovelService;
import org.ruoyi.novelscript.service.IScriptService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 一键全流程
 * 提取事件 → 提取角色 → 生成剧本
 */
@RestController
@RequestMapping("/api/novel-script/workflow")
@RequiredArgsConstructor
public class NovelScriptWorkflowController {

    private final INovelService novelService;
    private final IScriptService scriptService;

    @PostMapping("/run")
    public Map<String, Object> run(@RequestBody Map<String, Object> req) {
        Long projectId = Long.valueOf(req.get("projectId").toString());
        int episodes = Integer.parseInt(req.getOrDefault("episodeCount", "3").toString());
        @SuppressWarnings("unchecked")
        Map<String, Object> config = (Map<String, Object>) req.getOrDefault("config", Map.of());

        // 1. 提取事件
        novelService.extractEvents(projectId, null);

        // 2. 提取角色
        scriptService.extractCharacters(projectId);

        // 3. 生成剧本
        var scripts = scriptService.generateScript(projectId, episodes, config);

        return Map.of("success", true, "scriptCount", scripts.size());
    }
}
