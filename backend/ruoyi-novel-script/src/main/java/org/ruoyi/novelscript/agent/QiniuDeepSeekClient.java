package org.ruoyi.novelscript.agent;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.Map;

/**
 * 七牛云 DeepSeek V4 客户端（批量调用）
 * API 配置从 application-novel-script.yml 读取，不硬编码密钥
 */
@Slf4j
@Component
public class QiniuDeepSeekClient {

    @Value("${novel-script.deepseek.api-url}")
    private String apiUrl;

    @Value("${novel-script.deepseek.api-key}")
    private String apiKey;

    @Value("${novel-script.deepseek.model}")
    private String model;

    private final RestTemplate restTemplate;
    private final ObjectMapper om;

    public QiniuDeepSeekClient(ObjectMapper om) {
        this.om = om;
        // JSON 中中文强制 Unicode 转义，全 ASCII 传输，杜绝目标 API 按 GBK 误解析
        this.om.getFactory().configure(
            com.fasterxml.jackson.core.json.JsonWriteFeature.ESCAPE_NON_ASCII.mappedFeature(), true);
        // 强制 UTF-8 编码，防止 Windows 中文版默认 GBK 导致乱码
        this.restTemplate = new RestTemplateBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(180))
            .messageConverters(new org.springframework.http.converter.StringHttpMessageConverter(
                java.nio.charset.StandardCharsets.UTF_8))
            .build();
    }

    /**
     * 调用 DeepSeek V4 进行对话
     */
    public String chat(String systemPrompt, String userContent) {
        Map<String, Object> body = Map.of(
            "model", model,
            "messages", new Object[] {
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userContent)
            },
            "max_tokens", 8192,
            "temperature", 0.7
        );

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setBearerAuth(apiKey);

        long start = System.currentTimeMillis();
        try {
            ResponseEntity<String> resp = restTemplate.exchange(
                apiUrl, HttpMethod.POST,
                new HttpEntity<>(om.writeValueAsString(body), headers),
                String.class
            );
            JsonNode json = om.readTree(resp.getBody());
            String text = json.path("choices").get(0).path("message").path("content").asText();
            log.info("[QiniuDeepSeek] 调用成功, 耗时{}ms, 响应长度={}", System.currentTimeMillis() - start,
                text.length());
            return text;
        } catch (Exception e) {
            String msg = e.getMessage();
            if (e instanceof org.springframework.web.client.HttpStatusCodeException hsce) {
                msg = "HTTP " + hsce.getStatusCode() + ": " + hsce.getResponseBodyAsString();
            }
            log.error("[QiniuDeepSeek] API调用失败 URL={}, model={}, error={}", apiUrl, model,
                msg.length() > 300 ? msg.substring(0, 300) + "..." : msg);
            throw new RuntimeException("QiniuDeepSeek error: " + msg, e);
        }
    }
}
