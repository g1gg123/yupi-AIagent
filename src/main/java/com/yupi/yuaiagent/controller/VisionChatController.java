 package com.yupi.yuaiagent.controller;

 import com.yupi.yuaiagent.dto.VisionChatRequest;
 import com.yupi.yuaiagent.service.VisionChatService;
 import org.springframework.http.MediaType;
 import org.springframework.web.bind.annotation.PostMapping;
 import org.springframework.web.bind.annotation.RequestBody;
 import org.springframework.web.bind.annotation.RequestMapping;
 import org.springframework.web.bind.annotation.RestController;
 import reactor.core.publisher.Flux;

 @RestController
 @RequestMapping("/ai")
 public class VisionChatController {

     private final VisionChatService visionChatService;

     public VisionChatController(VisionChatService visionChatService) {
         this.visionChatService = visionChatService;
     }

     @PostMapping(
             value = "/vision/chat/sse",
             consumes = MediaType.APPLICATION_JSON_VALUE,
             produces = MediaType.TEXT_EVENT_STREAM_VALUE
     )
     public Flux<String> visionChat(@RequestBody VisionChatRequest request) {
         return visionChatService.chat(request);
     }
 }
