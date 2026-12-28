package day9c;

import com.fasterxml.jackson.databind.ObjectMapper;
import day9.PendingOperations.PendingOperation;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 存取任务进度。先存成一个 JSON 文件，方便打开看；以后换成数据库，存的内容是一样的。
 */
public class TaskStore {

    private static final Path FILE = Path.of("data", "day9c", "task.json");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 一条对话存成两个字段：谁说的（user / assistant）、说了什么。和 Day1 发给模型的 JSON 一样 */
    public record SavedMessage(String role, String content) {
    }

    /** 一个任务的全部进度：对话 + 还没处理的审批单 */
    public record TaskState(List<SavedMessage> messages, List<PendingOperation> pending) {
    }

    /** 存之前：Spring AI 的 Message → 我们自己的 SavedMessage */
    static SavedMessage toSaved(Message message) {
        // TODO 1：message 是 UserMessage 时 role 填 "user"，否则填 "assistant"；
        //   内容用 message.getText()。判断类型用 instanceof
        return new SavedMessage(message instanceof UserMessage ? "user" : "assistant", message.getText());
    }

    /** 读出来之后：反过来，SavedMessage → Spring AI 的 Message */
    static Message toMessage(SavedMessage saved) {
        // TODO 2：role 是 "user" 就 new UserMessage(内容)，否则 new AssistantMessage(内容)
        if (saved.role().equals("user")) {
            return new UserMessage(saved.content);
        }
        return new AssistantMessage(saved.content);
    }

    public boolean exists() {
        return Files.exists(FILE);
    }

    public void save(List<Message> messages, List<PendingOperation> pending) throws IOException {
        List<SavedMessage> saved = new ArrayList<>();
        for (Message m : messages) {
            saved.add(toSaved(m));
        }
        Files.createDirectories(FILE.getParent());
        MAPPER.writerWithDefaultPrettyPrinter().writeValue(FILE.toFile(), new TaskState(saved, pending));
    }

    public TaskState load() throws IOException {
        return MAPPER.readValue(FILE.toFile(), TaskState.class);
    }

    /** 任务结束，删掉进度文件 */
    public void clear() throws IOException {
        Files.deleteIfExists(FILE);
    }
}
