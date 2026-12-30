package cloudops.web;

import cloudops.agent.AgentService;
import cloudops.agent.TaskDetail;
import cloudops.agent.TaskView;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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

    /** 发起任务：POST /api/tasks */
    @PostMapping()
    public TaskView startTask(@RequestBody StartTaskRequest startTaskRequest) {
        TaskView start = agentService.start(startTaskRequest.question());
        return start;
    }

    /** 查询任务：GET /api/tasks/{taskId}，查不到返回 404 */
    @GetMapping("/{taskId}")
    public ResponseEntity<TaskDetail> getTask(@PathVariable String taskId) {
        return ResponseEntity.of(agentService.find(taskId));
    }
}
