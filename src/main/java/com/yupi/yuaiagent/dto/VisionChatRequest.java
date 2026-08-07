 package com.yupi.yuaiagent.dto;

 import lombok.Data;
 import java.util.List;

 @Data
 public class VisionChatRequest {
     private String message;
     private List<VisionImage> images;
     private String chatId;
 }
