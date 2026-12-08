package day7;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 第 7 天 a：只做 embedding。把句子变成向量，自己算余弦相似度，看"意思相近"是不是真的"向量相近"。
 */
@SpringBootApplication
public class Day7aEmbedding {

    public static void main(String[] args) {
        SpringApplication.run(Day7aEmbedding.class, args);
    }

    @Bean
    CommandLineRunner run(EmbeddingModel embeddingModel) {
        return args -> {
            // 先看一眼向量长什么样
            float[] v = embeddingModel.embed("云盘挂载失败");
            System.out.println("维度：" + v.length);
            System.out.println("前 5 个数：" + Arrays.toString(Arrays.copyOf(v, 5)));

            String query = "云盘挂不上了怎么办";
            List<String> sentences = List.of(
                    "磁盘挂载失败的排查步骤", // 改成"云盘"会排第一：embedding 对字面用词敏感
                    "云主机已关机，挂载指令无法下发",
                    "创建云盘时存储后端没有响应",
                    "如何给云主机扩容内存",
                    "今天杭州天气不错");

            // TODO 1：把 query 和每个句子都 embed 成向量，
            //         算出每个句子和 query 的余弦相似度，按相似度从高到低打印"分数  句子"
            float[] queryEmbed = embeddingModel.embed(query);
            List<Scored> results = new ArrayList<>();
            for (String s : sentences) {
                float[] vec = embeddingModel.embed(s);
                results.add(new Scored(cosine(queryEmbed, vec), s));   // 分数和句子绑在一起
            }
            results.sort(Comparator.comparingDouble(Scored::score).reversed());
            for (Scored r : results) {
                System.out.printf("%.4f  %s%n", r.score(), r.text());
            }
        };
    }
    record Scored(double score, String text) {}

    /**
     * TODO 2：余弦相似度 = 点积 / (a 的长度 × b 的长度)
     *   点积：     a[0]*b[0] + a[1]*b[1] + ...
     *   向量长度： sqrt(a[0]² + a[1]² + ...)
     */
    static double cosine(float[] a, float[] b) {
        double dot = 0, normA = 0, normB = 0;
        for (int i = 0; i < a.length; i++) {
            dot   += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
