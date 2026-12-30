package cloudops.cloud;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 假的云平台，数据在内存里 */
@Component
public class MockCloudClient implements CloudClient {

    private final Map<String, String> vms = new ConcurrentHashMap<>(Map.of(
            "web-server-01", "运行中",
            "db-server-01", "运行中"));

    @Override
    public String getStatus(String vmName) {
        return vms.get(vmName);
    }
}
