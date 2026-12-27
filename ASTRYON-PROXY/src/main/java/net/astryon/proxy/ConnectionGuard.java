package net.astryon.proxy;

import java.net.InetAddress;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

/** Small bounded per-IP connection rate guard; not a DDoS mitigation system. */
final class ConnectionGuard {
    private record Window(long startedAt, int count) { }

    private final Semaphore concurrent;
    private final ConcurrentHashMap<InetAddress, Window> windows = new ConcurrentHashMap<>();
    private final int perIpLimit;
    private final int maxTracked;
    private final long windowNanos;

    ConnectionGuard(int maxConcurrent, int perIpLimit, int windowSeconds, int maxTracked) {
        if (maxConcurrent < 1 || perIpLimit < 1 || windowSeconds < 1 || maxTracked < 1) {
            throw new IllegalArgumentException("Connection guard limits must be positive");
        }
        concurrent = new Semaphore(maxConcurrent);
        this.perIpLimit = perIpLimit;
        this.maxTracked = maxTracked;
        windowNanos = windowSeconds * 1_000_000_000L;
    }

    boolean tryAcquire(InetAddress address) {
        if (!concurrent.tryAcquire()) return false;
        long now = System.nanoTime();
        if (windows.size() >= maxTracked && !windows.containsKey(address)) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() >= windowNanos * 2);
            if (windows.size() >= maxTracked) {
                concurrent.release();
                return false;
            }
        }

        AtomicBoolean allowed = new AtomicBoolean(true);
        windows.compute(address, (key, old) -> {
            if (old == null || now - old.startedAt() >= windowNanos) {
                return new Window(now, 1);
            }
            if (old.count() >= perIpLimit) {
                allowed.set(false);
                return old;
            }
            return new Window(old.startedAt(), old.count() + 1);
        });
        if (!allowed.get()) concurrent.release();
        return allowed.get();
    }

    void release() {
        concurrent.release();
    }
}