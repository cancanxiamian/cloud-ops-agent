package cloudops.agent;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/** 继承 BaseMapper 就有了现成的增删改查，不用写 SQL */
@Mapper
public interface MessageMapper extends BaseMapper<AgentMessage> {
}
