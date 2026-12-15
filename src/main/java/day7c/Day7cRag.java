package day7c;

import day7b.Day7bRetrieval;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.vectorstore.SearchRequest;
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
 * 第 7 天 c：手写 RAG。检索（R）→ 把资料塞进提示词（A）→ 让模型根据资料回答（G）。
 * 每个问题问两遍：不带资料 vs 带资料，对比回答有什么不同。
 */
@SpringBootApplication
public class Day7cRag {

    public static void main(String[] args) {
        SpringApplication.run(Day7cRag.class, args);
    }

    /**
     * 向量库做成一个 Bean：启动时把手册读进来、按标题切块、存进去。就是 7b 的前半段。
     */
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

    // TODO 2：写系统提示词，告诉模型怎么用这些资料。至少写清楚三条规则：
    //   ① 只根据给出的资料回答
    //   ② 资料里没有的，直接说"手册中没有相关内容"，不要自己编
    //   ③ 如果用到了资料，在回答末尾注明参考了哪个文件；没有用到就不要注明
    static final String SYSTEM = """
            你是一个云平台运维助手。
            ① 只根据给出的资料回答
            ② 资料里没有的，直接说"手册中没有相关内容"，不要自己编
            ③ 如果用到了资料，在回答末尾注明参考了哪个文件；没有用到就不要注明
            """;

    @Bean
    CommandLineRunner run(ChatClient.Builder builder, VectorStore store) {
        return args -> {
            ChatClient chatClient = builder.build();

            List<String> questions = List.of(
//                    "挂载任务一直卡在运行中不结束，可能是什么原因？",   // 手册里有
                    "云主机可以热迁移吗？");                         // 手册里没有，看模型会不会编

            for (String question : questions) {
//                System.out.println("\n==================== 问题：" + question);
//
//                // ===== 第一遍：不带资料，直接问 =====
//                String plain = chatClient.prompt()
//                        .user(question)
//                        .call().content();
//                System.out.println("\n----- 不带资料的回答 -----\n" + plain);
//
//                // ===== 第二遍：先检索，再带着资料问 =====
//                List<Document> docs = store.similaritySearch(
//                        SearchRequest.builder().similarityThreshold(0.6)
//                                .query(question).topK(3).build());
//
//                // TODO 1：把检索到的块拼成一个字符串，每块前面带上来源文件，块和块之间空一行。拼出来大概长这样：
//                //   【来源：云盘任务卡住排查.md】
//                //   【云盘任务卡住排查手册】 ## 现象 ...
//                //
//                //   【来源：云盘挂载失败排查.md】
//                //   ...
//                StringBuilder context = new StringBuilder();
//                for (Document d : docs) {
//                    // 在这里 append：来源（d.getMetadata().get("source")）、正文（d.getText()）、空行
//                    context.append("【来源：").append(d.getMetadata().get("source")).append("】\n")
//                            .append(d.getText()).append("\n\n");
//                }
//                System.out.println("\n----- 塞给模型的资料 -----\n" + context);
//
//                String withRag = chatClient.prompt()
//                        .system(SYSTEM)
//                        .user("参考资料：\n" + context + "\n问题：" + question)
//                        .call().content();
//                System.out.println("\n----- 带资料的回答 -----\n" + withRag);

                // ===== 第三遍：让框架自动做 RAG =====
                // QuestionAnswerAdvisor 会在请求发给模型之前：拿用户问题去检索 → 把检索结果拼进提示词。
                // 就是你上面第二遍手写的那几步，框架替你做了。
                // TODO 3：用 QuestionAnswerAdvisor.builder(store) 造一个 advisor，
                //         .searchRequest(...) 里放一个和第二遍一样的 SearchRequest（topK、阈值），最后 .build()
                //         注意：这里的 SearchRequest 不用写 query，advisor 会自动用用户的问题去查
                QuestionAnswerAdvisor qaAdvisor = QuestionAnswerAdvisor.builder(store)
                        .searchRequest(SearchRequest.builder().topK(3).similarityThreshold(0.66).build()).build();   // ← 改这里

                String byAdvisor = chatClient.prompt()
                        .advisors(qaAdvisor, new SimpleLoggerAdvisor(100))   // 日志排在 advisor 后面，才能看到拼好资料之后的提示词
                        .user(question)
                        .call().content();
                System.out.println("\n----- QuestionAnswerAdvisor 的回答 -----\n" + byAdvisor);
            }
        };
    }
}
