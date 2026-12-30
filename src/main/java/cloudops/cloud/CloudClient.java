package cloudops.cloud;

/**
 * 云平台接口。Agent 只认这个接口，不关心背后是假的（mock）还是公司测试环境（real）。
 */
public interface CloudClient {

    /** 查不到时返回 null */
    String getStatus(String vmName);
}
