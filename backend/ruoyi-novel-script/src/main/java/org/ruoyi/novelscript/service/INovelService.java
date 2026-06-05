package org.ruoyi.novelscript.service;

import org.ruoyi.novelscript.domain.Chapter;
import java.util.List;
import java.util.Map;

/**
 * 小说章节服务接口
 *
 * @author ruoyi-ai
 */
public interface INovelService {

    /** 批量导入章节 */
    List<Chapter> importChapters(Long projectId, List<Map<String, Object>> chapterDataList);

    /** 获取项目所有章节 */
    List<Chapter> getChapters(Long projectId);

    /** 获取单个章节 */
    Chapter getChapter(Long chapterId);

    /** 触发事件提取（一章或多章） */
    void extractEvents(Long projectId, List<Long> chapterIds);

    /** 获取事件提取进度 */
    Map<String, Object> getEventProgress(Long projectId);
}
