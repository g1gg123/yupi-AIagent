package com.yupi.yuaiagent.agent.guard;

public record LoopSignal(
        Type type,
        String fingerprint,
        int previousOccurrences) {

    public enum Type {
        REPEATED_TEXT,
        REPEATED_TOOL_CALL
    }
}