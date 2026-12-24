package day9;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

/**
 * 给模型用的工具。查询类直接查；操作类只登记审批单，不执行。
 */
public class VmTools {

    private final VmService vmService;
    private final PendingOperations pending;

    public VmTools(VmService vmService, PendingOperations pending) {
        this.vmService = vmService;
        this.pending = pending;
    }

    /** 查询类：查错了也没损失，直接执行 */
    @Tool(name = "query_vm_status", description = "查询云主机当前的状态")
    public String queryVmStatus(@ToolParam(description = "云主机名称") String vmName) {
        System.out.println(">>> 框架调用了 query_vm_status，vmName = " + vmName);
        String status = vmService.getStatus(vmName);
        return status == null ? "没有找到云主机 " + vmName : vmName + " 当前状态：" + status;
    }

    /** 操作类：会影响业务，只登记，不执行 */
    @Tool(name = "shutdown_vm", description = "申请关闭一台云主机。调用后不会立即关机，需要人工确认后才会执行")
    public String shutdownVm(
            @ToolParam(description = "云主机名称") String vmName,
            @ToolParam(description = "关机原因，会展示给确认的人看") String reason) {
        System.out.println(">>> 框架调用了 shutdown_vm，vmName = " + vmName + "，reason = " + reason);

        // TODO 1：云主机不存在时（vmService.getStatus 返回 null），直接返回一句"没有找到云主机 xxx"
        String status = vmService.getStatus(vmName);
        if(status == null) return "没有找到云主机 "+ vmName;
        // TODO 2：用 pending.submit(...) 登记一张审批单，然后返回一句话告诉模型：
        //   编号是多少、现在还没有关机、正在等人工确认。
        //   注意：这里不能调 vmService.shutdown(...)
        PendingOperations.PendingOperation submit = pending.submit(vmName, reason);

        return "编号是"+submit.id()+"现在还没关机，正在等人工确认";
    }
}
