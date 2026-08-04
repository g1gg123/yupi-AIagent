package com.yupi.yuaiagent.app;

import cn.hutool.core.io.FileUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import com.yupi.yuaiagent.rag.LoveAppDocumentLoader;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.document.Document;
import org.springframework.boot.test.context.SpringBootTest;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@EnabledIfSystemProperty(named = "runAiIntegrationTests", matches = "true")
@SpringBootTest
class LoveAppTest {

    @Resource
    private LoveApp loveApp;

    @Resource
    private LoveAppDocumentLoader loveAppDocumentLoader;

    @Resource(name = "loveAppLocalRagAdvisor")
    private Advisor loveAppLocalRagAdvisor;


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
    

    /**
     * 测试根据元信息过滤
     */
    @Test
    void localDocumentsContainMetadataRequiredByRagFilter() {
        List<Document> documents = loveAppDocumentLoader.loadMarkdowns();

        Assertions.assertFalse(documents.isEmpty());
        for (Document document : documents) {
            Assertions.assertAll(
                    () -> Assertions.assertEquals(
                            "local",
                            document.getMetadata().get("source_type")
                    ),
                    () -> Assertions.assertEquals(
                            "love_guide",
                            document.getMetadata().get("document_kind")
                    )
            );
        }
    }

    @Test
    void doChatWithTools() {

        testMessage("周末想带女朋友去上海约会，推荐几个适合情侣的小众打卡地？");


        testMessage("最近和对象吵架了，看看编程导航网站（codefather.cn）的其他情侣是怎么解决矛盾的？");


        testMessage("直接下载一张适合做手机壁纸的星空情侣图片为文件");


        testMessage("执行 Python3 脚本来生成数据分析报告");


        testMessage("保存我的恋爱档案为文件");


        testMessage("生成一份‘七夕约会计划’PDF，包含餐厅预订、活动流程和礼物清单");
    }

    @Test
    void doChatWithToolsManually() {
        String testId = UUID.randomUUID().toString();
        String fileName = "manual-tool-call-" + testId + ".txt";
        String expectedContent = "manual-tool-call-marker-" + testId;
        File testFile = FileUtil.file(
                FileConstant.FILE_SAVE_DIR,
                "file",
                fileName
        );

        try {
            String chatId = UUID.randomUUID().toString();
            String message = """
                    必须调用 writeToFile 工具写入文件，不要使用其他工具。
                    fileName 参数必须是：%s
                    content 参数必须是：%s
                    不要改写以上两个参数，工具执行完成后只回复“完成”。
                    """.formatted(fileName, expectedContent);

            String answer = loveApp.doChatWithToolsManually(message, chatId);

            Assertions.assertNotNull(answer);
            Assertions.assertFalse(answer.isBlank());
            Assertions.assertTrue(
                    FileUtil.isFile(testFile),
                    "模型应通过 writeToFile 工具创建测试文件"
            );
            Assertions.assertEquals(
                    expectedContent,
                    FileUtil.readString(testFile, StandardCharsets.UTF_8)
            );
        }
        finally {
            FileUtil.del(testFile);
        }
    }


    private void testMessage(String message) {
        String chatId = UUID.randomUUID().toString();
        String answer = loveApp.doChatWithTools(message, chatId);
        Assertions.assertNotNull(answer);
    }

    //测试MCP
    @Test
    void doChatWithMcp() {
        String chatId = UUID.randomUUID().toString();
        
        // String message = "我的另一半居住在上海静安区，请帮我找到 5 公里内合适的约会地点";
        // String answer =  loveApp.doChatWithMcp(message, chatId);
        // Assertions.assertNotNull(answer);

        //测试图片搜索的mcp
        String message = "调用mcp工具，帮我寻找浪漫的图片";
        String answer =  loveApp.doChatWithMcp(message, chatId);
        Assertions.assertNotNull(answer);
    }

}
