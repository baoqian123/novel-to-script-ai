package org.ruoyi.novelscript.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.domain.Project;
import org.ruoyi.novelscript.mapper.ProjectMapper;
import org.ruoyi.novelscript.service.IProjectService;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 项目服务实现
 *
 * @author ruoyi-ai
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements IProjectService {

    private final ProjectMapper projectMapper;

    @Override
    public Project createProject(Project project) {
        project.setStatus("draft");
        project.setCreateTime(LocalDateTime.now());
        projectMapper.insert(project);
        log.info("[Project] 创建项目成功: id={}, name={}", project.getId(), project.getName());
        return project;
    }

    @Override
    public Project getProject(Long id) {
        return projectMapper.selectById(id);
    }

    @Override
    public List<Project> listProjects() {
        return projectMapper.selectList(
            new LambdaQueryWrapper<Project>().orderByDesc(Project::getCreateTime)
        );
    }

    @Override
    public Project updateProject(Project project) {
        projectMapper.updateById(project);
        return projectMapper.selectById(project.getId());
    }

    @Override
    public void deleteProject(Long id) {
        projectMapper.deleteById(id);
        log.info("[Project] 删除项目: id={}", id);
    }
}
