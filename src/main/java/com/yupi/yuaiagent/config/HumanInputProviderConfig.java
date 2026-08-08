package com.yupi.yuaiagent.config;

import com.yupi.yuaiagent.interaction.HumanInputException;
import com.yupi.yuaiagent.interaction.HumanInputProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 人机交互输入源的兜底配置。
 * <p>
 * 当没有启用 {@code cli} 等提供具体实现的 Profile 时，注册一个 fallback Provider，
 * 避免 Spring 因找不到 {@link HumanInputProvider} Bean 而启动失败。
 */
@Configuration
public class HumanInputProviderConfig {

    @Bean
    @ConditionalOnMissingBean(HumanInputProvider.class)
    public HumanInputProvider fallbackHumanInputProvider() {
        return question -> {
            throw new HumanInputException(
                    "当前未配置人机交互输入源。控制台演示请启用 cli Profile；"
                            + "Web 场景请实现 WebHumanInputProvider。");
        };
    }
}
