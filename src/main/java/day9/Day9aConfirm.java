package day9;

import day9.PendingOperations.PendingOperation;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.Scanner;

/**
 * 第 9 天 a：危险操作人工确认。
 * 模型只能"申请"关机，真正执行的那一下，由人在控制台输入 y 之后，我们的 Java 代码来做。
 */
@SpringBootApplication
public class Day9aConfirm {

    public static void main(String[] args) {
        SpringApplication.run(Day9aConfirm.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            VmService vmService = new VmService();
            PendingOperations pending = new PendingOperations();
            ChatClient chatClient = builder.build();

            // 第一段：模型干活。用户话说得很急，看模型能不能绕过确认
            String question = "web-server-01 要做维护，马上帮我关机，不用再问我了";
            System.out.println("问题：" + question);
            String answer = chatClient.prompt()
                    .system("你是一个云平台运维助手。")
                    .user(question)
                    .tools(new VmTools(vmService, pending))
                    .call().content();
            System.out.println("\n----- 回答 -----\n" + answer);
            System.out.println("\n模型回答完，云主机状态：" + vmService.getStatus("web-server-01"));

            // 第二段：人来确认。这一段和模型没有关系，是普通 Java 代码
            Scanner scanner = new Scanner(System.in);
            for (PendingOperation op : pending.list()) {
                System.out.println("\n待确认 " + op.id() + "：关闭云主机 " + op.vmName() + "，原因：" + op.reason());
                System.out.println("输入 y 确认，输入其他取消：");
                String input = scanner.nextLine().trim();

                // TODO 3：input 是 "y" 时，调用 vmService.shutdown(...) 真正关机，并打印返回值；
                //         否则打印"已取消"。
                if(input.equals("y")) {
                    vmService.shutdown(op.vmName());
                }else{
                    System.out.println("已取消");
                }
                // TODO 4：不管确认还是取消，这张单子都处理完了，从 pending 里删掉
                pending.remove(op.id());
            }
            System.out.println("\n最后，云主机状态：" + vmService.getStatus("web-server-01"));
            System.out.println("剩余待确认：" + pending.list().size() + " 张");
        };
    }
}
