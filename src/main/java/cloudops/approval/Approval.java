package cloudops.approval;

/**
 * 一张审批单。比 9a 多了 taskId：接口会同时处理很多人的任务，得知道这张单子是哪个任务的。
 */
public record Approval(String id, String taskId, String vmName, String reason) {
}
