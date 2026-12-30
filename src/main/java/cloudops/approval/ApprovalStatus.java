package cloudops.approval;

/** 审批单的状态。要分清"还没批"和"被拒绝"，所以是三种，不是两种 */
public enum ApprovalStatus {
    PENDING,    // 待审批
    APPROVED,   // 已批准
    REJECTED    // 已拒绝
}
