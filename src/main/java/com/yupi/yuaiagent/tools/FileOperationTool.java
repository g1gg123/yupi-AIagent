package com.yupi.yuaiagent.tools;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import com.yupi.yuaiagent.constant.FileConstant;

import java.io.File;
import java.nio.charset.StandardCharsets;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * 文件操作工具类
 * FileOperationTool
 */
public class FileOperationTool {

    private static final File FILE_DIR = FileUtil.file(FileConstant.FILE_SAVE_DIR, "file");

    /**
     * 将内容写入指定文件（目录不存在时自动创建）
     *
     * @param content  文件内容
     * @param fileName 文件名
     */
    @Tool(description = "write content to a file")
    public void writeToFile(
        @ToolParam(description = "Name of the file to write") String fileName,
        @ToolParam(description = "Content to write to the file") String content) {
        File targetFile = FileUtil.file(FILE_DIR, fileName);
        FileUtil.writeString(content, targetFile, StandardCharsets.UTF_8);
    }

    /**
     * 读取指定文件的内容
     *
     * @param fileName 文件名
     * @return 文件内容
     */
    @Tool(description = "read content from a file")
    public String readFromFile(String fileName) {
        if (StrUtil.isBlank(fileName)) {
            return StrUtil.EMPTY;
        }
        File targetFile = FileUtil.file(FILE_DIR, fileName);
        if (!FileUtil.exist(targetFile)) {
            return StrUtil.EMPTY;
        }
        return FileUtil.readString(targetFile, StandardCharsets.UTF_8);
    }
}
