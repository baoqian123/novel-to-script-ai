package org.ruoyi.novelscript.utils;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import com.fasterxml.jackson.dataformat.yaml.YAMLGenerator;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.novelscript.domain.Script;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 剧本 YAML 转换工具
 * 仿 Toonflow 的剧本结构化输出
 *
 * 将 Markdown 格式剧本转为 YAML 结构化数据
 * Schema 设计参考 docs/script-yaml-schema.md
 *
 * @author ruoyi-ai
 */
@Slf4j
public class YamlScriptUtil {

    private static final ObjectMapper yamlMapper = new ObjectMapper(
        new YAMLFactory()
            .disable(YAMLGenerator.Feature.WRITE_DOC_START_MARKER)
            .enable(YAMLGenerator.Feature.MINIMIZE_QUOTES)
            .disable(YAMLGenerator.Feature.SPLIT_LINES)       // 防止长文本被拆分
    );

    static {
        // 强制 UTF-8 编码，禁用 GBK/ASCII，防止中文变成转义序列或乱码
        yamlMapper.configure(com.fasterxml.jackson.core.json.JsonReadFeature.ALLOW_UNESCAPED_CONTROL_CHARS.mappedFeature(), true);
        yamlMapper.configure(com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII.mappedFeature(), false);
    }

    /**
     * 将 Script 实体转为 YAML 格式的结构化 Map
     */
    public static Map<String, Object> scriptToYamlMap(Script script) {
        Map<String, Object> yaml = new LinkedHashMap<>();

        // 头部信息
        yaml.put("meta", Map.of(
            "script_name", script.getScriptName(),
            "episode_num", script.getEpisodeNum(),
            "project_id", script.getProjectId(),
            "duration_target_sec", script.getDurationTarget(),
            "created_at", script.getCreateTime() != null ? script.getCreateTime().toString() : ""
        ));

        // 剧情梗概
        yaml.put("synopsis", script.getSummary() != null ? script.getSummary() : "");

        // 角色列表
        if (script.getCharactersJson() != null) {
            try {
                ObjectMapper jsonMapper = new ObjectMapper();
                List<?> characters = jsonMapper.readValue(script.getCharactersJson(), List.class);
                yaml.put("characters", characters);
            } catch (Exception e) {
                yaml.put("characters", List.of());
            }
        }

        // 场景列表 - 从正文解析
        List<Map<String, Object>> scenes = parseScenes(script.getContent());
        yaml.put("scenes", scenes);

        return yaml;
    }

    /**
     * 解析 Markdown 剧本中的场景
     * 场景格式: {场号} {场景名} {时间}/{光线}\n人物：{人物列表}\n△{描述}\n{台词}
     */
    public static List<Map<String, Object>> parseScenes(String content) {
        List<Map<String, Object>> scenes = new ArrayList<>();
        if (content == null || content.isBlank()) return scenes;

        // 按 --- 分割场景
        String[] parts = content.split("---");
        int sceneNum = 1;

        for (String part : parts) {
            String trimmed = part.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#") || trimmed.startsWith("##")) continue;

            Map<String, Object> scene = new LinkedHashMap<>();
            scene.put("scene_id", sceneNum);
            scene.put("scene_number", sceneNum + "-1");

            // 提取场景标题行 (格式: {场号} {场景名} {时间}/{光线})
            Pattern titlePattern = Pattern.compile("^(\\S+)\\s+(.+?)\\s+(.)/(.)", Pattern.MULTILINE);
            Matcher titleMatcher = titlePattern.matcher(trimmed);
            if (titleMatcher.find()) {
                scene.put("location", titleMatcher.group(2).trim());
                scene.put("time_of_day", titleMatcher.group(3).trim());
                scene.put("interior_exterior", titleMatcher.group(4).trim());
            } else {
                scene.put("location", "未知场景");
                scene.put("time_of_day", "日");
                scene.put("interior_exterior", "内");
            }

            // 提取人物列表
            Pattern charPattern = Pattern.compile("人物[:：]\\s*(.+)", Pattern.MULTILINE);
            Matcher charMatcher = charPattern.matcher(trimmed);
            List<String> characters = new ArrayList<>();
            if (charMatcher.find()) {
                String[] names = charMatcher.group(1).trim().split("[\\s,，、]+");
                characters.addAll(Arrays.asList(names));
            }
            scene.put("characters_in_scene", characters);

            // 提取场景描述（△开头）
            List<String> descriptions = new ArrayList<>();
            Pattern descPattern = Pattern.compile("^△(.+)", Pattern.MULTILINE);
            Matcher descMatcher = descPattern.matcher(trimmed);
            while (descMatcher.find()) {
                descriptions.add(descMatcher.group(1).trim());
            }
            scene.put("action_descriptions", descriptions);

            // 提取台词
            List<Map<String, String>> lines = new ArrayList<>();
            Pattern linePattern = Pattern.compile("^([^△：:].+?)[：:](.+)", Pattern.MULTILINE);
            Matcher lineMatcher = linePattern.matcher(trimmed);
            while (lineMatcher.find()) {
                String speaker = lineMatcher.group(1).trim();
                String dialogue = lineMatcher.group(2).trim();
                // 过滤掉非台词行
                if (!speaker.startsWith("人物") && !speaker.startsWith("OS") && !speaker.startsWith("V.S")) {
                    Map<String, String> line = new LinkedHashMap<>();
                    line.put("character", speaker);
                    line.put("line", dialogue);
                    line.put("type", "dialogue");
                    lines.add(line);
                }
            }

            // 提取OS/V.S.
            Pattern osPattern = Pattern.compile("^(OS|V\\.S\\.)[(（](.+?)[)）][：:]\\s*(.+)", Pattern.MULTILINE);
            Matcher osMatcher = osPattern.matcher(trimmed);
            while (osMatcher.find()) {
                Map<String, String> osLine = new LinkedHashMap<>();
                osLine.put("character", osMatcher.group(2).trim());
                osLine.put("line", osMatcher.group(3).trim());
                osLine.put("type", osMatcher.group(1).equals("OS") ? "inner_monologue" : "voiceover");
                lines.add(osLine);
            }
            scene.put("lines", lines);

            // 镜头建议
            Map<String, String> camera = new LinkedHashMap<>();
            Pattern shotPattern = Pattern.compile("(全景|中景|近景|特写|远景|跟踪|静止|推进|拉远|摇镜)", Pattern.MULTILINE);
            Matcher shotMatcher = shotPattern.matcher(trimmed);
            if (shotMatcher.find()) {
                camera.put("shot_type", shotMatcher.group(1));
            }
            scene.put("camera_notes", camera);

            scenes.add(scene);
            sceneNum++;
        }

        return scenes;
    }

    /**
     * 将 YAML Map 序列化为字符串
     */
    public static String toYamlString(Map<String, Object> yamlMap) {
        try {
            return yamlMapper.writeValueAsString(yamlMap);
        } catch (Exception e) {
            log.error("[YamlUtil] YAML序列化失败", e);
            return "";
        }
    }
}
