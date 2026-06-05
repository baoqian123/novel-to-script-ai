package org.ruoyi.novelscript.config;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import lombok.extern.slf4j.Slf4j;
import org.ruoyi.common.chat.domain.bo.chat.ChatModelBo;
import org.ruoyi.common.chat.domain.vo.chat.ChatModelVo;
import org.ruoyi.common.chat.service.chat.IChatModelService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;

/**
 * AI模型配置
 * 从 ruoyi-chat 模型管理（chat_model 表）读取 DeepSeek 配置
 *
 * @author ruoyi-ai
 */
@Slf4j
@Configuration
public class NovelScriptModelConfig {

    /** 优先匹配的模型名 */
    private static final String PREFERRED_MODEL = "deepseek-v4-flash";

    private static final Duration TIMEOUT = Duration.ofSeconds(180);

    @Bean("novelScriptChatModel")
    public ChatModel novelScriptChatModel(IChatModelService chatModelService) {

        ChatModelVo config = null;

        // 1. 精确匹配 deepseek-v4-flash
        try {
            config = chatModelService.selectModelByName(PREFERRED_MODEL);
            if (config != null) {
                log.info("[NovelScript] 精确匹配到模型: name={}, provider={}, host={}",
                    config.getModelName(), config.getProviderCode(), config.getApiHost());
            }
        } catch (Exception e) {
            log.warn("[NovelScript] selectModelByName 异常: {}", e.getMessage());
        }

        // 2. 没精确匹配到，从全量列表中找第一个可用聊天模型
        if (config == null) {
            log.warn("[NovelScript] 未精确匹配到 {}，从 chat_model 表全量查找...", PREFERRED_MODEL);
            List<ChatModelVo> all = chatModelService.queryList(new ChatModelBo());
            if (all != null && !all.isEmpty()) {
                config = all.get(0);
                log.info("[NovelScript] 使用第一个可用模型: name={}, provider={}, host={}",
                    config.getModelName(), config.getProviderCode(), config.getApiHost());
            }
        }

        // 3. 数据库完全没模型 → 硬报错，不偷偷走一个配不了的 fallback
        if (config == null) {
            throw new IllegalStateException(
                "[NovelScript] chat_model 表无任何可用模型！请在 RuoYi 后台「模型管理」中配置 DeepSeek 模型（model_name = '"
                    + PREFERRED_MODEL + "'），填写七牛云代理的 apiHost 和 apiKey");
        }

        // 4. 校验必要字段
        if (!StringUtils.hasText(config.getApiHost())) {
            throw new IllegalStateException(
                "[NovelScript] 模型 " + config.getModelName() + " 的 apiHost 为空，请在模型管理中填写");
        }
        if (!StringUtils.hasText(config.getApiKey())) {
            throw new IllegalStateException(
                "[NovelScript] 模型 " + config.getModelName() + " 的 apiKey 为空，请在模型管理中填写");
        }

        return OpenAiChatModel.builder()
            .baseUrl(config.getApiHost())
            .apiKey(config.getApiKey())
            .modelName(config.getModelName())
            .timeout(TIMEOUT)
            .maxRetries(2)
            .build();
    }
}
