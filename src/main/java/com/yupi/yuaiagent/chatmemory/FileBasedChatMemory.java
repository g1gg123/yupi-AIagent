package com.yupi.yuaiagent.chatmemory;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.KryoException;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import org.objenesis.strategy.StdInstantiatorStrategy;
import org.springframework.ai.chat.memory.ChatMemoryRepository;
import org.springframework.ai.chat.messages.Message;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class FileBasedChatMemory implements ChatMemoryRepository {
    private static final String FILE_EXTENSION = ".kryo";

    private final String BASE_DIR;

    /**
     * Kryo 不是线程安全的，不能共享为 static 实例。
     * 且隐式类注册 ID 与单个 Kryo 实例的生命周期绑定：
     * 共享实例会导致后续写出的文件只有裸类 ID 而没有类名，
     * 重启后读取报 "Encountered unregistered class ID"。
     * 每次读写创建独立实例，保证每个文件都自描述（包含完整类名）。
     */
    private static Kryo createKryo() {
        Kryo kryo = new Kryo();
        kryo.setRegistrationRequired(false);
        //设置实例化策略
        kryo.setInstantiatorStrategy(new StdInstantiatorStrategy());
        return kryo;
    }

    public FileBasedChatMemory(String baseDir) {
        this.BASE_DIR=baseDir;
        File baseDirFile=new File(BASE_DIR);
        if(!baseDirFile.exists()) baseDirFile.mkdirs();
    }

    @Override
    public List<String> findConversationIds() {
        File[] files = new File(BASE_DIR)
                .listFiles((dir, name) -> name.endsWith(FILE_EXTENSION));
        if (files == null) {
            return List.of();
        }
        return Arrays.stream(files)
                .map(File::getName)
                .map(name -> name.substring(0, name.length() - FILE_EXTENSION.length()))
                .sorted()
                .toList();
    }

    @Override
    public List<Message> findByConversationId(String conversationId) {
        return getOrCreateConversation(conversationId);
    }

    @Override
    public void saveAll(String conversationId, List<Message> messages) {
        // 现有文件必须先验证可读，避免把旧格式或损坏的历史静默覆盖掉。
        if (getConversationFile(conversationId).exists()) {
            getOrCreateConversation(conversationId);
        }
        saveConversation(conversationId, new ArrayList<>(messages));
    }

    @Override
    public void deleteByConversationId(String conversationId) {
        File file = getConversationFile(conversationId);
        if (file.exists()) {
            file.delete();
        }
    }

    /**
     * 获取或创建会话消息的列表
     * @param conversationId
     * @return
     */
    @SuppressWarnings("unchecked")
    private List<Message> getOrCreateConversation(String conversationId) {
        File file = getConversationFile(conversationId);
        List<Message> messages = new ArrayList<>();
        if (file.exists()) {
            try (Input input = new Input(new FileInputStream(file))) {
                messages = (List<Message>) createKryo().readObject(input, ArrayList.class);
            }
            catch (IOException | KryoException e){
                throw new IllegalStateException(
                        "无法读取对话记忆文件，已停止写入以避免覆盖历史数据: "
                                + file.getAbsolutePath(),
                        e
                );
            }
        }
        return messages;
    }

    /**
     * 保存会话消息
     * @param conversationId
     * @param messages
     */
    private void saveConversation(String conversationId, List<Message> messages) {
        File file = getConversationFile(conversationId);
        try (Output output = new Output(new FileOutputStream(file))) {
            createKryo().writeObject(output, messages);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private File getConversationFile(String conversationId) {
        return new File(BASE_DIR, conversationId + FILE_EXTENSION);
    }
}
