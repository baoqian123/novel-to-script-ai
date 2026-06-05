package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.Script;
import org.ruoyi.novelscript.mapper.ChapterMapper;
import org.ruoyi.novelscript.mapper.CharacterMapper;
import org.ruoyi.novelscript.mapper.EventMapper;
import org.ruoyi.novelscript.mapper.ScriptMapper;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/novel-script/stats")
@RequiredArgsConstructor
public class StatsController {

    private final ChapterMapper chapterMapper;
    private final CharacterMapper characterMapper;
    private final EventMapper eventMapper;
    private final ScriptMapper scriptMapper;

    @GetMapping("/{projectId}")
    public Map<String, Object> getStats(@PathVariable Long projectId) {
        List<Chapter> chapters = chapterMapper.selectByProjectId(projectId);
        List<Script> scripts = scriptMapper.selectByProjectId(projectId);
        int charCount = characterMapper.selectByProjectId(projectId).size();
        int eventCount = chapters.stream().filter(c -> c.getEventState() != null && c.getEventState() == 1)
            .mapToInt(c -> 1).sum();

        long totalSourceWords = chapters.stream().mapToLong(c -> c.getCharCount() != null ? c.getCharCount() : 0).sum();
        long totalScriptWords = scripts.stream().mapToLong(s -> s.getContent() != null ? s.getContent().length() : 0).sum();
        int totalFixes = scripts.stream().mapToInt(s -> s.getFixCount() != null ? s.getFixCount() : 0).sum();

        // 每集字数分布
        List<Map<String, Object>> epChart = scripts.stream().map(s -> Map.of(
            "name", (Object) s.getScriptName(),
            "words", (Object) (s.getContent() != null ? s.getContent().length() : 0),
            "fixes", (Object) (s.getFixCount() != null ? s.getFixCount() : 0)
        )).toList();

        return Map.of(
            "chapterCount", chapters.size(),
            "characterCount", charCount,
            "scriptCount", scripts.size(),
            "eventExtracted", eventCount,
            "totalSourceWords", totalSourceWords,
            "totalScriptWords", totalScriptWords,
            "totalFixes", totalFixes,
            "epChart", epChart
        );
    }
}
