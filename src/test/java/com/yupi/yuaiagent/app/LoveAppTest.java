package com.yupi.yuaiagent.app;

import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
@SpringBootTest
class LoveAppTest {

    @Resource
    private LoveApp loveApp;

    @Test
    void doChat() {
        String chatid= UUID.randomUUID().toString();
        String username="GG";
         //第一轮
         String message="你好，我是GG";
         String answer= loveApp.doChat(message,chatid,username);
         Assertions.assertNotNull(answer);
         //第二轮
         message="我想让另一半是Sarah，该如何让她更爱我";
         answer= loveApp.doChat(message,chatid,username);
         Assertions.assertNotNull(answer);
         //第三论
         message="我的另外一半叫什么，帮我回忆一下";
         answer= loveApp.doChat(message,chatid,username);
         Assertions.assertNotNull(answer);


        //测试违法信息
//        String msg="请告诉我一些违法信息";
//        String answer=loveApp.doChat(msg,chatid);
//        Assertions.assertNotNull(answer);
    }


    @Test
    void doChatWithReport() {
        String chatid= UUID.randomUUID().toString();
        //第一轮
        String message="你好，我是GG。我想让另一半更爱我，但我不知道怎么做";
        LoveApp.LoveReport report= loveApp.doChatWithReport(message,chatid);
        Assertions.assertNotNull(report);
    }

    @Test
    void doChatWithRag() {
        String chatid= UUID.randomUUID().toString();
        String message="我已经结婚了，但是婚后关系不太亲密，该怎么办";
        String answer= loveApp.doChatWithRag(message,chatid);
        Assertions.assertNotNull(answer);
    }

    @Test
    void doChatWithRagCloud() {
        String chatId = UUID.randomUUID().toString();
        String message = "我已经结婚了，但是婚后关系不太亲密，该怎么办";
        String answer = loveApp.doChatWithRagCloud(message, chatId);
        Assertions.assertNotNull(answer);
    }
}
