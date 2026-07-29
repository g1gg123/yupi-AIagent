package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.http.HttpUtil;
import com.yupi.yuaiagent.constant.FileConstant;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.File;

/**
 * 资源下载工具类
 * 基于 Hutool HttpUtil 从 URL 下载资源到本地
 */
public class ResourceDownloadTool {

    private static final File DOWNLOAD_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "download");

    /**
     * 从指定 URL 下载资源并保存到本地文件
     *
     * @param url      资源下载地址
     * @param fileName 保存的文件名
     * @return 下载结果提示，成功时包含保存路径
     */
    @Tool(description = "Download a resource from a given URL")
    public String downloadResource(
            @ToolParam(description = "URL of the resource to download") String url,
            @ToolParam(description = "Name of the file to save the downloaded resource") String fileName) {
        File targetFile = FileUtil.file(DOWNLOAD_DIR, fileName);
        try {
            HttpUtil.downloadFile(url, targetFile);
            return "Resource downloaded successfully to: " + targetFile.getAbsolutePath();
        } catch (Exception e) {
            return "Error downloading resource: " + e.getMessage();
        }
    }
}
