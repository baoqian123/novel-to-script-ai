package org.ruoyi.novelscript.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.agent.EventExtractAgent;
import org.ruoyi.novelscript.domain.Chapter;
import org.ruoyi.novelscript.domain.NovelEvent;
import org.ruoyi.novelscript.domain.Project;
import org.ruoyi.novelscript.mapper.ChapterMapper;
import org.ruoyi.novelscript.mapper.EventMapper;
import org.ruoyi.novelscript.mapper.ProjectMapper;
import org.ruoyi.novelscript.service.INovelService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 小说服务实现
 * 仿 Toonflow CleanNovel 的并发事件提取
 *
 * @author ruoyi-ai
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class NovelServiceImpl implements INovelService {

    private final ChapterMapper chapterMapper;
    private final ProjectMapper projectMapper;
    private final EventMapper eventMapper;
    private final EventExtractAgent eventExtractAgent;

    // 并发控制（七牛云免费版 RPM 限制，只用单线程避免 429）
    private final ExecutorService executor = Executors.newFixedThreadPool(1);

    @Override
    @Transactional
    public List<Chapter> importChapters(Long projectId, List<Map<String, Object>> chapterDataList) {
        if (chapterDataList == null || chapterDataList.isEmpty()) {
            log.warn("[Novel] 导入章节数据为空, projectId={}", projectId);
            return Collections.emptyList();
        }

        log.info("[Novel] 开始导入章节: projectId={}, count={}", projectId, chapterDataList.size());

        List<Chapter> chapters = new ArrayList<>();
        int index = getNextChapterIndex(projectId);

        for (Map<String, Object> data : chapterDataList) {
            String title = (String) data.getOrDefault("title", "第" + (index + 1) + "章");
            String content = (String) data.get("content");
            if (content == null || content.isBlank()) {
                log.warn("[Novel] 跳过空内容章节: {}", title);
                continue;
            }

            Chapter chapter = new Chapter();
            chapter.setProjectId(projectId);
            chapter.setChapterIndex(++index);
            chapter.setChapterTitle(title);
            chapter.setChapterContent(content);
            chapter.setCharCount(content.length());
            chapter.setEventState(0);
            chapter.setCreateTime(LocalDateTime.now());

            chapterMapper.insert(chapter);
            chapters.add(chapter);
            log.info("[Novel] 章节入库成功: projectId={}, index={}, title={}, charCount={}",
                projectId, chapter.getChapterIndex(), title, content.length());
        }

        // 更新项目总章节数
        Project project = projectMapper.selectById(projectId);
        if (project != null) {
            long total = chapterMapper.selectCount(
                new LambdaQueryWrapper<Chapter>().eq(Chapter::getProjectId, projectId)
            );
            project.setTotalChapters((int) total);
            projectMapper.updateById(project);
        }

        log.info("[Novel] 导入章节完成: projectId={}, count={}", projectId, chapters.size());
        return chapters;
    }

    @Override
    public List<Chapter> getChapters(Long projectId) {
        return chapterMapper.selectList(
            new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getProjectId, projectId)
                .orderByAsc(Chapter::getChapterIndex)
        );
    }

    @Override
    public Chapter getChapter(Long chapterId) {
        return chapterMapper.selectById(chapterId);
    }

    @Override
    public void extractEvents(Long projectId, List<Long> chapterIds) {
        List<Chapter> chapters;
        if (chapterIds == null || chapterIds.isEmpty()) {
            chapters = chapterMapper.selectByProjectId(projectId);
        } else {
            chapters = chapterMapper.selectBatchIds(chapterIds);
        }

        log.info("[Novel] 开始事件提取: projectId={}, chapterCount={}", projectId, chapters.size());

        // 设置为提取中状态
        for (Chapter ch : chapters) {
            ch.setEventState(0);
            chapterMapper.updateById(ch);
        }

        // 逐章提取事件（避免七牛云 RPM 限流 429）
        List<CompletableFuture<Void>> futures = new ArrayList<>();
        for (Chapter chapter : chapters) {
            futures.add(CompletableFuture.runAsync(() -> processOneChapter(chapter), executor));
            try { Thread.sleep(2000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        }

        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

        // 更新项目状态
        projectMapper.selectById(projectId);
        Project project = new Project();
        project.setId(projectId);
        project.setStatus("event_extracted");
        projectMapper.updateById(project);

        log.info("[Novel] 事件提取完成: projectId={}", projectId);
    }

    private void processOneChapter(Chapter chapter) {
        try {
            String eventLine = eventExtractAgent.extractChapterEvent(
                chapter.getChapterIndex(),
                chapter.getChapterTitle(),
                chapter.getChapterContent()
            );

            // 解析事件行
            Map<String, String> eventData = eventExtractAgent.parseEventLine(eventLine);

            // 保存事件数据到章节
            chapter.setEventData(eventLine);
            chapter.setEventState(1);
            chapterMapper.updateById(chapter);

            // 创建事件记录
            NovelEvent event = new NovelEvent();
            event.setChapterId(chapter.getId());
            event.setProjectId(chapter.getProjectId());
            event.setEventName(eventData.getOrDefault("coreEvent", "未知事件").substring(0, Math.min(50, eventData.getOrDefault("coreEvent", "").length())));
            event.setEventDesc(truncate(eventData.getOrDefault("coreEvent", eventLine), 500));
            event.setCharactersInvolved(truncate(eventData.getOrDefault("characters", ""), 100));
            // mainLineRelevance 截断到20字符，避免Data too long错误
            event.setMainLineRelevance(truncate(eventData.getOrDefault("mainLineRelevance", "medium"), 20));
            event.setInfoDensity(truncate(eventData.getOrDefault("infoDensity", "medium"), 10));
            event.setEmotionTags(eventData.getOrDefault("emotionTags", ""));
            event.setCreateTime(LocalDateTime.now());

            // 解析时长
            String durationStr = eventData.getOrDefault("estDuration", "30秒");
            try {
                event.setEstDuration(Integer.parseInt(durationStr.replaceAll("[^0-9]", "")));
            } catch (NumberFormatException e) {
                event.setEstDuration(30);
            }
            eventMapper.insert(event);

        } catch (Exception e) {
            log.error("[Novel] 章节{}事件提取失败", chapter.getChapterIndex(), e);
            chapter.setEventState(-1);
            String err = e.getMessage();
            chapter.setErrorReason(err != null && err.length() > 500 ? err.substring(0, 500) : err);
            chapterMapper.updateById(chapter);
        }
    }

    @Override
    public Map<String, Object> getEventProgress(Long projectId) {
        List<Chapter> chapters = getChapters(projectId);
        long total = chapters.size();
        long completed = chapters.stream().filter(c -> c.getEventState() == 1).count();
        long failed = chapters.stream().filter(c -> c.getEventState() == -1).count();
        long pending = total - completed - failed;

        return Map.of(
            "total", total,
            "completed", completed,
            "failed", failed,
            "pending", pending,
            "progress", total > 0 ? (completed * 100 / total) : 0
        );
    }

    private int getNextChapterIndex(Long projectId) {
        Chapter lastChapter = chapterMapper.selectOne(
            new LambdaQueryWrapper<Chapter>()
                .eq(Chapter::getProjectId, projectId)
                .orderByDesc(Chapter::getChapterIndex)
                .last("LIMIT 1")
        );
        return lastChapter != null ? lastChapter.getChapterIndex() : 0;
    }

    /** 截断字符串，防止数据库字段超长 */
    private String truncate(String str, int maxLen) {
        if (str == null) return null;
        return str.length() > maxLen ? str.substring(0, maxLen) : str;
    }
}
