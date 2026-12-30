package cloudops.agent;

/** 任务走到哪一步了 */
public enum TaskStatus {
    RUNNING,            // 模型正在处理
    WAITING_APPROVAL,   // 等人审批
    WAITING_CALLBACK,   // 已发起操作，等云平台回调（第 3 步用）
    DONE,               // 完成
    FAILED              // 出错了
}
