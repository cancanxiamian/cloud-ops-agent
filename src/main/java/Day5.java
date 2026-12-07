import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * 第 5 天：用 while 循环让程序自动完成"模型开单子 → 执行工具 → 回传结果"，直到模型给出最终回答（ReAct）。
 */
public class Day5 {

    static final ObjectMapper MAPPER = new ObjectMapper();
    static final HttpClient HTTP = HttpClient.newHttpClient();

    /** 工具清单：两个工具。第二个工具需要第一个工具查出来的 taskId。 */
    static final String TOOLS = """
        [
          {
            "type": "function",
            "function": {
              "name": "query_stuck_tasks",
              "description": "查询状态长时间停留在运行中的任务",
              "parameters": {
                "type": "object",
                "properties": {
                  "minutes": {"type": "integer", "description": "运行超过多少分钟算卡住，默认 30"}
                },
                "required": []
              }
            }
          },
          {
            "type": "function",
            "function": {
              "name": "query_task_detail",
              "description": "根据任务 ID 查询任务详情，包括当前执行到哪一步、最后一条日志",
              "parameters": {
                "type": "object",
                "properties": {
                  "taskId": {"type": "string", "description": "任务 ID"}
                },
                "required": ["taskId"]
              }
            }
          }
        ]
        """;

    // ---------- 假数据：模拟真实系统的返回 ----------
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

    public static void main(String[] args) throws Exception {
        // TODO 1：用 MAPPER.createArrayNode() 建 messages，放入 system 和 user 两条消息
        //         user 的问题用："有没有卡住的任务？把卡得最久的那个的详情告诉我，并分析可能的原因"
        ArrayNode messages = MAPPER.createArrayNode();
        messages.addObject().put("role", "system").put("content", "你是一个云平台运维助手");
        messages.addObject().put("role", "user").put("content", "有没有卡住的任务？把卡得最久的那个的详情告诉我，并分析可能的原因");
        System.out.println(messages.toPrettyString());
        // TODO 2：写 while 循环（最多循环 5 次，防止死循环）
        //   ① 组装请求体：model、temperature、messages、tools（TOOLS 要先 readTree 成 JsonNode）
        //   ② 调 callModel 拿到返回，取出 choice 和 message
        //   ③ 把 message 原样追加进 messages
        //   ④ finish_reason 是 stop：打印 content，结束循环
        //   ⑤ 否则遍历 tool_calls：调 callTool 执行，再把结果作为 role=tool 的消息追加进 messages
        int count = 0;
        JsonNode tools = MAPPER.readTree(TOOLS);
        for (int round = 1; round <= 5; round++) {
            ObjectNode body = MAPPER.createObjectNode();
            body.put("model", "deepseek-flash");
            body.put("temperature", 0 );
            body.set("messages", messages);
            body.set("tools", tools);

            //2发请求
            JsonNode root = callModel(body);
            System.out.println("-------------------");
            System.out.println("请求返回过来的东西: " + root.toPrettyString());
            System.out.println("-------------------");
            JsonNode choice = root.get("choices").get(0);
            JsonNode message = choice.get("message");
            String finishReason = choice.get("finish_reason").asText();
            messages.add(message);
            System.out.println("第 " + round + " 轮，finish_reason: " + finishReason);

            if("stop".equals(finishReason)) {
                System.out.println("最终回答："+ message.get("content").asText());
                break;
            }

            for (JsonNode call : message.path("tool_calls")) {
                String name = call.get("function").get("name").asText();
                String argsText = call.get("function").get("arguments").asText();          // 取 arguments 字符串，Day4 写过
                JsonNode arguments = MAPPER.readTree(argsText);       // 把字符串再解析成节点，Day4 写过
                String result = callTool(name, arguments);
                System.out.println("  调用 " + name + " " + argsText);
                System.out.println("  → " + MAPPER.readTree(result).toPrettyString());

                ObjectNode toolMsg = messages.addObject();
                toolMsg.put("role", "tool");
                toolMsg.put("tool_call_id", call.get("id").asText());   // 单子 id，Day4 写过
                toolMsg.put("content", result);
            }
        }
    }

    /**
     * TODO 3：根据工具名执行对应的"假工具"，返回结果字符串。
     * query_task_detail 要根据 taskId 返回不同的假数据，taskId 不存在时返回 {"error":"任务不存在"}。
     * 工具名不认识时也要返回一个错误 JSON，而不是抛异常。
     */
    static String callTool(String name, JsonNode arguments) throws JsonProcessingException {

        return switch (name) {
            case "query_stuck_tasks" -> FAKE_STUCK_TASKS;
            case "query_task_detail" -> switch (arguments.path("taskId").asText()) {
                case "a1b2" -> FAKE_DETAIL_A1B2;
                case "c3d4" -> FAKE_DETAIL_C3D4;
                default -> "{\"error\":\"任务不存在\"}";
            };
            default -> "{\"error\":\"未知工具：" + name + "\"}";
        };
    }

    /** 发送请求体，返回解析好的 JSON 根节点。HTTP 状态码不是 200 时直接抛异常。 */
    static JsonNode callModel(ObjectNode body) throws Exception {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            throw new IllegalStateException("没有读到环境变量 DEEPSEEK_API_KEY，设置后需要重启 IDEA。");
        }
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create("https://api.deepseek.com/chat/completions"))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + apiKey)
            .POST(HttpRequest.BodyPublishers.ofString(MAPPER.writeValueAsString(body)))
            .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("HTTP " + response.statusCode() + ": " + response.body());
        }
        return MAPPER.readTree(response.body());
    }
}
