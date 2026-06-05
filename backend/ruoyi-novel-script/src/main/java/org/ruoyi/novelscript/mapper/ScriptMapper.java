package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.ruoyi.novelscript.domain.Script;

import java.util.List;

/**
 * 剧本 Mapper
 *
 * @author ruoyi-ai
 */
@Mapper
public interface ScriptMapper extends BaseMapper<Script> {

    @Select("SELECT * FROM ns_script WHERE project_id = #{projectId} ORDER BY episode_num ASC")
    List<Script> selectByProjectId(Long projectId);

    @Select("SELECT * FROM ns_script WHERE project_id = #{projectId} AND episode_num = #{episodeNum}")
    Script selectByProjectAndEpisode(Long projectId, Integer episodeNum);
}
