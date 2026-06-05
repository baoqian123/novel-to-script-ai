package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.service.INovelService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 小说章节管理 Controller
 * 对应 Toonflow /api/novel/* 路由
 *
 * @author ruoyi-ai
 */
@RestController
@RequestMapping("/api/novel-script/novel")
@RequiredArgsConstructor
public class NovelController {

    private final INovelService novelService;

    /**
     * 批量导入章节
     * 请求体格式: { "projectId": 1, "chapters": [{ "title": "...", "content": "..." }, ...] }
     */
    @PostMapping("/import")
    public List<Chapter> importChapters(@RequestBody Map<String, Object> request) {
        Long projectId = Long.valueOf(request.get("projectId").toString());
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> chapters = (List<Map<String, Object>>) request.get("chapters");
        return novelService.importChapters(projectId, chapters);
    }

    /** 获取项目所有章节 */
    @GetMapping("/list/{projectId}")
    public List<Chapter> getChapters(@PathVariable Long projectId) {
        return novelService.getChapters(projectId);
    }

    /** 获取单个章节 */
    @GetMapping("/{chapterId}")
    public Chapter getChapter(@PathVariable Long chapterId) {
        return novelService.getChapter(chapterId);
    }

    /**
     * 触发事件提取
     * 请求体: { "projectId": 1, "chapterIds": [1,2,3] }  // chapterIds 可选，不传则全部提取
     */
    @PostMapping("/extract-events")
    public String extractEvents(@RequestBody Map<String, Object> request) {
        Long projectId = Long.valueOf(request.get("projectId").toString());
        @SuppressWarnings("unchecked")
        List<Integer> chapterIdInts = (List<Integer>) request.getOrDefault("chapterIds", null);
        List<Long> chapterIds = chapterIdInts != null ? chapterIdInts.stream().map(Long::valueOf).toList() : null;
        novelService.extractEvents(projectId, chapterIds);
        return "事件提取已触发，请稍后查询进度";
    }

    /** 查询事件提取进度 */
    @GetMapping("/event-progress/{projectId}")
    public Map<String, Object> getEventProgress(@PathVariable Long projectId) {
        return novelService.getEventProgress(projectId);
    }
}
