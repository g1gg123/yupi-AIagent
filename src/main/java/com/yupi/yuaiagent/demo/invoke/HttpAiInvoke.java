package com.yupi.yuaiagent.demo.invoke;

import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;/**
 * HTTP 方式调用 AI
 */
public class  HttpAiInvoke {
    public static void main(String[] args) {
        // 从环境变量读取 API Key（对应 curl 中的 $DASHSCOPE_API_KEY）
        String apiKey = TestApiKey.API_KEY;
        // 替换为你的 WorkspaceId（对应 URL 中的 {WorkspaceId}）
        String workspaceId = TestApiKey.WORK_SPACE_ID;
        String url = String.format(
                "https://%s.cn-beijing.maas.aliyuncs.com/api/v1/services/aigc/text-generation/generation",
                workspaceId);

        // 构造请求体
        JSONObject body = new JSONObject()
                .set("model", "qwen-plus")
                .set("input", new JSONObject().set("messages", new JSONArray()
                        .set(new JSONObject()
                                .set("role", "system")
                                .set("content", "You are a helpful assistant."))
                        .set(new JSONObject()
                                .set("role", "user")
                                .set("content", "你是谁？"))))
                .set("parameters", new JSONObject()
                        .set("result_format", "message"));

        // 发送请求（curl --location 会自动跟随重定向，Hutool 默认同样跟随）
        try (HttpResponse response = HttpRequest.post(url)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .body(JSONUtil.toJsonStr(body))
                .timeout(30_000)
                .execute()) {

            if (response.isOk()) {
                // 解析响应中的回复内容
                JSONObject respJson = JSONUtil.parseObj(response.body());
                String reply = respJson.getByPath("output.choices[0].message.content", String.class);
                System.out.println("回复内容: " + reply);
            } else {
                System.err.println("请求失败，状态码: " + response.getStatus());
                System.err.println(response.body());
            }
        }
    }
}