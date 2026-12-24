package day9;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 假的云平台：用一个 Map 记住每台云主机的状态。
 * 注意它没有 @Tool，模型碰不到它，只有我们自己的 Java 代码能调。
 */
public class VmService {

    private final Map<String, String> vms = new LinkedHashMap<>(Map.of(
            "web-server-01", "运行中",
            "db-server-01", "运行中"));

    /** 查不到时返回 null */
    public String getStatus(String vmName) {
        return vms.get(vmName);
    }

    /** 真正的关机：调了它，状态就真的变了 */
    public String shutdown(String vmName) {
        System.out.println("!!! 真正执行了关机：" + vmName);
        vms.put(vmName, "已关机");
        return vmName + " 已关机";
    }
}
