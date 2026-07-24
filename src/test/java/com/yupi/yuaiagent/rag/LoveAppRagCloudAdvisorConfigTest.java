package com.yupi.yuaiagent.rag;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.advisor.RetrievalAugmentationAdvisor;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class LoveAppRagCloudAdvisorConfigTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(LoveAppRagCloudAdvisorConfig.class)
            .withPropertyValues(
                    "spring.ai.dashscope.api-key=test-api-key",
                    "app.rag.cloud.index-name=恋爱大师-开启meita版"
            );

    @Test
    void createsCloudRagAdvisorFromConfiguration() {
        contextRunner.run(context -> {
            assertThat(context).hasNotFailed();
            assertThat(context).hasBean("loveAppRagCloudAdvisor");
            assertThat(context.getBean("loveAppRagCloudAdvisor"))
                    .isInstanceOf(RetrievalAugmentationAdvisor.class);
        });
    }

    @Test
    void rejectsBlankKnowledgeIndexName() {
        contextRunner
                .withPropertyValues("app.rag.cloud.index-name= ")
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseInstanceOf(IllegalArgumentException.class)
                            .hasRootCauseMessage("app.rag.cloud.index-name must not be blank");
                });
    }
}
