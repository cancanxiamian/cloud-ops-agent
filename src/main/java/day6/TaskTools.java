package day6;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;

public class TaskTools {
    static final String FAKE_STUCK_TASKS = """
        [{"taskId":"a1b2","name":"创建云盘","status":"运行中","runningMinutes":45},
         {"taskId":"c3d4","name":"挂载云盘","status":"运行中","runningMinutes":120}]
        """;
    static final String FAKE_DETAIL_A1B2 = """
        {"taskId":"a1b2","name":"创建云盘","volumeName":"data-disk-01","sizeGB":100,
         "currentStep":"等待存储后端回调","lastLog":"已向存储后端发送创建请求，10:02 之后没有收到任何回复"}
        """;
    static final String FAKE_DETAIL_C3D4 = """
        {"taskId":"c3d4","name":"挂载云盘","volumeName":"log-disk-02","vmName":"web-server-01",
         "currentStep":"等待云主机确认挂载","lastLog":"云主机 web-server-01 已关机，挂载指令无法下发"}
        """;

    @Tool(name = "query_stuck_tasks", description = "查询状态长时间停留在运行中的任务")
    public String queryStuckTasks(
            @ToolParam(description = "运行超过多少分钟算卡住，默认 30", required = false) Integer minutes) {
        if (minutes == null || minutes < 0) {
            minutes = 30;
        }
        System.out.println(">>> 框架调用了 query_stuck_tasks，minutes = " + minutes);
        return FAKE_STUCK_TASKS;
    }

    @Tool(name = "query_task_detail", description = "根据任务 ID 查询任务详情，包括当前执行到哪一步、最后一条日志")
    public String queryTaskDetail(@ToolParam(description = "任务 ID") String taskId) {

        System.out.println(">>> 框架调用了 query_task_detail，taskId = " + taskId);
        return switch (taskId){
            case "a1b2" -> FAKE_DETAIL_A1B2;
            case "c3d4" -> FAKE_DETAIL_C3D4;
            case null, default -> "没有找到" + taskId + "对应的任务详情";
        };
    }
}