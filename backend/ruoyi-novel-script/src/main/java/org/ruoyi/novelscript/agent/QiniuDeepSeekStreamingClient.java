package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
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
            conn.setRequestProperty("Content-Type", "application/json;charset=UTF-8");
            conn.setRequestProperty("Accept-Charset", "UTF-8");
            conn.setRequestProperty("Authorization", "Bearer " + KEY);
            conn.setDoOutput(true);
            conn.setConnectTimeout(10000);
            conn.setReadTimeout(180000);

            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }

            // ===== 核心修复：逐字节读取 + 手动拆行，避免 BufferedReader 缓冲区切断多字节字符 =====
            readStreamSafely(conn.getInputStream(), onChunk);

        } catch (Exception e) {
            log.error("[QiniuStream] 流式调用失败", e);
            onChunk.accept("\n[生成中断: " + e.getMessage() + "]");
        }
    }

    /**
     * 逐字节读取 HTTP 响应，手动累积到完整一行才解码。
     * 这避免了 BufferedReader 内部 CharsetDecoder 在缓冲区边界
     * 遇到不完整多字节序列时填入 U+FFFD 的问题。
     */
    private void readStreamSafely(InputStream is, Consumer<String> onChunk) throws Exception {
        // 用严格 UTF-8 解码器：遇到非法字节抛异常，避免静默替换为 U+FFFD
        CharsetDecoder strictDecoder = StandardCharsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT);

        ByteArrayOutputStream lineBuffer = new ByteArrayOutputStream();

        byte[] buf = new byte[4096];
        int bytesRead;
        while ((bytesRead = is.read(buf)) != -1) {
            for (int i = 0; i < bytesRead; i++) {
                byte b = buf[i];

                if (b == '\n') {
                    // 完整一行，用严格解码器解码
                    byte[] lineBytes = lineBuffer.toByteArray();
                    lineBuffer.reset();

                    if (lineBytes.length == 0) continue;

                    // 去掉末尾的 \r
                    int len = lineBytes.length;
                    if (len > 0 && lineBytes[len - 1] == '\r') len--;

                    String line;
                    try {
                        // 先用严格解码器
                        line = strictDecoder.decode(java.nio.ByteBuffer.wrap(lineBytes, 0, len)).toString();
                    } catch (Exception decodeErr) {
                        // 严格解码失败 → 用容错模式（REPLACE），同时记录日志
                        log.warn("[QiniuStream] UTF-8 严格解码失败(字节数={}), 回退容错模式: {}",
                            len, decodeErr.getMessage());
                        line = new String(lineBytes, 0, len, StandardCharsets.UTF_8);
                    }

                    processLine(line, onChunk);
                } else {
                    lineBuffer.write(b);
                }
            }
        }

        // 处理最后一行（没有 \n 结尾的情况）
        if (lineBuffer.size() > 0) {
            byte[] lineBytes = lineBuffer.toByteArray();
            String line = new String(lineBytes, StandardCharsets.UTF_8);
            processLine(line, onChunk);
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
            } catch (Exception ignored) {}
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
            } catch (Exception ignored) {}
        }
    }
}
