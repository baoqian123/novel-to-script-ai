package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Delete;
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

    /** 查询项目所有剧本，同集号去重保留最新（按 create_time 倒序） */
    @Select("SELECT * FROM ns_script t1 " +
            "WHERE t1.project_id = #{projectId} " +
            "AND t1.id = (SELECT t2.id FROM ns_script t2 WHERE t2.project_id = t1.project_id AND t2.episode_num = t1.episode_num ORDER BY t2.create_time DESC LIMIT 1) " +
            "ORDER BY t1.create_time DESC")
    List<Script> selectByProjectId(Long projectId);

    @Select("SELECT * FROM ns_script WHERE project_id = #{projectId} AND episode_num = #{episodeNum}")
    Script selectByProjectAndEpisode(Long projectId, Integer episodeNum);

    /** 删除同集号旧记录（仅保留最新一条），用于生成前清理 */
    @Delete("DELETE FROM ns_script WHERE project_id = #{projectId} AND episode_num = #{episodeNum} " +
            "AND id NOT IN (SELECT id FROM (SELECT MAX(id) as id FROM ns_script WHERE project_id = #{projectId} AND episode_num = #{episodeNum}) AS tmp)")
    void deduplicateByEpisode(Long projectId, Integer episodeNum);
}
