package cloudops.approval;

import cloudops.agent.AgentMessage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 读写 agent_approval 表。第 1 步是存在内存的 Map 里，现在换成数据库，重启也不会丢 */
@Repository
public class ApprovalStore {

    private final ApprovalMapper approvalMapper;

    public ApprovalStore(ApprovalMapper approvalMapper) {
        this.approvalMapper = approvalMapper;
    }

    /** 登记一张新的审批单，状态是待审批 */
    public Approval submit(String taskId, String vmName, String reason) {
        Approval approval = new Approval();
        // 编号不再用 1、2、3：重启后又从 1 开始，会和数据库里已有的撞号
        approval.setId("op-" + UUID.randomUUID().toString().substring(0, 8));

        approval.setTaskId(taskId);
        approval.setVmName(vmName);
        approval.setReason(reason);
        approval.setStatus(ApprovalStatus.PENDING);   // createdAt 不填，由数据库写当前时间
        approvalMapper.insert(approval);

        return approval;
    }

    /** 查某一个任务的审批单，先提交的排前面 */
    public List<Approval> findByTaskId(String taskId) {
        // TODO 2：照着 MessageStore.findByTaskId 写，把 return List.of() 换掉。
        //   条件是 taskId 相等，按 createdAt 从小到大排
        return approvalMapper.selectList(Wrappers.<Approval>lambdaQuery().
                eq(Approval::getTaskId, taskId).orderByAsc(Approval::getCreatedAt));

    }
}
