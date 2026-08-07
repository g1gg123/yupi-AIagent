package com.yupi.yuaiagent.service;

import com.yupi.yuaiagent.dto.VisionChatRequest;
import com.yupi.yuaiagent.dto.VisionImage;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.core.io.Resource;
import reactor.test.StepVerifier;
import reactor.core.publisher.Flux;


import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public class VisionChatServiceTest {

    @Test
    void chatWithUrlImageReturnsFlux() {
        ChatClient chatClient = mock(ChatClient.class);
        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.StreamResponseSpec streamSpec = mock(ChatClient.StreamResponseSpec.class);

        when(chatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.user((Resource) any(UserMessage.class)));
        when(requestSpec.stream()).thenReturn(streamSpec);
        when(streamSpec.content()).thenReturn(Flux.just("这", "张", "图片", "展示", "了", "一只", "猫"));

        VisionImageValidator validator = new VisionImageValidator();
        VisionChatService service = new VisionChatService(chatClient, validator);

        VisionImage img = new VisionImage();
        img.setType("url");
        img.setContent("https://example.com/test.png");
        img.setMimeType("image/png");

        VisionChatRequest req = new VisionChatRequest();
        req.setMessage("描述图片");
        req.setImages(List.of(img));

        StepVerifier.create(service.chat(req))
                .expectNext("这")
                .expectNext("张")
                .expectNext("图片")
                .expectNext("展示")
                .expectNext("了")
                .expectNext("一只")
                .expectNext("猫")
                .verifyComplete();
     }
 }
