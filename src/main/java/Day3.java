import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * 第 2 天：在请求里附上一份"工具清单"，观察模型怎么"开单子"（Function Calling）。
 * 和 Day1 唯一的区别：body 里多了 tools 字段，去掉了 stream。
 */
public class Day3 {
    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("没有读到环境变量 DEEPSEEK_API_KEY，设置后需要重启 IDEA。");
            return;
        }

        // 第 3 步时，把这里换成"云盘挂载失败一般有哪些原因"，再跑一次对比
        String question = "云盘挂载失败一般有哪些原因";

        String body = """
                {
                  "model": "deepseek-chat",
                  "temperature": 0,
                  "messages": [
                                {"role": "system", "content": "你是一个云平台运维助手"},
                                {"role": "user", "content": "帮我查一下现在有哪些卡住的任务"},
                                {
                                  "role": "assistant",
                                  "content": "我来帮您查询卡住的任务。",
                                  "tool_calls": [
                                    {
                                      "id": "call_00_WiTs77Qnr19poCsGwYbJ8762",
                                      "type": "function",
                                      "function": {"name": "query_stuck_tasks", "arguments": "{\\"minutes\\": 30}"}
                                    }
                                  ]
                                },
                                {
                                  "role": "tool",
                                  "tool_call_id": "call_00_WiTs77Qnr19poCsGwYbJ8762",
                                  "content": "[{\\"taskId\\":\\"a1b2\\",\\"name\\":\\"创建云盘\\",\\"status\\":\\"运行中\\",\\"runningMinutes\\":45}]"
                                }
                              ],
                  "tools": [
                    {
                      "type": "function",
                      "function": {
                        "name": "query_stuck_tasks",
                        "description": "查询状态长时间停留在运行中的任务",
                        "parameters": {
                          "type": "object",
                          "properties": {
                            "minutes": {"type": "integer", "description": "运行超过多少分钟算卡住"}
                          },
                          "required": []
                        }
                      }
                    }
                  ]
                }
                """;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.deepseek.com/chat/completions"))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString());

        System.out.println("HTTP 状态码: " + response.statusCode());
        System.out.println(response.body());
    }
}
