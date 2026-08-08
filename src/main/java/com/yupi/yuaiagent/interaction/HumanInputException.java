package com.yupi.yuaiagent.interaction;

/**
 * 人机交互过程中发生的异常，例如用户取消、超时或输入渠道不可用。
 */
public class HumanInputException extends RuntimeException {

    public HumanInputException(String message) {
        super(message);
    }

    public HumanInputException(String message, Throwable cause) {
        super(message, cause);
    }
}
