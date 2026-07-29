package com.yupi.yuaiagent.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.Header;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 基于 SearchAPI 百度搜索接口的网页搜索工具。
 */
@Component
public class WebSearchTool {

    private static final String SEARCH_API_URL = "https://www.searchapi.io/api/v1/search";

    private static final int MAX_RESULTS = 5;

    private static final int TIMEOUT_MILLIS = 10_000;

    private final String apiKey;

    /**
     * 从 Spring 配置中读取 SearchAPI 密钥。
     *
     * @param apiKey SearchAPI 密钥
     */
    @Autowired
    public WebSearchTool(@Value("${search-api.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    /**
     * 使用百度搜索网页信息。
     *
     * @param query 搜索关键词
     * @return 前五条自然搜索结果的 JSON 字符串
     */
    @Tool(description = "Search web information with the Baidu search engine")
    public String searchWeb(
            @ToolParam(description = "Search query keywords") String query) {
        if (StrUtil.isBlank(query)) {
            throw new IllegalArgumentException("搜索关键词不能为空");
        }
        if (StrUtil.isBlank(apiKey)) {
            throw new IllegalStateException(
                    "未配置 SearchAPI 密钥，请在 application-local.yml 中设置 search-api.api-key"
            );
        }

        try (HttpResponse response = HttpRequest.get(SEARCH_API_URL)
                .header(Header.AUTHORIZATION, "Bearer " + apiKey)
                .form("engine", "baidu")
                .form("q", query)
                .timeout(TIMEOUT_MILLIS)
                .execute()) {
            int status = response.getStatus();
            if (status < 200 || status >= 300) {
                throw new IllegalStateException(
                        "SearchAPI 请求失败，HTTP 状态码：" + status
                );
            }
            return extractOrganicResults(response.body());
        }
    }

    private String extractOrganicResults(String responseBody) {
        JSONObject responseJson = JSONUtil.parseObj(responseBody);
        JSONArray organicResults = responseJson.getJSONArray("organic_results");
        JSONArray searchResults = JSONUtil.createArray();
        if (organicResults == null || organicResults.isEmpty()) {
            return searchResults.toString();
        }

        int resultCount = Math.min(organicResults.size(), MAX_RESULTS);
        for (int index = 0; index < resultCount; index++) {
            JSONObject organicResult = organicResults.getJSONObject(index);
            searchResults.add(JSONUtil.createObj()
                    .set("title", getString(organicResult, "title"))
                    .set("link", getString(organicResult, "link"))
                    .set("snippet", getString(organicResult, "snippet")));
        }
        return searchResults.toString();
    }

    private String getString(JSONObject jsonObject, String key) {
        String value = jsonObject.getStr(key);
        return value == null ? StrUtil.EMPTY : value;
    }
}
