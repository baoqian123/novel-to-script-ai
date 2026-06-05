package org.ruoyi.novelscript.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.ruoyi.novelscript.domain.NovelCharacter;

import java.util.List;

/**
 * 角色 Mapper
 *
 * @author ruoyi-ai
 */
@Mapper
public interface CharacterMapper extends BaseMapper<NovelCharacter> {

    @Select("SELECT * FROM ns_character WHERE project_id = #{projectId}")
    List<NovelCharacter> selectByProjectId(Long projectId);
}
