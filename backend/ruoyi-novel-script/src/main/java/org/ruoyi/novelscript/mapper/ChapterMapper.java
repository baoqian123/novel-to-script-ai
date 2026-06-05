package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.ruoyi.novelscript.domain.Chapter;

import java.util.List;

/**
 * 章节 Mapper
 *
 * @author ruoyi-ai
 */
@Mapper
public interface ChapterMapper extends BaseMapper<Chapter> {

    @Select("SELECT * FROM ns_chapter WHERE project_id = #{projectId} ORDER BY chapter_index ASC")
    List<Chapter> selectByProjectId(Long projectId);

    @Select("SELECT * FROM ns_chapter WHERE project_id = #{projectId} AND event_state = 1 ORDER BY chapter_index ASC")
    List<Chapter> selectExtractedByProjectId(Long projectId);
}
