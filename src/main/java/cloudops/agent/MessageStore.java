package cloudops.agent;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 读写 agent_message 表。写 ApprovalStore 时可以照着这个类来：
 * 插入：new 一个对象，set 好字段，mapper.insert(对象)
 * 查询：mapper.selectList(条件)
 */
@Repository
public class MessageStore {

    private final MessageMapper messageMapper;

    public MessageStore(MessageMapper messageMapper) {
        this.messageMapper = messageMapper;
    }

    /** 在这个任务的对话末尾加一句。序号 = 已经有几句 + 1 */
    public void append(String taskId, String role, String content) {
        // SELECT COUNT(*) FROM agent_message WHERE task_id = ?
        long count = messageMapper.selectCount(
                Wrappers.<AgentMessage>lambdaQuery().eq(AgentMessage::getTaskId, taskId));

        AgentMessage message = new AgentMessage();
        message.setTaskId(taskId);
        message.setSeq((int) count + 1);
        message.setRole(role);
        message.setContent(content);
        messageMapper.insert(message);
    }

    /** 按顺序查出这个任务的全部对话 */
    public List<AgentMessage> findByTaskId(String taskId) {
        // SELECT ... FROM agent_message WHERE task_id = ? ORDER BY seq
        return messageMapper.selectList(
                Wrappers.<AgentMessage>lambdaQuery()
                        .eq(AgentMessage::getTaskId, taskId)
                        .orderByAsc(AgentMessage::getSeq));
    }
}
