package day8c;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import day8.Day8aRetrievalEval;
import day8.Day8aRetrievalEval.EvalCase;
import day8.Day8aRetrievalEval.Result;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.Resource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 第 8 天 c：重排。
 * 先用向量检索多捞一些候选（粗排），再让重排模型把"问题 + 每一块"放在一起读、逐个打分（精排），取前 3。
 * 用 8a 的评估集对比：只用向量检索 vs 加上重排。
 */
@SpringBootApplication
public class Day8cRerank {

    static final int CANDIDATES = 10;   // 粗排捞多少块
    static final int TOP_K = 3;         // 精排后留多少块

    static final String RERANK_URL = "https://dashscope.aliyuncs.com/compatible-api/v1/reranks";
    static final HttpClient HTTP = HttpClient.newHttpClient();
    static final ObjectMapper MAPPER = new ObjectMapper();

    public static void main(String[] args) {
        SpringApplication.run(Day8cRerank.class, args);
    }

    @Bean
    VectorStore vectorStore(EmbeddingModel embeddingModel,
                            @Value("classpath:runbooks/*.md") Resource[] runbooks) {
        return Day8aRetrievalEval.buildStore(embeddingModel, runbooks);
    }

    @Bean
    CommandLineRunner run(VectorStore store,
                          @Value("classpath:eval/retrieval-cases.txt") Resource casesFile) {
        return args -> {
            List<EvalCase> cases = Day8aRetrievalEval.loadCases(casesFile);
            List<Result> before = new ArrayList<>();
            List<Result> after = new ArrayList<>();

            for (EvalCase c : cases) {
                // 粗排：向量检索捞 10 块
                List<Document> candidates = store.similaritySearch(
                        SearchRequest.builder().query(c.question()).topK(CANDIDATES).build());
                // 精排：重排模型重新打分，留 3 块
                List<Document> reranked = rerank(c.question(), candidates);

                Result r1 = Day8aRetrievalEval.judge(c, candidates.subList(0, TOP_K));
                Result r2 = Day8aRetrievalEval.judge(c, reranked);
                before.add(r1);
                after.add(r2);

                System.out.printf("%n%s%n", c.question());
                System.out.printf("  重排前 [%s] %.4f  %s%n", Day8aRetrievalEval.tag(r1), r1.top1Score(), r1.top1Desc());
                System.out.printf("  重排后 [%s] %.4f  %s%n", Day8aRetrievalEval.tag(r2), r2.top1Score(), r2.top1Desc());
            }

            System.out.println("\n==================== 重排前 ====================");
            Day8aRetrievalEval.printSummary(before);
            System.out.println("\n==================== 重排后 ====================");
            Day8aRetrievalEval.printSummary(after);
        };
    }

    /** 让重排模型给候选重新打分，按新分数从高到低返回前 TOP_K 块 */
    static List<Document> rerank(String question, List<Document> candidates) throws Exception {
        List<String> texts = candidates.stream().map(Document::getText).toList();
        JsonNode results = callRerankApi(question, texts);

        List<Document> reranked = new ArrayList<>();
        for (JsonNode item : results) {
            // TODO：把重排接口给的名次，换回真正的资料块。一共三步：
            //   1. 从 item 里取出 index（int）和 relevance_score（double）
            //      取法和 Day4 解析 tool_calls 一样：item.get("字段名").asInt() / .asDouble()
            int index = item.get("index").asInt();
            double relevanceScore = item.get("relevance_score").asDouble();
            //   2. 用 index 去 candidates 里找到对应的那一块
            Document document = candidates.get(index);
            //   3. 把它的分数换成新分数，再放进 reranked：
            //      某一块.mutate().score(新分数).build()  会复制出一块新的 Document，内容不变，只换分数
            Document build = document.mutate ().score(relevanceScore).build();
            reranked.add(build);
        }
        return reranked;
    }

    /**
     * 调百炼的重排接口。返回的 results 已经按分数从高到低排好，长这样：
     *   [{"index":1,"relevance_score":0.82}, {"index":0,"relevance_score":0.69}, ...]
     * index 是这一块在 texts 里的下标（从 0 开始）
     */
    static JsonNode callRerankApi(String question, List<String> texts) throws Exception {
        String body = MAPPER.writeValueAsString(Map.of(
                "model", "qwen3-rerank",
                "query", question,
                "documents", texts,
                "top_n", TOP_K));
        HttpRequest request = HttpRequest.newBuilder(URI.create(RERANK_URL))
                .header("Authorization", "Bearer " + System.getenv("DASHSCOPE_API_KEY"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException("重排接口报错 " + response.statusCode() + "：" + response.body());
        }
        return MAPPER.readTree(response.body()).get("results");
    }
}
