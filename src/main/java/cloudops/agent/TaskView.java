package cloudops.agent;

import cloudops.approval.Approval;

import java.util.List;

/** 发起任务后返回：任务号、走到哪一步了、模型的回答、这个任务的审批单 */
public record TaskView(String taskId, TaskStatus status, String answer, List<Approval> approvals) {
}
