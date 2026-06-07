package org.ruoyi.novelscript.service;

import org.ruoyi.novelscript.domain.Script;
import java.util.List;
import java.util.Map;

/**
 * 剧本服务接口
 *
 * @author ruoyi-ai
 */
public interface IScriptService {

    /** 生成剧本 - 核心方法 */
    List<Script> generateScript(Long projectId, int episodeCount, Map<String, Object> config);

    /** 获取项目所有剧本 */
    List<Script> getScripts(Long projectId);

    /** 获取单个剧本 */
    Script getScript(Long scriptId);

    /** 更新剧本内容 */
    Script updateScript(Long scriptId, String content);

    /** 导出剧本为YAML */
    List<Map<String, Object>> exportScriptYaml(Long projectId);

    /** 导出剧本为纯文本 */
    String exportScriptText(Long projectId);

    /** 提取角色信息 */
    void extractCharacters(Long projectId);

    /** 获取快照 */
    List<Map<String, String>> getSnapshots(Long scriptId);

    /** 回滚快照 */
    Script rollbackSnapshot(Long scriptId, int index);

    /** 智能润色单集剧本 */
    Script polishScript(Long scriptId, String instruction);

    /** 导出 SRT 字幕 */
    String exportSrt(Long projectId);
}
