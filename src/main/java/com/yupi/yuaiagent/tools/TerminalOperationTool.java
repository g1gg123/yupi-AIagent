package com.yupi.yuaiagent.tools;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.util.concurrent.TimeUnit;

/**
 * 终端操作工具类
 * 基于 Java Process API 在 Windows 终端执行单条命令
 */
public class TerminalOperationTool {

    /**
     * 默认命令执行超时时间（秒）
     */
    private static final long DEFAULT_TIMEOUT_SECONDS = 60L;

    /**
     * Windows cmd 默认输出编码，显式指定以避免中文乱码
     */
    private static final Charset CMD_CHARSET = Charset.forName("GBK");

    private final long timeoutSeconds;

    public TerminalOperationTool() {
        this(DEFAULT_TIMEOUT_SECONDS);
    }

    /**
     * 供测试使用的构造器，可自定义超时时间
     *
     * @param timeoutSeconds 超时时间（秒）
     */
    TerminalOperationTool(long timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    /**
     * 在 Windows 终端执行单条命令并返回输出结果
     *
     * @param command 要执行的命令
     * @return 命令输出（已合并错误输出）；非零退出码、超时或异常时附带对应提示
     */
    @Tool(description = "Execute a command in the Windows terminal")
    public String executeTerminalCommand(
            @ToolParam(description = "Command to execute in the terminal") String command) {
        StringBuilder output = new StringBuilder();
        try {
            ProcessBuilder builder = new ProcessBuilder("cmd.exe", "/c", command);
            // 合并标准错误流到标准输出流，避免错误信息丢失
            builder.redirectErrorStream(true);
            Process process = builder.start();

            // 单独线程读取输出，防止管道缓冲区写满导致进程阻塞
            Thread readerThread = new Thread(() -> {
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), CMD_CHARSET))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        output.append(line).append("\n");
                    }
                } catch (IOException e) {
                    output.append("Error reading command output: ").append(e.getMessage());
                }
            });
            readerThread.setDaemon(true);
            readerThread.start();

            boolean finished = process.waitFor(timeoutSeconds, TimeUnit.SECONDS);
            if (!finished) {
                // 超时强制销毁进程，避免永久挂死
                process.destroyForcibly();
                readerThread.join(1000);
                output.append("Command execution timed out after ")
                        .append(timeoutSeconds).append(" seconds, process killed");
            } else {
                // 等待读取线程消费完剩余输出
                readerThread.join();
                int exitCode = process.exitValue();
                if (exitCode != 0) {
                    output.append("Command execution failed with exit code: ").append(exitCode);
                }
            }
        } catch (IOException e) {
            output.append("Error executing command: ").append(e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            output.append("Command execution interrupted: ").append(e.getMessage());
        }
        return output.toString();
    }
}
