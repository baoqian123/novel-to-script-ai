package org.ruoyi.novelscript.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 小说转剧本模块自动配置
 *
 * @author ruoyi-ai
 */
@Configuration
@ComponentScan(basePackages = "org.ruoyi.novelscript")
@MapperScan(basePackages = "org.ruoyi.novelscript.mapper")
public class NovelScriptAutoConfig {
}
