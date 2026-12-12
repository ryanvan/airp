package com.airp.runtime.process;

import com.airp.runtime.rpc.PiRpcException;

import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 管理 pi 子进程的数量和生命周期。取消不能只调用 Future.cancel，必须落到这里的进程句柄。
 */
public final class PiProcessManager implements AutoCloseable {

    private final Semaphore permits;
    private final Set<PiProcessHandle> live = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean stopped = new AtomicBoolean();

    public PiProcessManager(int maxProcesses) {
        if (maxProcesses < 1) {
            throw new IllegalArgumentException("同时运行的 pi 进程数至少为 1");
        }
        this.permits = new Semaphore(maxProcesses);
        Runtime.getRuntime().addShutdownHook(new Thread(this::shutdown, "airp-pi-shutdown"));
    }

    public PiProcessHandle start(PiProcessConfig config) {
        if (stopped.get()) {
            throw new PiRpcException("pi 进程管理器已关闭");
        }
        boolean acquired = false;
        try {
            acquired = permits.tryAcquire(config.startPermitWait().toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PiRpcException("等待 pi 进程名额时被中断", ex);
        }
        if (!acquired) {
            throw new PiRpcException("同时运行的 pi 进程已达上限");
        }
        try {
            PiProcessHandle handle = PiProcessHandle.start(config);
            live.add(handle);
            return handle;
        } catch (IOException ex) {
            permits.release();
            throw new PiRpcException("启动 pi 进程失败: " + ex.getMessage(), ex);
        }
    }

    public void release(PiProcessHandle handle) {
        if (handle == null) {
            return;
        }
        if (live.remove(handle)) {
            handle.close();
            permits.release();
        }
    }

    public void shutdown() {
        if (!stopped.compareAndSet(false, true)) {
            return;
        }
        for (PiProcessHandle handle : Set.copyOf(live)) {
            release(handle);
        }
    }

    @Override
    public void close() {
        shutdown();
    }
}
