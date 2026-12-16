package day7d;

import org.springframework.ai.document.Document;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

import java.util.List;

/**
 * 把 7c 的"检索"包装成一个工具。
 * 7c 里是"每次提问都先检索"（不管需不需要）；做成工具以后，由模型自己决定什么时候查、拿什么词去查。
 */
public class RunbookTools {

    private final VectorStore store;

    public RunbookTools(VectorStore store) {
        this.store = store;
    }

    // TODO 1：写 description。
    //   模型看不到你的 Java 代码，它只看得到：工具名 + description + 参数说明。
    //   它全靠这几句话判断"现在该不该调这个工具"。写清楚两件事：这个工具能查到什么、什么情况下该用它。
    @Tool(name = "search_runbook", description = "用来查询云主机无法启动、云盘任务卡住、云盘挂载失败、数据盘扩容失败 相关信息")
    public String searchRunbook(
            @ToolParam(description = "要查的故障现象或问题，例如：挂载任务卡住、云主机已关机") String query) {
        System.out.println(">>> 框架调用了 search_runbook，query = " + query);

        List<Document> docs = store.similaritySearch(
                SearchRequest.builder().query(query).topK(3).similarityThreshold(0.66).build());

        // TODO 2：docs 为空时，直接返回 "手册中没有相关内容"
        if(docs.isEmpty()) {
            return "手册中没有相关内容";
        }
        StringBuilder result = new StringBuilder();
        for (Document d : docs) {
            // TODO 3：和 7c 第二遍一样，append：【来源：xxx.md】+ 换行 + 正文 + 空行
            result.append("【来源：").append(d.getMetadata().get("source")).append("】\n")
                    .append(d.getText()).append("\n\n");
        }
        return result.toString();
    }
}
