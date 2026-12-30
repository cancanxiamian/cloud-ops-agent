package cloudops.agent;

import cloudops.approval.Approval;
import cloudops.approval.ApprovalStore;
import cloudops.cloud.CloudClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Agent 的核心流程 */
@Service
public class AgentService {

    private static final String SYSTEM = "你是一个云平台运维助手。用中文回答。";

    private final ChatClient chatClient;
    private final CloudClient cloudClient;
    private final ApprovalStore approvalStore;
    private final TaskStore taskStore;
    private final MessageStore messageStore;

    public AgentService(ChatClient.Builder builder, CloudClient cloudClient, ApprovalStore approvalStore,
                        TaskStore taskStore, MessageStore messageStore) {
        this.chatClient = builder.build();
        this.cloudClient = cloudClient;
        this.approvalStore = approvalStore;
        this.taskStore = taskStore;
        this.messageStore = messageStore;
    }

    /** 发起一个新任务：把问题交给模型，返回它的回答和等待审批的单子。每走一步都存进数据库 */
    public TaskView start(String question) {
        String taskId = "task-" + UUID.randomUUID().toString().substring(0, 8);
        taskStore.create(taskId);                          // 状态：RUNNING
        messageStore.append(taskId, "user", question);

        try {
            VmTools vmTools = new VmTools(taskId, cloudClient, approvalStore);
            String content = chatClient.prompt().system(SYSTEM).user(question).tools(vmTools).call().content();
            messageStore.append(taskId, "assistant", content);

            List<Approval> byTaskId = approvalStore.findByTaskId(taskId);

            // TODO 3：决定任务现在的状态。byTaskId 是空的，说明没有要等的，状态是 DONE；
            //   不是空的，说明在等人审批，状态是 WAITING_APPROVAL。把下面这行的 RUNNING 换成你的判断
            TaskStatus status = TaskStatus.RUNNING;
            if(byTaskId.isEmpty()){
                status = TaskStatus.DONE;
            }else{
                status = TaskStatus.WAITING_APPROVAL;
            }
            taskStore.updateStatus(taskId, status);

            return new TaskView(taskId, status, content, byTaskId);
        } catch (RuntimeException e) {
            // 出错也必须改状态。漏了这一步，任务就会一直停在 RUNNING，也就是"卡在运行中"
            taskStore.updateStatus(taskId, TaskStatus.FAILED);
            throw e;
        }
    }

    /** 查询任务，全部从数据库读，所以服务重启后也查得到 */
    public Optional<TaskDetail> find(String taskId) {
        return taskStore.findStatus(taskId).map(status -> new TaskDetail(
                taskId, status, messageStore.findByTaskId(taskId), approvalStore.findByTaskId(taskId)));
    }
}
