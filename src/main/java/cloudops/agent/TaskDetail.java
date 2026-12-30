package cloudops.agent;

import cloudops.approval.Approval;

import java.util.List;

/** 查询任务时返回：全部从数据库读出来 */
public record TaskDetail(String taskId, TaskStatus status, List<AgentMessage> messages, List<Approval> approvals) {
}
