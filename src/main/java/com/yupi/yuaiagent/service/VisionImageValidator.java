 package com.yupi.yuaiagent.service;

 import com.yupi.yuaiagent.dto.VisionImage;
 import org.springframework.stereotype.Component;

 import java.util.Base64;
 import java.util.List;
 import java.util.Set;

 @Component
 public class VisionImageValidator {

     private static final Set<String> ALLOWED_TYPES = Set.of("url", "base64");
     private static final Set<String> ALLOWED_MIME = Set.of("image/jpeg", "image/png", "image/webp");
     private static final long MAX_BASE64_CHARS = 5L * 1024 * 1024 * 4 / 3;

     public void validate(List<VisionImage> images) {
         if (images == null || images.isEmpty()) {
             return;
         }
         if (images.size() > 5) {
             throw new IllegalArgumentException("单次最多上传 5 张图片");
         }
         for (VisionImage img : images) {
             if (!ALLOWED_TYPES.contains(img.getType())) {
                 throw new IllegalArgumentException("不支持的图片类型: " + img.getType());
             }
             if (!ALLOWED_MIME.contains(img.getMimeType())) {
                 throw new IllegalArgumentException("不支持的图片格式: " + img.getMimeType());
             }
             if (img.getContent() == null || img.getContent().isBlank()) {
                 throw new IllegalArgumentException("图片内容不能为空");
             }
             if ("base64".equals(img.getType()) && img.getContent().length() > MAX_BASE64_CHARS) {
                 throw new IllegalArgumentException("单张 base64 图片不能超过 5MB");
             }
             if ("base64".equals(img.getType())) {
                 try {
                     Base64.getDecoder().decode(img.getContent());
                 } catch (IllegalArgumentException e) {
                     throw new IllegalArgumentException("base64 解码失败", e);
                 }
             }
         }
     }
 }
