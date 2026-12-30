package cloudops.agent;

import cloudops.approval.Approval;

import java.util.List;

/** 返回给调用方的结果：任务号、模型的回答、这个任务等着审批的单子 */
public record TaskView(String taskId, String answer, List<Approval> approvals) {
}
