package day9b;

import day9.PendingOperations;
import day9.PendingOperations.PendingOperation;
import day9.VmService;
import day9.VmTools;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

/**
 * 第 9 天 b：确认之后，把结果告诉模型，让它接着干。
 * 模型自己没有记忆，所以"接着干" = 把之前的对话 + 这次的结果，一起重新发给它。
 */
@SpringBootApplication
public class Day9bResume {

    public static void main(String[] args) {
        SpringApplication.run(Day9bResume.class, args);
    }

    /** 把整个对话发给模型，拿到回答，并把回答也记进对话里 */
    static String ask(ChatClient chatClient, List<Message> messages, VmTools tools) {
        String answer = chatClient.prompt()
                .system("你是一个云平台运维助手。")
                .messages(messages)          // 以前用 .user(一句话)，现在发整个对话列表
                .tools(tools)
                .call().content();
        System.out.println("\n----- 模型 -----\n" + answer);

        // TODO 1：把模型的回答也加进 messages，用 new AssistantMessage(answer)。
        //   不加的话，下一次它就不知道自己说过什么（和 Day3 多轮对话一样）
        messages.add(new AssistantMessage(answer));
        return answer;
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            VmService vmService = new VmService();
            PendingOperations pending = new PendingOperations();
            VmTools tools = new VmTools(vmService, pending);
            ChatClient chatClient = builder.build();
            Scanner scanner = new Scanner(System.in);

            // 这个任务有先后：第一台关成功了，才能关第二台。所以模型必须知道第一台的结果
            String question = "web-server-01 和 db-server-01 要做维护。先关 web-server-01，确定它关机成功之后，再关 db-server-01";
            System.out.println("问题：" + question);

            List<Message> messages = new ArrayList<>();   // 整个对话都存在这里
            messages.add(new UserMessage(question));
            ask(chatClient, messages, tools);

            // 只要还有没处理的审批单，就继续：人确认 → 执行 → 告诉模型 → 模型接着干（可能又提交新的单子）
            while (!pending.list().isEmpty()) {
                PendingOperation op = pending.list().get(0);
                System.out.println("\n待确认 " + op.id() + "：关闭云主机 " + op.vmName() + "，原因：" + op.reason());
                System.out.println("输入 y 确认，输入其他取消：");
                String input = scanner.nextLine().trim();

                // 和 9a 一样，只是把结果存进变量，等会儿要告诉模型
                String result;
                if (input.equals("y")) {
                    result = vmService.shutdown(op.vmName());
                } else {
                    result = "用户取消了，" + op.vmName() + " 没有关机";
                }
                pending.remove(op.id());

                // TODO 2：把结果告诉模型。往 messages 里加一条 new UserMessage(...)，
                //   内容写清楚：哪张单子（op.id()）、结果是什么（result）、请它继续完成任务
                messages.add(new UserMessage("%s结果是%s，请继续完成任务".formatted(op.id(), result)));
                // TODO 3：再调一次 ask(...)，让模型接着干
                ask(chatClient, messages, tools);
            }

            System.out.println("\n最后状态：web-server-01 " + vmService.getStatus("web-server-01")
                    + "，db-server-01 " + vmService.getStatus("db-server-01"));
        };
    }
}
