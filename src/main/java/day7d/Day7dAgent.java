package day7d;

import day6.TaskTools;
import day7b.Day7bRetrieval;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.vectorstore.SimpleVectorStore;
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
 * 第 7 天 d：Agent + RAG。
 * 模型手里有三个工具：查卡住的任务、查任务详情（Day6）、查运维手册（RunbookTools）。
 * 它自己决定先调哪个、要不要查手册、拿什么词去查。
 */
@SpringBootApplication
public class Day7dAgent {

    public static void main(String[] args) {
        SpringApplication.run(Day7dAgent.class, args);
    }

    /** 和 7c 一模一样：启动时把手册读进来、按标题切块、存进向量库 */
    @Bean
    VectorStore vectorStore(EmbeddingModel embeddingModel,
                            @Value("classpath:runbooks/*.md") Resource[] runbooks) {
        List<Document> chunks = new ArrayList<>();
        for (Resource r : runbooks) {
            for (Document doc : new TextReader(r).get()) {
                chunks.addAll(Day7bRetrieval.splitByHeading(doc));
            }
        }
        VectorStore store = SimpleVectorStore.builder(embeddingModel).build();
        store.add(chunks);
        System.out.println("向量库就绪：" + chunks.size() + " 块");
        return store;
    }

    // 故意不在系统提示词里提"手册"，看模型光凭工具的 description 会不会自己想到去查
    static final String SYSTEM = "你是一个云平台运维助手。";

    @Bean
    CommandLineRunner run(ChatClient.Builder builder, VectorStore store) {
        return args -> {
            ChatClient chatClient = builder.build();

            List<String> questions = List.of(
                    "有没有卡住的任务？挑卡得最久的那个，查清楚原因，告诉我该怎么处理",
                    "云主机可以热迁移吗？");

            for (String question : questions) {
                System.out.println("\n==================== 问题：" + question);
                String answer = chatClient.prompt()
                        .system(SYSTEM)
                        .user(question)
                        .tools(new TaskTools(), new RunbookTools(store))   // 和 Day6 一样，只是多了一个工具对象
                        .call().content();
                System.out.println("\n----- 回答 -----\n" + answer);
            }
        };
    }
}
