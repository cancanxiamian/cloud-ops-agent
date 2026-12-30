package cloudops.agent;

import org.springframework.stereotype.Repository;

import java.util.Optional;

/** 读写 agent_task 表 */
@Repository
public class TaskStore {

    private final TaskMapper taskMapper;

    public TaskStore(TaskMapper taskMapper) {
        this.taskMapper = taskMapper;
    }

    public void create(String taskId) {
        AgentTask task = new AgentTask();
        task.setId(taskId);
        task.setStatus(TaskStatus.RUNNING);
        taskMapper.insert(task);
    }

    public void updateStatus(String taskId, TaskStatus status) {
        AgentTask task = new AgentTask();
        task.setId(taskId);
        task.setStatus(status);
        taskMapper.updateById(task);   // 只更新有值的字段，createdAt 是 null，不会被改掉
    }

    /** 查不到时返回空的 Optional */
    public Optional<TaskStatus> findStatus(String taskId) {
        return Optional.ofNullable(taskMapper.selectById(taskId)).map(AgentTask::getStatus);
    }
}
