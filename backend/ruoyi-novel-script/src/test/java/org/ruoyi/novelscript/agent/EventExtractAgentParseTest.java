package org.ruoyi.novelscript.agent;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * EventExtractAgent 事件解析逻辑单元测试
 * 只测 parseEventLine() 解析逻辑，不涉及 LLM 调用
 */
@DisplayName("EventExtractAgent 事件解析")
class EventExtractAgentParseTest {

    // parseEventLine 不依赖外部注入，直接 new 即可
    private final EventExtractAgent agent = new EventExtractAgent(null, null);

    @Test
    @DisplayName("标准管道分隔格式应正确解析7个字段")
    void shouldParseStandardPipeFormat() {
        String line = "| 第1章 老宅 | 杨间、外婆 | 继承老宅后听到诡异脚步声 | 强 | 高 | 60秒 | 恐怖+悬疑 |";

        Map<String, String> result = agent.parseEventLine(line);

        assertEquals("第1章 老宅", result.get("chapter"));
        assertEquals("杨间、外婆", result.get("characters"));
        assertEquals("继承老宅后听到诡异脚步声", result.get("coreEvent"));
        assertEquals("强", result.get("mainLineRelevance"));
        assertEquals("高", result.get("infoDensity"));
        assertEquals("60秒", result.get("estDuration"));
        assertEquals("恐怖+悬疑", result.get("emotionTags"));
    }

    @Test
    @DisplayName("不足7个字段应返回包含raw的Map")
    void shouldReturnRawWhenTooFewFields() {
        String line = "| 第1章 | 张三 | 一个事件 |";

        Map<String, String> result = agent.parseEventLine(line);

        assertTrue(result.containsKey("raw"), "不足7个字段应返回raw");
        assertEquals(line, result.get("raw"));
    }

    @Test
    @DisplayName("mainLineRelevance包含括号描述时应完整保留")
    void shouldPreserveMainLineRelevanceWithParentheses() {
        String line = "| 第2章 | 我 | 逃离老宅失败 | 强（主角被困，恐怖升级） | 中 | 40秒 | 冲突+恐怖 |";

        Map<String, String> result = agent.parseEventLine(line);

        assertEquals("强（主角被困，恐怖升级）", result.get("mainLineRelevance"));
    }

    @Test
    @DisplayName("AI返回格式不一致时不应崩溃")
    void shouldNotCrashOnMalformedLine() {
        assertDoesNotThrow(() -> agent.parseEventLine(""));
        assertDoesNotThrow(() -> agent.parseEventLine("只是一段普通文本"));
        assertDoesNotThrow(() -> agent.parseEventLine("| a | b | c | d | e | f | g | h | i |"));
    }
}
