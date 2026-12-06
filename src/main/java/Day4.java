import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * 用 Jackson 解析返回结果，取出 finish_reason、工具名、参数、单子 id
 */
public class Day4 {
    public static void main(String[] args) throws Exception {
        String apiKey = System.getenv("DEEPSEEK_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            System.err.println("没有读到环境变量 DEEPSEEK_API_KEY，设置后需要重启 IDEA。");
            return;
        }


        String question = "帮我查一下现在有哪些卡住的任务";

        String body = """
            {
              "model": "deepseek-chat",
              "temperature": 0,
              "messages": [
                {"role": "system", "content": "你是一个云平台运维助手"},
                {"role": "user", "content": "%s"}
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
            """.formatted(question);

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
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode jsonNode = objectMapper.readTree(response.body());
        JsonNode choice = jsonNode.get("choices").get(0);
        System.out.println("-------------------");
        System.out.println("finish_reason: "+ choice.get("finish_reason").asText());
        for (JsonNode node : choice.get("message").path("tool_calls")) {
            System.out.println("name: "+ node.get("function").get("name").asText());
            String arguments = node.get("function").get("arguments").asText();
            System.out.println("arguments: "+ arguments);
            System.out.println("minutes: "+objectMapper.readTree(arguments).path("minutes").asInt(30));

            System.out.println("id: "+ node.get("id").asText());
        }
        System.out.println("-------------------");
    }
}
