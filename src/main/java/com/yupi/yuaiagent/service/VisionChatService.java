package com.yupi.yuaiagent.service;

import com.yupi.yuaiagent.dto.VisionChatRequest;
import com.yupi.yuaiagent.dto.VisionImage;
import org.springframework.ai.chat.client.ChatClient; 
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.content.Media;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.MimeType;
import org.springframework.util.MimeTypeUtils;
import reactor.core.publisher.Flux;
import java.net.MalformedURLException;
import java.net.URI;
import java.util.Base64;

import java.util.List;

@Service

public class VisionChatService {

    private final ChatClient visionChatClient;

    private final VisionImageValidator validator;

    public VisionChatService(
            @Qualifier("visionChatClient") ChatClient visionChatClient,
            VisionImageValidator validator) {
        this.visionChatClient = visionChatClient;
        this.validator = validator;
    }

    public Flux<String> chat(VisionChatRequest request) {
        validator.validate(request.getImages());
        List<Media> mediaList = request.getImages().stream()
                .map(this::toMedia)
                .toList();
        UserMessage userMessage = UserMessage.builder()
                .text(request.getMessage())
                .media(mediaList)
                .build();

        return visionChatClient.prompt()
                .messages(userMessage)
                .stream()
                .content();
    }

    private Media toMedia(VisionImage img) {
        MimeType mime = MimeTypeUtils.parseMimeType(img.getMimeType());
        Media.Builder builder = Media.builder().mimeType(mime);
        if ("url".equals(img.getType())) {
            builder.data(URI.create(img.getContent()));
        } else {
            byte[] bytes = Base64.getDecoder().decode(img.getContent());
            builder.data(new ByteArrayResource(bytes));
        }
        return builder.build();
    }
}
