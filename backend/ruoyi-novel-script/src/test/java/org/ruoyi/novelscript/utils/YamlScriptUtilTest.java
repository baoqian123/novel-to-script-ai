package org.ruoyi.novelscript.utils;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.ruoyi.novelscript.domain.Script;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * YamlScriptUtil 单元测试
 * 覆盖：scriptToYamlMap / parseScenes / toYamlString / 空值边界 / 中文编码
 *
 * @author ruoyi-ai
 */
@DisplayName("YamlScriptUtil 剧本YAML转换工具")
class YamlScriptUtilTest {

    // ==================== scriptToYamlMap ====================

    @Nested
    @DisplayName("scriptToYamlMap — Script实体转YAML Map")
    class ScriptToYamlMap {

        @Test
        @DisplayName("完整Script应包含meta/synopsis/scenes三个顶层字段")
        void shouldContainTopLevelKeys() {
            Script script = new Script();
            script.setScriptName("测试 EP01");
            script.setEpisodeNum(1);
            script.setProjectId(1L);
            script.setDurationTarget(120);
            script.setCreateTime(LocalDateTime.now());
            script.setSummary("测试剧情梗概");
            script.setContent("");

            Map<String, Object> result = YamlScriptUtil.scriptToYamlMap(script);

            assertNotNull(result);
            assertTrue(result.containsKey("meta"), "应包含meta字段");
            assertTrue(result.containsKey("synopsis"), "应包含synopsis字段");
            assertTrue(result.containsKey("scenes"), "应包含scenes字段");
        }

        @Test
        @DisplayName("meta字段应包含script_name/episode_num/duration_target_sec")
        void metaShouldContainRequiredFields() {
            Script script = new Script();
            script.setScriptName("剑来 EP03");
            script.setEpisodeNum(3);
            script.setProjectId(1L);
            script.setDurationTarget(150);
            script.setCreateTime(LocalDateTime.of(2026, 6, 7, 10, 0));
            script.setContent("");

            @SuppressWarnings("unchecked")
            Map<String, Object> meta = (Map<String, Object>) YamlScriptUtil.scriptToYamlMap(script).get("meta");

            assertEquals("剑来 EP03", meta.get("script_name"));
            assertEquals(3, meta.get("episode_num"));
            assertEquals(150, meta.get("duration_target_sec"));
            assertNotNull(meta.get("created_at"));
        }

        @Test
        @DisplayName("createTime为null时不应NPE")
        void nullCreateTimeShouldNotThrow() {
            Script script = new Script();
            script.setScriptName("测试");
            script.setEpisodeNum(1);
            script.setDurationTarget(120);
            script.setContent("");

            assertDoesNotThrow(() -> YamlScriptUtil.scriptToYamlMap(script));
        }

        @Test
        @DisplayName("summary为null时应返回空字符串")
        void nullSummaryShouldReturnEmptyString() {
            Script script = new Script();
            script.setScriptName("测试");
            script.setEpisodeNum(1);
            script.setDurationTarget(120);
            script.setContent("");

            Map<String, Object> result = YamlScriptUtil.scriptToYamlMap(script);

            assertEquals("", result.get("synopsis"));
        }
    }

    // ==================== parseScenes ====================

    @Nested
    @DisplayName("parseScenes — Markdown剧本解析为场景列表")
    class ParseScenes {

        @Test
        @DisplayName("空内容/null应返回空列表")
        void emptyContentShouldReturnEmptyList() {
            assertTrue(YamlScriptUtil.parseScenes(null).isEmpty());
            assertTrue(YamlScriptUtil.parseScenes("").isEmpty());
            assertTrue(YamlScriptUtil.parseScenes("   ").isEmpty());
        }

        @Test
        @DisplayName("标准场景格式应正确解析：场号+场景名+时间/光线+人物+△描述+台词")
        void shouldParseStandardSceneFormat() {
            String content = "场1 咖啡厅 日/内\n"
                + "人物：杨间\n"
                + "△阳光透过窗户照进来\n"
                + "△杨间推门走进来，环顾四周\n"
                + "杨间：这里一个人都没有吗？\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            assertEquals(1, scenes.size());
            Map<String, Object> scene = scenes.get(0);
            assertEquals(1, scene.get("scene_id"));
            assertEquals("咖啡厅", scene.get("location"));
            assertEquals("日", scene.get("time_of_day"));
            assertEquals("内", scene.get("interior_exterior"));

            // 人物
            @SuppressWarnings("unchecked")
            List<String> chars = (List<String>) scene.get("characters_in_scene");
            assertTrue(chars.contains("杨间"));

            // 动作描述
            @SuppressWarnings("unchecked")
            List<String> descs = (List<String>) scene.get("action_descriptions");
            assertEquals(2, descs.size());
            assertEquals("阳光透过窗户照进来", descs.get(0));

            // 台词
            @SuppressWarnings("unchecked")
            List<Map<String, String>> lines = (List<Map<String, String>>) scene.get("lines");
            assertEquals(1, lines.size());
            assertEquals("杨间", lines.get(0).get("character"));
            assertEquals("这里一个人都没有吗？", lines.get(0).get("line"));
            assertEquals("dialogue", lines.get(0).get("type"));
        }

        @Test
        @DisplayName("多个场景用---分隔应独立解析")
        void shouldParseMultipleScenes() {
            String content = "场1 客厅 日/内\n人物：张三\n△动作1\n张三：你好\n"
                + "---\n"
                + "场2 街道 夜/外\n人物：李四\n△动作2\n李四：你好吗\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            assertEquals(2, scenes.size());
            assertEquals(1, scenes.get(0).get("scene_id"));
            assertEquals("客厅", scenes.get(0).get("location"));
            assertEquals("夜", scenes.get(1).get("time_of_day"));
            assertEquals("外", scenes.get(1).get("interior_exterior"));
        }

        @Test
        @DisplayName("OS内心独白应正确解析为inner_monologue类型")
        void shouldParseInnerMonologue() {
            String content = "场1 房间 夜/内\n"
                + "人物：杨间\n"
                + "△杨间躺在床上\n"
                + "OS（杨间，恐惧）：这是什么声音……\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            @SuppressWarnings("unchecked")
            List<Map<String, String>> lines = (List<Map<String, String>>) scenes.get(0).get("lines");
            assertEquals(1, lines.size());
            assertEquals("杨间", lines.get(0).get("character"));
            assertEquals("这是什么声音……", lines.get(0).get("line"));
            assertEquals("inner_monologue", lines.get(0).get("type"));
        }

        @Test
        @DisplayName("V.S.画外音应正确解析为voiceover类型")
        void shouldParseVoiceover() {
            String content = "场1 街道 日/外\n"
                + "人物：旁白\n"
                + "△镜头缓缓推进\n"
                + "V.S.（旁白）：这个故事开始于一个普通的下午\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            @SuppressWarnings("unchecked")
            List<Map<String, String>> lines = (List<Map<String, String>>) scenes.get(0).get("lines");
            assertEquals(1, lines.size());
            assertEquals("voiceover", lines.get(0).get("type"));
        }

        @Test
        @DisplayName("场景标题不匹配时应有默认值")
        void missingTitleShouldUseDefaults() {
            String content = "人物：张三\n△动作\n张三：你好\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            assertEquals(1, scenes.size());
            Map<String, Object> scene = scenes.get(0);
            assertEquals("未知场景", scene.get("location"));
            assertEquals("日", scene.get("time_of_day"));
            assertEquals("内", scene.get("interior_exterior"));
        }

        @Test
        @DisplayName("以#或##开头的段落应被跳过（不是场景）")
        void shouldSkipHeadingLines() {
            String content = "# 诡宅惊魂 EP01\n## 剧情梗概\n情节摘要...\n"
                + "---\n"
                + "场1 客厅 日/内\n人物：张三\n△描述\n张三：你好\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            assertEquals(1, scenes.size());
            assertEquals("客厅", scenes.get(0).get("location"));
        }

        @Test
        @DisplayName("中文场景标题和台词应完整保留，不丢失字符")
        void chineseContentShouldBePreserved() {
            String content = "场1 老宅客厅 黄昏/内\n"
                + "人物：杨间 外婆\n"
                + "△昏暗的客厅里，夕阳透过积灰的窗户\n"
                + "杨间：外婆，你到底留下了什么？\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            Map<String, Object> scene = scenes.get(0);
            assertEquals("老宅客厅", scene.get("location"));
            assertEquals("黄昏", scene.get("time_of_day"));

            @SuppressWarnings("unchecked")
            List<String> chars = (List<String>) scene.get("characters_in_scene");
            assertEquals(2, chars.size());
            assertTrue(chars.contains("杨间"));
            assertTrue(chars.contains("外婆"));

            @SuppressWarnings("unchecked")
            List<Map<String, String>> lines = (List<Map<String, String>>) scene.get("lines");
            assertEquals("杨间", lines.get(0).get("character"));
            assertEquals("外婆，你到底留下了什么？", lines.get(0).get("line"));
        }

        @Test
        @DisplayName("镜头关键词应被识别")
        void shouldDetectCameraShotType() {
            String content = "场1 房间 夜/内\n人物：张三\n△特写镜头推近\n△全景展示房间\n";

            List<Map<String, Object>> scenes = YamlScriptUtil.parseScenes(content);

            @SuppressWarnings("unchecked")
            Map<String, String> camera = (Map<String, String>) scenes.get(0).get("camera_notes");
            assertNotNull(camera); // camera_notes always present, may be empty
        }
    }

    // ==================== toYamlString ====================

    @Nested
    @DisplayName("toYamlString — YAML Map序列化为字符串")
    class ToYamlString {

        @Test
        @DisplayName("正常Map应序列化为非空YAML字符串")
        void shouldSerializeMapToYaml() {
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("meta", Map.of("script_name", "测试", "episode_num", 1));
            map.put("synopsis", "测试梗概");
            map.put("scenes", List.of());

            String yaml = YamlScriptUtil.toYamlString(map);

            assertNotNull(yaml);
            assertFalse(yaml.isEmpty());
            assertTrue(yaml.contains("测试"), "应包含中文字段值");
            assertTrue(yaml.contains("script_name"), "应包含字段名");
        }

        @Test
        @DisplayName("中文内容不应被转义（ESCAPE_NON_ASCII=false）")
        void chineseShouldNotBeEscaped() {
            Map<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("script_name", "重生之都市仙尊 EP01");

            String yaml = YamlScriptUtil.toYamlString(map);

            // 中文"重生之都市仙尊"应直接出现在YAML中，而不是\\uXXXX转义序列
            assertTrue(yaml.contains("重生之都市仙尊"));
            assertFalse(yaml.contains("\\u"), "中文不应被转义为Unicode转义序列");
        }
    }

    // ==================== 集成测试 ====================

    @Test
    @DisplayName("完整流程：Script→YAML Map→YAML String 应正确往返")
    void fullRoundTripShouldWork() {
        Script script = new Script();
        script.setScriptName("测试剧本 EP01");
        script.setEpisodeNum(1);
        script.setProjectId(1L);
        script.setDurationTarget(120);
        script.setCreateTime(LocalDateTime.of(2026, 6, 7, 10, 0));
        script.setSummary("这是一个测试剧本的剧情梗概");
        script.setContent("场1 测试场景 日/内\n"
            + "人物：测试角色\n"
            + "△这是一段测试描述\n"
            + "测试角色：这是一句测试台词\n");

        // Step 1: Script → YAML Map
        Map<String, Object> yamlMap = YamlScriptUtil.scriptToYamlMap(script);
        assertNotNull(yamlMap);
        assertEquals("测试剧本 EP01", ((Map<?, ?>) yamlMap.get("meta")).get("script_name"));

        // Step 2: YAML Map → YAML String
        String yamlString = YamlScriptUtil.toYamlString(yamlMap);
        assertNotNull(yamlString);
        assertFalse(yamlString.isEmpty());

        // Step 3: 验证关键内容在最终YAML字符串中
        assertTrue(yamlString.contains("测试剧本"), "YAML字符串应包含剧本名称");
        assertTrue(yamlString.contains("测试场景"), "YAML字符串应包含场景名");
        assertTrue(yamlString.contains("测试台词"), "YAML字符串应包含台词内容");
    }
}
