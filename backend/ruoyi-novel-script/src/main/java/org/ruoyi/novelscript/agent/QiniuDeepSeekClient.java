package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 七牛云 DeepSeek V4 客户端
 * 完全照搬旧项目 QiniuAiClient 的调用方式 —— RestTemplate 裸调
 */
@Slf4j
@Component
public class QiniuDeepSeekClient {

    // 和旧项目 application-dev.yml 完全一致的配置
    private static final String BASE_URL = "https://api.qnaigc.com/v1";
    private static final String API_KEY  = "sk-28c8da4b315b409446f7332adadc8a3a118fac0c74cb097d0bce80d223c6499e";
    private static final String MODEL    = "deepseek/deepseek-v4-flash";

    private final RestTemplate restTemplate;
    private final ObjectMapper om;

    public QiniuDeepSeekClient(ObjectMapper om) {
        this.om = om;
        // 强制 UTF-8 编码，防止 Windows 中文版默认 GBK 导致乱码
        this.restTemplate = new RestTemplateBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(180))
            .messageConverters(new org.springframework.http.converter.StringHttpMessageConverter(java.nio.charset.StandardCharsets.UTF_8))
            .build();
    }

    /**
     * 调用 DeepSeek V4（和旧项目 QiniuAiClient.analyzeDiff 完全一致的 HTTP 请求方式）
     */
    public String chat(String systemPrompt, String userContent) {
        String apiUrl = BASE_URL + "/chat/completions";

        Map<String, Object> body = Map.of(
            "model", MODEL,
            "messages", new Object[] {
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userContent)
            },
            "max_tokens", 8192,
            "temperature", 0.7
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(API_KEY);

        long start = System.currentTimeMillis();
        try {
            ResponseEntity<String> resp = restTemplate.exchange(
                apiUrl, HttpMethod.POST,
                new HttpEntity<>(om.writeValueAsString(body), headers),
                String.class
            );
            JsonNode json = om.readTree(resp.getBody());
            String text = json.path("choices").get(0).path("message").path("content").asText();
            log.info("[QiniuDeepSeek] 调用成功, 耗时{}ms, 响应长度={}", System.currentTimeMillis() - start, text.length());
            return text;
        } catch (Exception e) {
            String msg = e.getMessage();
            // 提取 HTTP 响应体中的详细信息
            if (e instanceof org.springframework.web.client.HttpStatusCodeException hsce) {
                msg = "HTTP " + hsce.getStatusCode() + ": " + hsce.getResponseBodyAsString();
            }
            log.error("[QiniuDeepSeek] API调用失败 URL={}, model={}, error={}", apiUrl, MODEL, msg);
            throw new RuntimeException("QiniuDeepSeek error: " + (msg.length() > 300 ? msg.substring(0, 300) + "..." : msg), e);
        }
    }
}
