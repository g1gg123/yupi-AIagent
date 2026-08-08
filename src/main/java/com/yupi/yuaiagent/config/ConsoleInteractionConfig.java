package com.yupi.yuaiagent.config;

import java.util.Scanner;

import com.yupi.yuaiagent.interaction.ConsoleHumanInputProvider;
import com.yupi.yuaiagent.interaction.HumanInputProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * 控制台人机交互配置。
 * <p>
 * 启动控制台演示时启用 {@code cli} Profile，例如：
 * {@code --spring.profiles.active=local,cli}
 */
@Configuration
@Profile("cli")
public class ConsoleInteractionConfig {

    @Bean
    HumanInputProvider humanInputProvider() {
        return new ConsoleHumanInputProvider(new Scanner(System.in));
    }
}
