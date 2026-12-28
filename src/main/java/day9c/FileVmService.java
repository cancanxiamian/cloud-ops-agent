package day9c;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import day9.VmService;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 假的云平台，状态存在文件里。
 * 真实的云平台不会因为我们的程序重启就忘了哪台机器关过，所以假的也得记住。这个类不用改。
 */
public class FileVmService extends VmService {

    private static final Path FILE = Path.of("data", "day9c", "fake-cloud.json");
    private static final ObjectMapper MAPPER = new ObjectMapper();

    /** 恢复成两台都在运行，方便从头再试 */
    public void reset() {
        write(new LinkedHashMap<>(Map.of("web-server-01", "运行中", "db-server-01", "运行中")));
    }

    @Override
    public String getStatus(String vmName) {
        return read().get(vmName);
    }

    @Override
    public String shutdown(String vmName) {
        System.out.println("!!! 真正执行了关机：" + vmName);
        Map<String, String> vms = read();
        vms.put(vmName, "已关机");
        write(vms);
        return vmName + " 已关机";
    }

    private Map<String, String> read() {
        try {
            return MAPPER.readValue(FILE.toFile(), new TypeReference<LinkedHashMap<String, String>>() {
            });
        } catch (IOException e) {
            throw new IllegalStateException("读取假云平台状态失败", e);
        }
    }

    private void write(Map<String, String> vms) {
        try {
            Files.createDirectories(FILE.getParent());
            MAPPER.writerWithDefaultPrettyPrinter().writeValue(FILE.toFile(), vms);
        } catch (IOException e) {
            throw new IllegalStateException("保存假云平台状态失败", e);
        }
    }
}
