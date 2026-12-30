package cloudops;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 主项目：云管运维 Agent。
 * 和前面几课不同，它启动后不会退出，一直等着接口请求进来。
 */
@SpringBootApplication
public class CloudOpsApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(CloudOpsApplication.class);
        app.setAdditionalProfiles("agent");   // 加载 application-agent.yml
        app.run(args);
    }
}
