 package com.yupi.yuaiagent.service;

 import com.yupi.yuaiagent.dto.VisionImage;
 import org.junit.jupiter.api.Test;

 import java.util.Collections;
 import java.util.List;

 import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
 import static org.junit.jupiter.api.Assertions.assertThrows;

 public class VisionImageValidatorTest {

     private final VisionImageValidator validator = new VisionImageValidator();

     @Test
     void acceptsEmptyList() {
         assertDoesNotThrow(() -> validator.validate(Collections.emptyList()));
     }

     @Test
     void acceptsNullList() {
         assertDoesNotThrow(() -> validator.validate(null));
     }

     @Test
     void rejectsUnsupportedType() {
         VisionImage image = new VisionImage();
         image.setType("file");
         image.setContent("x");
         image.setMimeType("image/png");
         assertThrows(IllegalArgumentException.class,
                 () -> validator.validate(List.of(image)));
     }

     @Test
     void rejectsUnsupportedMime() {
         VisionImage image = new VisionImage();
         image.setType("base64");
         image.setContent("iVBORw0KGgo=");
         image.setMimeType("image/gif");
         assertThrows(IllegalArgumentException.class,
                 () -> validator.validate(List.of(image)));
     }

     @Test
     void acceptsValidUrlImage() {
         VisionImage image = new VisionImage();
         image.setType("url");
         image.setContent("https://example.com/test.png");
         image.setMimeType("image/png");
         assertDoesNotThrow(() -> validator.validate(List.of(image)));
     }

     @Test
     void acceptsValidBase64Image() {
         VisionImage image = new VisionImage();
         image.setType("base64");
         image.setContent("iVBORw0KGgo=");
         image.setMimeType("image/png");
         assertDoesNotThrow(() -> validator.validate(List.of(image)));
     }

     @Test
     void rejectsTooManyImages() {
         List<VisionImage> images = Collections.nCopies(6, new VisionImage());
         assertThrows(IllegalArgumentException.class,
                 () -> validator.validate(images));
     }
 }
