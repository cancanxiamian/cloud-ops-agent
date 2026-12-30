package cloudops.approval;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 一张审批单，对应 agent_approval 表的一行 */
@Data
@TableName("agent_approval")
public class Approval {

    @TableId(type = IdType.INPUT)   // 编号由我们自己生成
    private String id;
    private String taskId;
    private String vmName;
    private String reason;
    private ApprovalStatus status;
    private LocalDateTime createdAt;
}
