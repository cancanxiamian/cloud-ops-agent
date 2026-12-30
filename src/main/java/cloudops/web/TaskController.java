package cloudops.web;

import cloudops.agent.AgentService;
import cloudops.agent.TaskView;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {

    private final AgentService agentService;

    public TaskController(AgentService agentService) {
        this.agentService = agentService;
    }

    // TODO 4：写发起任务的接口：POST /api/tasks，请求体是 StartTaskRequest，返回 TaskView。
    //   里面就一行：调 agentService.start(...)
    @PostMapping()
    public TaskView startTask(@RequestBody StartTaskRequest startTaskRequest) {
        TaskView start = agentService.start(startTaskRequest.question());
        return start;
    }
}
