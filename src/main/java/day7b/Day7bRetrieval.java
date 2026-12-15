package day7b;

import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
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
import java.util.Map;

/**
 * 第 7 天 b：读文档 → 切块 → 存进向量库 → 按问题检索出最相关的 3 块。
 * 这就是 RAG 里的 "R"（Retrieval）。7c 再把检索结果喂给模型。
 */
@SpringBootApplication
public class Day7bRetrieval {

    public static void main(String[] args) {
        SpringApplication.run(Day7bRetrieval.class, args);
    }

    @Bean
    CommandLineRunner run(EmbeddingModel embeddingModel,
                          @Value("classpath:runbooks/*.md") Resource[] runbooks) {
        return args -> {
            // ===== 1. 读文档：每个 md 文件变成一个 Document，metadata 里自动带上 source=文件名 =====
            List<Document> docs = new ArrayList<>();
            for (Resource r : runbooks) {
                docs.addAll(new TextReader(r).get());
            }
            System.out.println("读到文档：" + docs.size() + " 篇");

            // ===== 2. 切块 =====
            // 先看这几个参数是什么意思（单位注意区分 token 和字符）：
            //   chunkSize         每块的目标长度，单位 token。中文在这个分词器下大约 1 个字 ≈ 1~2 个 token，常见字 1 个，生僻一点的字会被拆成 2~3 个
            //   chunkOverlap      相邻两块重叠多少 token，防止一句话被切断后两边都不完整
            //   minChunkSizeChars 先按 chunkSize 硬切，再从块末尾往回找最后一个标点：
            //                     标点位置超过这个字符数 → 在标点处断开；没超过 → 保留硬切（避免为了对齐标点切出太短的块）
            //   punctuationMarks  在哪些标点处断开。默认只有英文的 . ? ! 和换行，中文句号要自己加
            //
            // 参考数据：4 篇文档分别约 500 / 700 / 840 / 900 字。默认 chunkSize 是 800。
            //
            // TODO 1：自己定 chunkSize 和 chunkOverlap，并在下面写一行理由。
            //         想想：块太大会怎样？块太小会怎样？你希望一块大概对应文档里的什么单位？
            //         理由： 块太大，包含的信息太大，没有集中。块太小，里面可能就不含有有效信息。 我希望每块对应文档里完整的一段文字吧（但是万一这个段落太大，那也得切分）
            TokenTextSplitter splitter = TokenTextSplitter.builder()
                    .withChunkSize(200)            // ← 改成你定的值
                                //没啥理由，最小的文档是500个字，大约是750个token，我就估摸着200吧
                    .withChunkOverlap(50)           // ← 改成你定的值
                                //猜的
                    .withMinChunkSizeChars(50)
                    .withPunctuationMarks(List.of('。', '！', '？', '\n'))
                    .build();
            // 第一版：按长度切。想对比时把下面两段换着注释
            // List<Document> chunks = splitter.apply(docs);

            // 第二版：按标题切
            List<Document> chunks = new ArrayList<>();
            for (Document d : docs) {
                chunks.addAll(splitByHeading(d));
            }

            System.out.println("切出块数：" + chunks.size());
            for (int i = 0; i < chunks.size(); i++) {
                Document c = chunks.get(i);
                String head = c.getText().replace("\n", " ");
                System.out.printf("[%02d] %-14s %4d 字 | %s%n",
                        i, c.getMetadata().get("source"), c.getText().length(),
                        head.substring(0, Math.min(50, head.length())));
            }

            // ===== 3. 入库：add 时会对每一块调用 embedding，算出向量和原文一起存起来 =====
            VectorStore store = SimpleVectorStore.builder(embeddingModel).build();
            store.add(chunks);

            // ===== 4. 检索 =====
            // 这 3 个问题分别在测：干扰项、用词不一致（云盘 vs 数据盘）、跨文档引用
            List<String> questions = List.of(
                    "云主机关机了，云盘挂不上",
                    "云盘扩容以后系统里空间没变大",
                    "挂载任务一直卡在运行中不结束");

            for (String q : questions) {
                System.out.println("\n问题：" + q);
                // TODO 2：用 SearchRequest.builder() 构造一个 query=q、topK=3 的请求，
                //         交给 store.similaritySearch(...)，得到 List<Document>。
                //         每条打印：分数（getScore）、来源文件（metadata 里的 "source"）、正文前 60 字（换行替换成空格）
                //         格式参考 Day7a：  0.7504  云盘挂载失败排查.md  | 正文...
                SearchRequest build = SearchRequest.builder()
                        .query(q)
                        .topK(3)
                        .build();
                List<Document> documents = store.similaritySearch(build);
                documents.forEach(e->{
                    System.out.println("分数："+ e.getScore() + "来源文件："+ e.getMetadata().get("source") + "\n正文："+ e.getText().replace("\n", " "));
                });
            }
        };
    }

    /**
     * 按 "## " / "### " 标题把一篇文档切成多块，每块前面补上文档大标题。
     */
    public static List<Document> splitByHeading(Document doc) {
        String text = doc.getText();
        Object source = doc.getMetadata().get("source");

        // 文档大标题：第一行，去掉开头的 "# "。比如 "云盘挂载失败排查手册"
        String title = text.lines().findFirst().orElse("").replace("# ", "").trim();

        // 在每个 "## " 或 "### " 前面切一刀。
        // (?=...) 的意思是"只找位置，不吃掉内容"，所以标题行会留在切出来的那一段里，不会被 split 删掉
        String[] sections = text.split("\n(?=#{2,3} )");

        List<Document> chunks = new ArrayList<>();
        for (String section : sections) {
            // A：只有一行（只有标题、没有正文）的段落直接跳过，比如 "# 云盘挂载失败排查手册"、"## 可能原因"
            long lineCount = section.trim().lines().count();
            if (lineCount <= 1) {
                continue;
            }

            // B：在这一段前面补上文档大标题
            String content = "【" + title + "】\n" + section.trim();

            // TODO：只剩这一行了。
            //   new Document(content, Map.of("source", source))  —— 用正文和元数据造一个块
            //   再把它 add 进上面的 chunks 列表
            chunks.add(new Document(content, Map.of("source", source)));
        }
        return chunks;
    }
}
