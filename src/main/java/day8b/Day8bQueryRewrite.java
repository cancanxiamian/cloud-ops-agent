package day8b;

import day6.TaskTools;
import day8.Day8aRetrievalEval;
import day8.Day8aRetrievalEval.EvalCase;
import day8.Day8aRetrievalEval.Result;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;

import java.util.ArrayList;
import java.util.List;

/**
 * 第 8 天 b：查询改写。
 * 检索之前先让大模型把用户的问题改写一遍，再拿改写后的问题去查。
 * 用 8a 的评估集对比：原问题 vs 改写后，分数是涨了还是跌了。
 *
 * 实验结论：第一版提示词改写后 Hit@1 从 0.92 掉到 0.75，因为加进了"原因""排查步骤"这类每篇手册都有的词，
 * 把检索带偏了。禁止加这类词、保留用户原词之后回到 0.92，和不改写持平。
 * 所以对这种简短直接的问题，查询改写没有带来提升。
 */
@SpringBootApplication
public class Day8bQueryRewrite {

    public static void main(String[] args) {
        SpringApplication.run(Day8bQueryRewrite.class, args);
    }

    @Bean
    VectorStore vectorStore(EmbeddingModel embeddingModel,
                            @Value("classpath:runbooks/*.md") Resource[] runbooks) {
        return Day8aRetrievalEval.buildStore(embeddingModel, runbooks);
    }

    // TODO 1：写改写提示词（这次的核心）。
    //   这段话是给"改写模型"看的，它要把用户的问题改成更适合去手册里检索的一句话。想清楚：
    //   - 手册是什么样的：4 篇云平台运维手册，每篇分"现象 / 可能原因 / 排查步骤 / 处理办法"
    //   - 用户问题里，哪部分是关键（比如"卡在那"和"没成功"，哪个更说明问题）
    //   - 口语怎么变成手册里的说法（"硬盘"→"云盘"？）
    //   - 不许干什么：不要回答问题、不要编问题里没有的信息
    //   - 输出格式：只输出改写后的那一句，不要解释（否则解释的话也会被拿去检索）
    static final String REWRITE_PROMPT = """
            改写准备用来与向量库检索匹配的用户问题。并改写，不要回答问题，不要编问题没有的信息。
            不要添加"原因""排查步骤""怎么办"这类每篇手册都有的词。
            保留用户描述现象时用的原词，比如"看不到""卡住""运行中"，不要换成书面说法。
            你只需要输出改写后的一句，无需解释。
            """;

    @Bean
    CommandLineRunner run(ChatClient.Builder builder, VectorStore store,
                          @Value("classpath:eval/retrieval-cases.txt") Resource casesFile) {
        return args -> {
            ChatClient chatClient = builder.build();
            List<EvalCase> cases = Day8aRetrievalEval.loadCases(casesFile);

            List<Result> before = new ArrayList<>();
            List<Result> after = new ArrayList<>();
            for (EvalCase c : cases) {
                String rewritten = rewrite(chatClient, c.question());

                // 同一道题、同一个标准答案，分别拿原问题和改写后的问题去查
                Result r1 = Day8aRetrievalEval.evaluate(store, c, c.question());
                Result r2 = Day8aRetrievalEval.evaluate(store, c, rewritten);
                before.add(r1);
                after.add(r2);

                System.out.printf("%n原问题：%s%n改写后：%s%n", c.question(), rewritten);
                System.out.printf("  原问题 [%s] %.4f  %s%n", Day8aRetrievalEval.tag(r1), r1.top1Score(), r1.top1Desc());
                System.out.printf("  改写后 [%s] %.4f  %s%n", Day8aRetrievalEval.tag(r2), r2.top1Score(), r2.top1Desc());
            }

            System.out.println("\n==================== 原问题 ====================");
            Day8aRetrievalEval.printSummary(before);
            System.out.println("\n==================== 改写后 ====================");
            Day8aRetrievalEval.printSummary(after);
        };
    }

    /** 调大模型改写问题 */
    static String rewrite(ChatClient chatClient, String question) {
        // TODO 2：用 chatClient 调模型：system 放 REWRITE_PROMPT，user 放 question，返回 content()
        //   和 Day6、7c 里的写法一样：chatClient.prompt().system(...).user(...).call().content()
        return chatClient.prompt()
                .system(REWRITE_PROMPT)
                .user(question)
                .tools()
                .call().content();
    }
}
