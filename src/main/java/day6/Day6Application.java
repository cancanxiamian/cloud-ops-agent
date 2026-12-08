package day6;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

/**
 * 第 6 天：用 Spring AI 重写 Day5。
 * Day5 里手写的 while 循环、拼 messages、解析 tool_calls、回传 tool 消息，全部由框架完成。
 *
 * 注意：Spring Boot 应用必须放在包里（这里是 day6），不能放在默认包，否则组件扫描会扫整个 classpath。
 */
@SpringBootApplication
public class Day6Application {

    public static void main(String[] args) {
        SpringApplication.run(Day6Application.class, args);
    }

    /** 程序启动后自动执行这里的代码，相当于 Day5 的 main 方法 */
    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            // ChatClient.Builder 由 Spring AI 自动配置好：DeepSeek 地址、key、模型名都从 application.yml 读
            ChatClient chatClient = builder
                    .defaultAdvisors(new SimpleLoggerAdvisor())   // 打印请求和响应日志
                    .build();

            // TODO：用 chatClient 发起对话
            System.out.println("-------------------------");
            System.out.println(chatClient.prompt()
                    .system("你是一个云平台运维助手")
                    .user("有没有卡住的任务？把卡得最久的那个的详情告诉我，并分析可能的原因")
                    .tools(new TaskTools())
                    .call().content());
            //   .prompt() → .system(...) → .user(...) → .tools(new TaskTools()) → .call() → .content()
            //   拿到最终回答字符串，打印出来
        };
    }
}
