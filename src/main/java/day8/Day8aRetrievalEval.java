package day8;

import day7b.Day7bRetrieval;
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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 第 8 天 a：检索评估。
 * 不调大模型，只评估"检索这一步查得准不准"：
 *   正例：期望的那一块有没有出现在前 3 名里、排第几
 *   负例：手册里没有答案的问题，最高分是不是够低（能被阈值挡住）
 * 最后扫一遍阈值，用数据选阈值，而不是拿一个问题拍脑袋。
 *
 * 下面几个 public static 方法（buildStore、evaluate、printSummary、loadCases）8b 也要用。
 */
@SpringBootApplication
public class Day8aRetrievalEval {

    static final int TOP_K = 3;

    public static void main(String[] args) {
        SpringApplication.run(Day8aRetrievalEval.class, args);
    }

    /** 一条评估用例。expected 为 null 表示负例 */
    public record EvalCase(String question, String expected) {
        public boolean negative() { return expected == null; }
    }

    /**
     * 一条用例的检索结果。
     * rank：期望块排第几（从 1 开始），0 表示前 TOP_K 里没有
     * top1Desc：第 1 名是哪一块（来源文件 / 小标题），打印用
     */
    public record Result(EvalCase evalCase, int rank, double hitScore, double top1Score, String top1Desc) {}

    @Bean
    VectorStore vectorStore(EmbeddingModel embeddingModel,
                            @Value("classpath:runbooks/*.md") Resource[] runbooks) {
        return buildStore(embeddingModel, runbooks);
    }

    /** 和 7c、7d 一样：读手册 → 按标题切 → 存进向量库 */
    public static VectorStore buildStore(EmbeddingModel embeddingModel, Resource[] runbooks) {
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

    @Bean
    CommandLineRunner run(VectorStore store,
                          @Value("classpath:eval/retrieval-cases.txt") Resource casesFile) {
        return args -> {
            List<EvalCase> cases = loadCases(casesFile);
            System.out.println("评估用例：" + cases.size() + " 条\n");

            // ===== 1. 每个问题只检索一次，不设阈值，把分数都拿回来 =====
            // 后面换不同阈值时直接用这份结果，不用重复调 embedding
            List<Result> results = new ArrayList<>();
            for (EvalCase c : cases) {
                Result r = evaluate(store, c, c.question());
                results.add(r);
                // 打印每条用例的情况，没查对的顺便打出第 1 名是哪一块，方便分析
                System.out.printf("[%s] 第1名 %.4f  %s%n", tag(r), r.top1Score(), c.question());
                if (!c.negative() && r.rank() != 1) {
                    System.out.println("        第1名是：" + r.top1Desc());
                }
            }

            printSummary(results);
        };
    }

    /**
     * 拿 query 去检索，按 c 的标准答案判分。
     * query 和 c.question() 分开传：8a 里两者一样；8b 里 query 是改写后的问题，但标准答案不变。
     */
    public static Result evaluate(VectorStore store, EvalCase c, String query) {
        List<Document> docs = store.similaritySearch(
                SearchRequest.builder().query(query).topK(TOP_K).build());
        return judge(c, docs);
    }

    /** 只判分，不检索：docs 已经排好序，看标准答案排第几。8c 重排之后用这个 */
    public static Result judge(EvalCase c, List<Document> docs) {
        double top1Score = docs.isEmpty() ? 0 : docs.get(0).getScore();
        String top1Desc = docs.isEmpty() ? "（无）" : docs.get(0).getMetadata().get("source")
                + " / " + docs.get(0).getText().lines().skip(1).findFirst().orElse("");

        int rank = c.negative() ? 0 : findRank(docs, c.expected());
        double hitScore = rank > 0 ? docs.get(rank - 1).getScore() : 0;
        return new Result(c, rank, hitScore, top1Score, top1Desc);
    }

    /** [命中@1] / [未命中] / [负例  ] */
    public static String tag(Result r) {
        return r.evalCase().negative() ? "负例  " : (r.rank() > 0 ? "命中@" + r.rank() : "未命中");
    }

    /** 打印正例排序指标 + 阈值扫描表 */
    public static void printSummary(List<Result> results) {
        // ===== 2. 正例的排序指标 =====
        List<Result> positives = results.stream().filter(r -> !r.evalCase().negative()).toList();
        List<Result> negatives = results.stream().filter(r -> r.evalCase().negative()).toList();

        int hit1 = 0, hitK = 0;
        double mrrSum = 0;
        for (Result r : positives) {
            if (r.rank() == 1) hit1++;  //rank为1，说明第一个doc里就包含了期望的文本
            if (r.rank() > 0) hitK++;   //rank大于0，反正说明有doc包含了期望的文本
            // TODO 2：MRR 累加。排第 1 名加 1，排第 2 名加 1/2，排第 3 名加 1/3，没查到加 0
            mrrSum += r.rank==0 ? 0 : 1.0 /r.rank;    //不太理解这个mrrSum统计的意义
        }
        System.out.printf("%n正例 %d 条：Hit@1 = %.2f   Hit@%d = %.2f   MRR = %.2f%n",
                positives.size(), (double) hit1 / positives.size(),
                TOP_K, (double) hitK / positives.size(), mrrSum / positives.size());

        // ===== 3. 扫阈值：每个阈值下，正例能留下多少、负例能挡住多少 =====
        System.out.println("\n阈值    正例召回   负例拒绝");
        for (int i = 55; i <= 75; i++) {
            double t = i / 100.0;
            // 正例"留下"：期望块在前 3 名里，并且它的分数过了阈值
            long kept = positives.stream().filter(r -> r.rank() > 0 && r.hitScore() >= t).count();
            // 负例"挡住"：连第 1 名都没过阈值，模型就拿不到任何资料
            long rejected = negatives.stream().filter(r -> r.top1Score() < t).count();
            System.out.printf("%.2f    %d/%d       %d/%d%n",
                    t, kept, positives.size(), rejected, negatives.size());
        }
    }

    /** 期望片段出现在第几名（从 1 开始）；前 TOP_K 里都没有就返回 0 */
    static int findRank(List<Document> docs, String expected) {
        for (int i = 0; i < docs.size(); i++) {
            // TODO 1：第 i 个块的正文（getText()）包含 expected，就返回它的名次。注意 i 从 0 开始，名次从 1 开始
            if(docs.get(i).getText().contains(expected)) return i+1;
        }
        return 0;
    }

    /** 读用例文件：跳过空行和 # 开头的行，按 | 拆成问题和期望片段，期望片段是 - 的算负例 */
    public static List<EvalCase> loadCases(Resource file) throws Exception {
        List<EvalCase> cases = new ArrayList<>();
        for (String line : file.getContentAsString(StandardCharsets.UTF_8).lines().toList()) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] parts = line.split("\\|", 2);
            String expected = parts[1].trim();
            cases.add(new EvalCase(parts[0].trim(), expected.equals("-") ? null : expected));
        }
        return cases;
    }
}
