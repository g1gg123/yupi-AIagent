package com.yupi.yuaiagent.config;

import java.time.Duration;

import com.yupi.yuaiagent.interaction.HumanInputProvider;
import com.yupi.yuaiagent.interaction.PendingQuestionStore;
import com.yupi.yuaiagent.interaction.WebHumanInputProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * Web 场景人机交互配置。
 * <p>
 * 非 {@code cli} Profile 下注册 Web 人机交互实现。
 */
@Configuration
@Profile("!cli")
public class WebInteractionConfig {

    @Bean
    public PendingQuestionStore pendingQuestionStore() {
        return new PendingQuestionStore();
    }

    @Bean
    public HumanInputProvider webHumanInputProvider(PendingQuestionStore pendingQuestionStore) {
        return new WebHumanInputProvider(pendingQuestionStore, Duration.ofMinutes(5));
    }
}
