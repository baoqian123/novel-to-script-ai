package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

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
 * 使用 HttpURLConnection 避免 RestTemplate 阻塞，逐行解析 SSE 事件
 */
@Slf4j
@Component
public class QiniuDeepSeekStreamingClient {

    private static final String URL = "https://api.qnaigc.com/v1/chat/completions";
    private static final String KEY = "sk-28c8da4b315b409446f7332adadc8a3a118fac0c74cb097d0bce80d223c6499e";
    private static final String MODEL = "deepseek/deepseek-v4-flash";

    private final ObjectMapper om = new ObjectMapper();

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
            conn.setRequestProperty("Content-Type", "application/json");
            conn.setRequestProperty("Authorization", "Bearer " + KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(180000);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.startsWith("data: ")) {
                        String data = line.substring(6);
                        if ("[DONE]".equals(data)) break;
                        try {
                            JsonNode json = om.readTree(data);
                            JsonNode delta = json.path("choices").get(0).path("delta").path("content");
                            if (!delta.isMissingNode()) {
                                onChunk.accept(delta.asText());
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
        } catch (Exception e) {
            log.error("[QiniuStream] 流式调用失败", e);
            onChunk.accept("\n[生成中断: " + e.getMessage() + "]");
        }
    }
}
