package org.ruoyi.novelscript.service;

import org.ruoyi.novelscript.domain.Project;
import java.util.List;

/**
 * 项目服务接口
 *
 * @author ruoyi-ai
 */
public interface IProjectService {

    Project createProject(Project project);

    Project getProject(Long id);

    List<Project> listProjects();

    Project updateProject(Project project);

    void deleteProject(Long id);
}
