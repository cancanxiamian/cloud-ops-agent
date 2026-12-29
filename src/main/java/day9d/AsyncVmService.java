package day9d;

import day9.VmService;

import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 假的异步云平台：发起关机后马上返回任务号，3 秒后才有结果，结果通过回调队列通知。这个类不用改。
 */
public class AsyncVmService extends VmService {

    /** 第一台机器的回调会怎样：成功 / 失败 / 机器其实关了，但回调丢了 */
    public enum Mode { SUCCESS, FAIL, LOST }

    /** 一条回调消息：哪个任务、成没成功、失败原因 */
    //这个record是个什么东西，一直没懂这是什么东西
    public record Callback(String jobId, boolean success, String reason) {
    }

    /** 回调队列，相当于你们的消息队列：云平台往里放，我们从里面取 */
    private final BlockingQueue<Callback> callbacks = new LinkedBlockingQueue<>();

    private final Map<String, String> vms = new ConcurrentHashMap<>(Map.of(
            "web-server-01", "运行中", "db-server-01", "运行中"));
    private final Map<String, String> jobs = new ConcurrentHashMap<>();
    private final Mode firstMode;
    private int nextId = 1;

    // 后台线程，模拟云平台那边在干活。设成守护线程，主程序结束它就跟着结束
    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "fake-cloud");
        t.setDaemon(true);
        return t;
    });

    public AsyncVmService(Mode firstMode) {
        this.firstMode = firstMode;
    }

    /** 发起关机：只是"受理了"，马上返回任务号，这时候机器还没关 */
    public String startShutdown(String vmName) {
        String jobId = "job-" + nextId;
        Mode mode = nextId == 1 ? firstMode : Mode.SUCCESS;   // 只有第一个任务按选的来，后面的都成功
        nextId++;
        vms.put(vmName, "关机中");
        jobs.put(jobId, "执行中");
        worker.schedule(() -> finish(jobId, vmName, mode), 3, TimeUnit.SECONDS);
        return jobId;
    }

    private void finish(String jobId, String vmName, Mode mode) {
        if (mode == Mode.FAIL) {
            vms.put(vmName, "运行中");
            jobs.put(jobId, "失败");
            callbacks.add(new Callback(jobId, false, "云主机内有进程未退出，关机超时"));
            return;
        }
        vms.put(vmName, "已关机");
        jobs.put(jobId, "成功");
        if (mode == Mode.SUCCESS) {
            callbacks.add(new Callback(jobId, true, ""));
        }
        // LOST：机器真的关了，但是没有人通知我们
    }

    public BlockingQueue<Callback> callbacks() {
        return callbacks;
    }

    /** 主动去问云平台：这个任务现在怎么样了。返回 执行中 / 成功 / 失败 */
    public String queryJob(String jobId) {
        return jobs.get(jobId);
    }

    @Override
    public String getStatus(String vmName) {
        return vms.get(vmName);
    }

    @Override
    public String shutdown(String vmName) {
        throw new UnsupportedOperationException("异步平台没有同步关机，请用 startShutdown");
    }
}
