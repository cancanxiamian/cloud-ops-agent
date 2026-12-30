package cloudops.agent;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 一句对话，对应 agent_message 表的一行 */
@Data
@TableName("agent_message")
public class AgentMessage {

    @TableId(type = IdType.AUTO)    // 数据库自增
    private Long id;
    private String taskId;
    private Integer seq;            // 这个任务的第几句
    private String role;            // user / assistant
    private String content;
    private LocalDateTime createdAt;
}
