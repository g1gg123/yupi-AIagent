package com.yupi.yuaiagent.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.concurrent.TimeUnit;

/**
 * WebSearchTool 真实接口测试。
 *
 * <p>测试会从 application-local.yml 读取 SearchAPI Key，
 * 并实际调用 SearchAPI 百度搜索接口。</p>
 */
@SpringBootTest(classes = WebSearchTool.class)
@ActiveProfiles("local")
class WebSearchToolTest {

    @Autowired
    private WebSearchTool webSearchTool;

    @Test
    @Timeout(value = 30, unit = TimeUnit.SECONDS)
    void shouldSearchBaiduWithRealApi() {
        String result = webSearchTool.searchWeb("Spring AI 官方文档");

        JSONArray searchResults = JSONUtil.parseArray(result);
        Assertions.assertFalse(searchResults.isEmpty());
        Assertions.assertTrue(searchResults.size() <= 5);

        for (Object searchResult : searchResults) {
            JSONObject resultJson = JSONUtil.parseObj(searchResult);
            Assertions.assertTrue(StrUtil.isNotBlank(resultJson.getStr("title")));
            Assertions.assertTrue(StrUtil.isNotBlank(resultJson.getStr("link")));
            Assertions.assertNotNull(resultJson.getStr("snippet"));
        }
    }

    @Test
    void shouldRejectBlankQuery() {
        IllegalArgumentException exception = Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> webSearchTool.searchWeb("   ")
        );

        Assertions.assertEquals("搜索关键词不能为空", exception.getMessage());
    }
}
