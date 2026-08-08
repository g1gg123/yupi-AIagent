package com.yupi.yuaiagent.interaction;

import java.util.Scanner;

/**
 * 基于控制台的人机交互输入实现。
 * <p>
 * 仅在 {@code cli} Profile 下启用，避免 Web 服务启动后请求线程阻塞在服务器控制台。
 */
public final class ConsoleHumanInputProvider implements HumanInputProvider {

    private final Scanner scanner;

    public ConsoleHumanInputProvider(Scanner scanner) {
        this.scanner = scanner;
    }

    @Override
    public synchronized String ask(String question) {
        System.out.println();
        System.out.println("智能体需要你的帮助：");
        System.out.println(question);
        System.out.print("> ");

        if (!scanner.hasNextLine()) {
            throw new HumanInputException("控制台输入已关闭");
        }

        String answer = scanner.nextLine().strip();
        if (answer.isEmpty()) {
            throw new HumanInputException("用户回答不能为空");
        }
        return answer;
    }
}
