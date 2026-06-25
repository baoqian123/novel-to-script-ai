package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.ruoyi.novelscript.domain.ChunkProgress;

/**
 * 分块进度 Mapper
 *
 * @author ruoyi-ai
 * @since v2.0.0
 */
@Mapper
public interface ChunkProgressMapper extends BaseMapper<ChunkProgress> {

    @Select("SELECT * FROM ns_chunk_progress WHERE project_id = #{projectId} ORDER BY create_time DESC LIMIT 1")
    ChunkProgress selectLatestByProjectId(Long projectId);

    @Select("SELECT * FROM ns_chunk_progress WHERE project_id = #{projectId} AND status = 'processing' LIMIT 1")
    ChunkProgress selectProcessingByProjectId(Long projectId);

    @Update("UPDATE ns_chunk_progress SET status = 'failed', error_message = #{errorMsg}, update_time = NOW() WHERE id = #{id}")
    int markFailed(Long id, String errorMsg);
}
