package com.yupi.yuaiagent.chatmemory;

import com.esotericsoftware.kryo.Kryo;
import com.esotericsoftware.kryo.KryoException;
import com.esotericsoftware.kryo.io.Input;
import com.esotericsoftware.kryo.io.Output;
import org.objenesis.strategy.StdInstantiatorStrategy;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

public class FileBasedChatMemory implements ChatMemory {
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
    public void add(String conversationId, Message message) {
        add(conversationId, List.of(message));
    }

    @Override
    public void add(String conversationId, List<Message> messages) {
        // 先读出历史消息再追加写入，否则每次都会覆盖掉之前的记忆
        List<Message> allMessages = new ArrayList<>(getOrCreateConversation(conversationId));
        allMessages.addAll(messages);
        saveConversation(conversationId, allMessages);
    }

    @Override
    public List<Message> get(String conversationId, int lastN) {
        List<Message> messageList=getOrCreateConversation(conversationId);
        return messageList.stream()
                .skip(Math.max(0,messageList.size()-lastN))
                .toList();
    }

    @Override
    public void clear(String conversationId) {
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
    private List<Message> getOrCreateConversation(String conversationId) {
        File file = getConversationFile(conversationId);
        List<Message> messages = new ArrayList<>();
        if (file.exists()) {
            try (Input input = new Input(new FileInputStream(file))) {
                messages = createKryo().readObject(input, ArrayList.class);
            }
            catch (IOException | KryoException e){
                // 旧格式文件（裸类 ID）无法恢复，按空会话处理，下次写入会覆盖为新格式
                e.printStackTrace();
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
        return new File(BASE_DIR, conversationId + ".kryo");
    }
}
