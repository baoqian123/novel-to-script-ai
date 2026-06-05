package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.ruoyi.novelscript.domain.NovelEvent;

import java.util.List;

/**
 * 事件 Mapper
 *
 * @author ruoyi-ai
 */
@Mapper
public interface EventMapper extends BaseMapper<NovelEvent> {

    @Select("SELECT * FROM ns_event WHERE project_id = #{projectId} ORDER BY id ASC")
    List<NovelEvent> selectByProjectId(Long projectId);

    @Select("SELECT * FROM ns_event WHERE chapter_id = #{chapterId}")
    List<NovelEvent> selectByChapterId(Long chapterId);
}
