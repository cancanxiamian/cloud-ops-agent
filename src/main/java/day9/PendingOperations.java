package day9;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 待确认操作的登记处，相当于一张"审批单"表。先放内存里，重启就没了。
 */
public class PendingOperations {

    /** 一张审批单：编号、要关哪台云主机、为什么要关 */
    public record PendingOperation(String id, String vmName, String reason) {
    }

    private final Map<String, PendingOperation> operations = new LinkedHashMap<>();
    private int nextId = 1;

    /** 登记一张新的审批单，返回登记好的单子（里面有编号） */
    public PendingOperation submit(String vmName, String reason) {
        PendingOperation op = new PendingOperation("op-" + nextId++, vmName, reason);
        operations.put(op.id(), op);
        return op;
    }

    /** 所有还没处理的审批单 */
    public List<PendingOperation> list() {
        return new ArrayList<>(operations.values());
    }

    /** 重启后把存下来的单子放回来，编号原样保留。新单子的编号接着往后排，避免撞号 */
    public void restore(PendingOperation op) {
        operations.put(op.id(), op);
        int number = Integer.parseInt(op.id().substring("op-".length()));
        nextId = Math.max(nextId, number + 1);
    }

    /** 处理完就删掉，防止同一张单子被执行两次 */
    public void remove(String id) {
        operations.remove(id);
    }
}
