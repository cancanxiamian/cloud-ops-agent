package cloudops.agent;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 任务，对应 agent_task 表的一行 */
@Data
@TableName("agent_task")
public class AgentTask {

    @TableId(type = IdType.INPUT)   // 任务号由我们自己生成，不用数据库自增
    private String id;
    private TaskStatus status;
    private LocalDateTime createdAt;   // 自动对应 created_at 列；插入时不填，由数据库写当前时间
}
