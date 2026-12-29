package day9d;

import day9.PendingOperations;
import day9.PendingOperations.PendingOperation;
import day9.VmTools;
import day9d.AsyncVmService.Callback;
import day9d.AsyncVmService.Mode;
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
import java.util.concurrent.TimeUnit;

/**
 * 第 9 天 d：异步任务。
 * 人批准之后只是"发起"关机，拿到任务号；要等云平台的回调，才知道到底成没成。
 * 流程和 9b 一样，只是中间多了一次等待（waitForResult）。这节先不带存档，免得两件事搅在一起。
 */
@SpringBootApplication
public class Day9dAsync {

    public static void main(String[] args) {
        SpringApplication.run(Day9dAsync.class, args);
    }

    /** 等回调，把结果变成一句给模型看的话。最多等 8 秒 */
    static String waitForResult(AsyncVmService cloud, String jobId, String vmName) throws InterruptedException {
        // TODO 1：从回调队列里取一条消息，最多等 8 秒：cloud.callbacks().poll(8, TimeUnit.SECONDS)
        //   等到了返回 Callback，8 秒内没等到返回 null
        Callback callback = cloud.callbacks().poll(8, TimeUnit.SECONDS);
        // TODO 2：callback 是 null，说明回调一直没来。不能当成功，也不能当失败，
        //   要主动问云平台：cloud.queryJob(jobId)，把"没收到回调"和查到的状态拼成一句话返回
        if(callback == null) {
            String s = cloud.queryJob(jobId);
            return vmName + " 的关机任务 " + jobId + " 没收到回调，主动查询到的状态是：" + s;
        }
        // TODO 3：callback.success() 是 true，返回"xxx 已关机"；
        //   是 false，返回"xxx 关机失败，原因：..."，原因用 callback.reason()
        return callback.success() ? vmName+" 已关机" : vmName +" 关机失败，原因：" + callback.reason();
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            Scanner scanner = new Scanner(System.in);
            System.out.println("关第一台机器时，模拟哪种回调？1 成功  2 失败  3 回调丢了");
            Mode mode = switch (scanner.nextLine().trim()) {
                case "2" -> Mode.FAIL;
                case "3" -> Mode.LOST;
                default -> Mode.SUCCESS;
            };
            System.out.println("本次模拟：" + mode);

            AsyncVmService cloud = new AsyncVmService(mode);
            PendingOperations pending = new PendingOperations();
            VmTools tools = new VmTools(cloud, pending);
            ChatClient chatClient = builder.build();

            String question = "web-server-01 和 db-server-01 要做维护。先关 web-server-01，确定它关机成功之后，再关 db-server-01";
            System.out.println("问题：" + question);
            List<Message> messages = new ArrayList<>();
            messages.add(new UserMessage(question));
            ask(chatClient, messages, tools);

            while (!pending.list().isEmpty()) {
                PendingOperation op = pending.list().get(0);
                System.out.println("\n待确认 " + op.id() + "：关闭云主机 " + op.vmName() + "，原因：" + op.reason());
                System.out.println("输入 y 确认，输入其他取消：");
                String input = scanner.nextLine().trim();
                pending.remove(op.id());

                String result;
                if (input.equals("y")) {
                    // 和 9b 的区别就在这两行：以前 shutdown 直接给结果，现在先发起，再等
                    String jobId = cloud.startShutdown(op.vmName());
                    System.out.println("已发起关机，任务号 " + jobId + "，此刻状态：" + cloud.getStatus(op.vmName()) + "，等回调...");
                    result = waitForResult(cloud, jobId, op.vmName());
                } else {
                    result = "用户取消了，" + op.vmName() + " 没有关机";
                }
                System.out.println("告诉模型的结果：" + result);

                messages.add(new UserMessage("审批单 " + op.id() + " 的处理结果：" + result + "。请根据结果继续完成任务"));
                ask(chatClient, messages, tools);
            }

            System.out.println("\n最后状态：web-server-01 " + cloud.getStatus("web-server-01")
                    + "，db-server-01 " + cloud.getStatus("db-server-01"));
        };
    }

    /** 和 9b 一样：把整个对话发给模型，回答也记进对话 */
    static void ask(ChatClient chatClient, List<Message> messages, VmTools tools) {
        String answer = chatClient.prompt()
                .system("你是一个云平台运维助手。用中文回答。")
                .messages(messages)
                .tools(tools)
                .call().content();
        System.out.println("\n----- 模型 -----\n" + answer);
        messages.add(new AssistantMessage(answer));
    }
}
