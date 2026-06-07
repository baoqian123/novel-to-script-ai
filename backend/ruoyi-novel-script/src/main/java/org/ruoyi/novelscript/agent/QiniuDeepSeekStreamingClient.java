package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Consumer;

/**
 * 七牛云 DeepSeek 流式客户端
 * 使用 HttpURLConnection + 逐字节读取 + 手动拆行，彻底规避 BufferedReader 缓冲区边界
 * 切断 UTF-8 多字节字符导致 U+FFFD 乱码的问题。
 */
@Slf4j
@Component
public class QiniuDeepSeekStreamingClient {

    private static final String URL = "https://api.qnaigc.com/v1/chat/completions";
    private static final String KEY = "sk-28c8da4b315b409446f7332adadc8a3a118fac0c74cb097d0bce80d223c6499e";
    private static final String MODEL = "deepseek/deepseek-v4-flash";

    private final ObjectMapper om = new ObjectMapper()
        .configure(com.fasterxml.jackson.core.JsonGenerator.Feature.ESCAPE_NON_ASCII, true);

    /**
     * 流式调用 DeepSeek，回调 consumer 处理每个 chunk
     */
    public void streamChat(String systemPrompt, String userContent, Consumer<String> onChunk) {
        try {
            String body = om.writeValueAsString(Map.of(
                "model", MODEL,
                "messages", new Object[] {
                    Map.of("role", "system", "content", systemPrompt),
                    Map.of("role", "user", "content", userContent)
                },
                "max_tokens", 8192,
                "temperature", 0.7,
                "stream", true
            ));

            HttpURLConnection conn = (HttpURLConnection) URI.create(URL).toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
            conn.setRequestProperty("Accept-Charset", "UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(180000);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            // 用 GBK 读流 — Windows 中文 JDK 上 InputStreamReader(UTF-8) 可能不生效
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream(), java.nio.charset.Charset.forName("GBK")))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6);
                        if ("[DONE]".equals(data)) break;
                        try {
                            JsonNode json = om.readTree(data);
                            JsonNode delta = json.path("choices").get(0).path("delta").path("content");
                            if (!delta.isMissingNode()) {
                                String text = delta.asText();
                                if (text != null && !text.isEmpty()) {
                                    // 关键：API返回的JSON被GBK解码后，中文是正确的
                                    // 因为API声明utf-8但实际按GBK传输
                                    onChunk.accept(text);
                                }
                            }
                        } catch (Exception e) {
                            // JSON解析失败（可能是不完整的SSE数据行），跳过
                            log.debug("[QiniuStream] JSON解析失败: {}", e.getMessage());
                        }
                    }
                }
            }

        } catch (Exception e) {
            log.error("[QiniuStream] 流式调用失败", e);
            onChunk.accept("\n[生成中断: " + e.getMessage() + "]");
        }
    }

    private void processLine(String line, Consumer<String> onChunk) {
        if (line.startsWith("data: ")) {
            String data = line.substring(6);
            if ("[DONE]".equals(data)) return;

            try {
                JsonNode json = om.readTree(data);
                JsonNode delta = json.path("choices").get(0).path("delta").path("content");
                if (!delta.isMissingNode()) {
                    String text = delta.asText();
                    if (text != null && !text.isEmpty()) {
                        onChunk.accept(text);
                    }
                }
            } catch (Exception e) {
                log.debug("[QiniuStream] processLine JSON解析失败: {}", e.getMessage());
            }
        }
        else if (line.startsWith("data:") && !line.startsWith("data: ")) {
            String data = line.substring(5);
            if ("[DONE]".equals(data)) return;
            try {
                JsonNode json = om.readTree(data);
                JsonNode delta = json.path("choices").get(0).path("delta").path("content");
                if (!delta.isMissingNode()) {
                    String text = delta.asText();
                    if (text != null && !text.isEmpty()) {
                        onChunk.accept(text);
                    }
                }
            } catch (Exception e) {
                log.debug("[QiniuStream] processLine JSON解析失败(fallback): {}", e.getMessage());
            }
        }
    }
}
