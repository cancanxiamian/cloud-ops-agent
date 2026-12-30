package cloudops.agent;

import cloudops.approval.Approval;
import cloudops.approval.ApprovalStore;
import cloudops.cloud.CloudClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * 和 9a 的 VmTools 一样，多了一个 taskId，登记审批单时带上。
 * 注意它没有 @Component：每个任务要 new 一个自己的，不能大家共用，否则 taskId 会串。
 */
public class VmTools {

    private static final Logger log = LoggerFactory.getLogger(VmTools.class);

    private final String taskId;
    private final CloudClient cloudClient;
    private final ApprovalStore approvalStore;

    public VmTools(String taskId, CloudClient cloudClient, ApprovalStore approvalStore) {
        this.taskId = taskId;
        this.cloudClient = cloudClient;
        this.approvalStore = approvalStore;
    }

    @Tool(name = "query_vm_status", description = "查询云主机当前的状态")
    public String queryVmStatus(@ToolParam(description = "云主机名称") String vmName) {
        log.info("[{}] 模型调用 query_vm_status，vmName={}", taskId, vmName);
        String status = cloudClient.getStatus(vmName);
        return status == null ? "没有找到云主机 " + vmName : vmName + " 当前状态：" + status;
    }

    @Tool(name = "shutdown_vm", description = "申请关闭一台云主机。调用后不会立即关机，需要人工确认后才会执行")
    public String shutdownVm(
            @ToolParam(description = "云主机名称") String vmName,
            @ToolParam(description = "关机原因，会展示给确认的人看") String reason) {
        log.info("[{}] 模型调用 shutdown_vm，vmName={}，reason={}", taskId, vmName, reason);
        if (cloudClient.getStatus(vmName) == null) {
            return "没有找到云主机 " + vmName;
        }
        Approval approval = approvalStore.submit(taskId, vmName, reason);
        return "已登记关机申请，编号 " + approval.getId() + "。云主机还没有关机，正在等待人工确认";
    }
}
