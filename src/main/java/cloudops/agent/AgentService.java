package cloudops.agent;

import cloudops.approval.Approval;
import cloudops.approval.ApprovalStore;
import cloudops.cloud.CloudClient;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;

/** Agent 的核心流程 */
@Service
public class AgentService {

    private static final String SYSTEM = "你是一个云平台运维助手。用中文回答。";

    private final ChatClient chatClient;
    private final CloudClient cloudClient;
    private final ApprovalStore approvalStore;

    public AgentService(ChatClient.Builder builder, CloudClient cloudClient, ApprovalStore approvalStore) {
        this.chatClient = builder.build();
        this.cloudClient = cloudClient;
        this.approvalStore = approvalStore;
    }

    /** 发起一个新任务：把问题交给模型，返回它的回答和等待审批的单子 */
    public TaskView start(String question) {
        String taskId = "task-" + UUID.randomUUID().toString().substring(0, 8);

        // TODO 1：new 一个这个任务专用的 VmTools，要传三个参数：taskId、cloudClient、approvalStore
        VmTools vmTools = new VmTools(taskId, cloudClient, approvalStore);
        // TODO 2：调模型拿到回答，和 9a 的写法一样：
        //   chatClient.prompt() → .system(SYSTEM) → .user(question) → .tools(...) → .call() → .content()
        String content = chatClient.prompt().system(SYSTEM).user(question).tools(vmTools).call().content();

        // TODO 3：返回 new TaskView(任务号, 回答, 这个任务的审批单)
        //   审批单用 approvalStore.findByTaskId(...) 查
        List<Approval> byTaskId = approvalStore.findByTaskId(taskId);
        return new  TaskView(taskId, content, byTaskId);
    }
}
