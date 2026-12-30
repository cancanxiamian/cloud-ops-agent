package cloudops.approval;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 存审批单的地方，第 2 步会换成 MySQL 表。
 * 整个程序只有一个，会被多个请求同时用，所以用线程安全的 ConcurrentHashMap 和 AtomicInteger。
 */
@Component
public class ApprovalStore {

    private final Map<String, Approval> approvals = new ConcurrentHashMap<>();
    private final AtomicInteger nextId = new AtomicInteger(1);

    public Approval submit(String taskId, String vmName, String reason) {
        Approval approval = new Approval("op-" + nextId.getAndIncrement(), taskId, vmName, reason);
        approvals.put(approval.id(), approval);
        return approval;
    }

    /** 只查某一个任务的审批单 */
    public List<Approval> findByTaskId(String taskId) {
        return approvals.values().stream().filter(a -> a.taskId().equals(taskId)).toList();
    }
}
