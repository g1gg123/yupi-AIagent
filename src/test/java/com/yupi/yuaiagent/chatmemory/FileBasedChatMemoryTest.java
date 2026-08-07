package com.yupi.yuaiagent.chatmemory;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.UserMessage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FileBasedChatMemoryTest {

    @TempDir
    Path tempDir;

    @Test
    void savesAndLoadsConversationMessages() {
        var repository = new FileBasedChatMemory(tempDir.toString());

        repository.saveAll("conversation-1", List.of(new UserMessage("你好")));

        assertThat(repository.findConversationIds()).containsExactly("conversation-1");
        assertThat(repository.findByConversationId("conversation-1"))
                .extracting(message -> message.getText())
                .containsExactly("你好");
    }

    @Test
    void refusesToOverwriteUnreadableConversationFile() throws IOException {
        Path memoryFile = tempDir.resolve("broken.kryo");
        Files.writeString(memoryFile, "not-a-kryo-file");
        byte[] originalContent = Files.readAllBytes(memoryFile);
        var repository = new FileBasedChatMemory(tempDir.toString());

        assertThatThrownBy(() -> repository.saveAll(
                "broken",
                List.of(new UserMessage("不要覆盖旧数据"))
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("已停止写入以避免覆盖历史数据");

        assertThat(Files.readAllBytes(memoryFile)).isEqualTo(originalContent);
    }
}
