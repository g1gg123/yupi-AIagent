package com.yupi.yuaiagent.tools;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

/**
 * TerminalOperationTool 单元测试
 */
@EnabledOnOs(OS.WINDOWS)
class TerminalOperationToolTest {

    private final TerminalOperationTool terminalOperationTool = new TerminalOperationTool();

    @Test
    void shouldExecuteSimpleCommand() {
        String result = terminalOperationTool.executeTerminalCommand("echo hello");

        Assertions.assertTrue(result.contains("hello"));
    }

    @Test
    void shouldReadChineseOutputWithoutGarbling() {
        String result = terminalOperationTool.executeTerminalCommand("echo 你好终端");

        Assertions.assertTrue(result.contains("你好终端"));
    }

    @Test
    void shouldCaptureErrorOutputForInvalidCommand() {
        String result = terminalOperationTool.executeTerminalCommand("nonexist_cmd_xxx");

        // 错误输出已被合并捕获，且附带非零退出码提示
        Assertions.assertTrue(result.contains("exit code: 9009") || result.contains("exit code: 1"));
    }

    @Test
    void shouldReturnExitCodeForFailingCommand() {
        String result = terminalOperationTool.executeTerminalCommand("exit 3");

        Assertions.assertTrue(result.contains("exit code: 3"));
    }

    @Test
    void shouldKillLongRunningCommandOnTimeout() {
        TerminalOperationTool shortTimeoutTool = new TerminalOperationTool(2);

        // ping -n 30 约执行 29 秒，远超 2 秒超时
        String result = shortTimeoutTool.executeTerminalCommand("ping -n 30 127.0.0.1 > nul");

        Assertions.assertTrue(result.contains("timed out"));
    }
}
