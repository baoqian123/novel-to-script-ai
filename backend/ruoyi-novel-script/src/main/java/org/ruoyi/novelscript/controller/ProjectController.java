package org.ruoyi.novelscript.controller;

import lombok.RequiredArgsConstructor;
import org.ruoyi.novelscript.domain.Project;
import org.ruoyi.novelscript.service.IProjectService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 项目管理 Controller
 * 对应 Toonflow /api/project/* 路由
 *
 * @author ruoyi-ai
 */
@RestController
@RequestMapping("/api/novel-script/project")
@RequiredArgsConstructor
public class ProjectController {

    private final IProjectService projectService;

    /** 创建项目 */
    @PostMapping
    public Project create(@RequestBody Project project) {
        return projectService.createProject(project);
    }

    /** 获取项目详情 */
    @GetMapping("/{id}")
    public Project get(@PathVariable Long id) {
        return projectService.getProject(id);
    }

    /** 获取项目列表 */
    @GetMapping("/list")
    public List<Project> list() {
        return projectService.listProjects();
    }

    /** 更新项目 */
    @PutMapping("/{id}")
    public Project update(@PathVariable Long id, @RequestBody Project project) {
        project.setId(id);
        return projectService.updateProject(project);
    }

    /** 删除项目 */
    @DeleteMapping("/{id}")
    public String delete(@PathVariable Long id) {
        projectService.deleteProject(id);
        return "ok";
    }
}
