package day9c;

import day9.PendingOperations;
import day9.PendingOperations.PendingOperation;
import day9.VmTools;
import day9c.TaskStore.SavedMessage;
import day9c.TaskStore.TaskState;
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
 * 第 9 天 c：把进度存下来，重启也能接着干。
 * 和 9b 的区别：没有 while 循环了。程序每次启动只走一步，走完存进度、退出；下次启动从进度文件接着走。
 */
@SpringBootApplication
public class Day9cPersist {

    public static void main(String[] args) {
        SpringApplication.run(Day9cPersist.class, args);
    }

    @Bean
    CommandLineRunner run(ChatClient.Builder builder) {
        return args -> {
            FileVmService vmService = new FileVmService();
            PendingOperations pending = new PendingOperations();
            VmTools tools = new VmTools(vmService, pending);
            TaskStore store = new TaskStore();
            List<Message> messages = new ArrayList<>();

            if (store.exists()) {
                System.out.println("===== 发现没做完的任务，接着干 =====");
                TaskState state = store.load();

                // TODO 3：把存下来的东西放回内存，两个 for 循环：
                //   state.messages() 里的每一条，用 TaskStore.toMessage(...) 转回来，加进 messages
                state.messages().forEach(e -> {
                    messages.add(TaskStore.toMessage(e));
                });
                //   state.pending() 里的每一张单子，用 pending.restore(...) 放回去
                state.pending().forEach(pending::restore);
                System.out.println("恢复了 " + messages.size() + " 条对话，" + pending.list().size() + " 张审批单");

                confirm(pending, vmService, messages);
            } else {
                System.out.println("===== 新任务 =====");
                vmService.reset();
                String question = "web-server-01 和 db-server-01 要做维护。先关 web-server-01，确定它关机成功之后，再关 db-server-01";
                System.out.println("问题：" + question);
                messages.add(new UserMessage(question));
            }

            // 不管是新任务还是接着干，都是把整个对话发给模型，让它走下一步
            String answer = builder.build().prompt()
                    .system("你是一个云平台运维助手。用中文回答。")
                    .messages(messages)
                    .tools(tools)
                    .call().content();
            System.out.println("\n----- 模型 -----\n" + answer);
            messages.add(new AssistantMessage(answer));

            // TODO 4：决定存进度还是结束。
            //   pending.list() 是空的：没有要等的了，store.clear()，打印"任务结束"
            //   不是空的：store.save(messages, pending.list())，打印"进度已保存，重新运行程序来审批"
            if(pending.list().isEmpty()){
                store.clear();
            }else {
                store.save(messages, pending.list());
            }
            System.out.println("当前状态：web-server-01 " + vmService.getStatus("web-server-01")
                    + "，db-server-01 " + vmService.getStatus("db-server-01"));
        };
    }

    /** 和 9b 一样：逐张问人，执行或取消，再把结果写进对话 */
    static void confirm(PendingOperations pending, FileVmService vmService, List<Message> messages) {
        Scanner scanner = new Scanner(System.in);
        for (PendingOperation op : pending.list()) {
            System.out.println("\n待确认 " + op.id() + "：关闭云主机 " + op.vmName() + "，原因：" + op.reason());
            System.out.println("输入 y 确认，输入其他取消：");
            String result = scanner.nextLine().trim().equals("y")
                    ? vmService.shutdown(op.vmName())
                    : "用户取消了，" + op.vmName() + " 没有关机";
            pending.remove(op.id());
            messages.add(new UserMessage("审批单 " + op.id() + " 的处理结果：" + result + "。请根据结果继续完成任务"));
        }
    }
}
