package com.pulseip.engine;

import com.pulseip.detection.PingResult;
import com.pulseip.fetchers.Fetcher;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.fetchers.HostContext;
import com.pulseip.fetchers.PortsFetcher;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;
import com.pulseip.ports.TcpPortScanner;
import com.pulseip.range.IpAddress;
import com.pulseip.range.IpRangeSpec;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;

public final class ScanEngine {

    private final FetcherRegistry fetcherRegistry;
    private final TcpPortScanner portScanner;

    private final AtomicReference<ScanState> state = new AtomicReference<>(ScanState.IDLE);
    private final AtomicBoolean cancelled = new AtomicBoolean(false);

    private final ReentrantLock pauseLock = new ReentrantLock();
    private final Condition unpaused = pauseLock.newCondition();
    private volatile boolean paused = false;

    private volatile Thread dispatcherThread;
    private volatile ExecutorService workerPool;
    private volatile ScheduledExecutorService progressScheduler;
    private volatile ScheduledFuture<?> progressFuture;

    public ScanEngine(FetcherRegistry fetcherRegistry, TcpPortScanner portScanner) {
        this.fetcherRegistry = Objects.requireNonNull(fetcherRegistry, "fetcherRegistry");
        this.portScanner = Objects.requireNonNull(portScanner, "portScanner");
    }

    public ScanState getState() {
        return state.get();
    }

    public boolean isRunningOrPaused() {
        ScanState s = state.get();
        return s == ScanState.RUNNING || s == ScanState.PAUSED;
    }

    public synchronized void startScan(IpRangeSpec range, ScanConfig config, ScanListener listener) {
        Objects.requireNonNull(range, "range");
        Objects.requireNonNull(config, "config");
        Objects.requireNonNull(listener, "listener");

        if (isRunningOrPaused()) {
            throw new IllegalStateException("A scan is already in progress.");
        }

        cancelled.set(false);
        paused = false;
        setState(ScanState.RUNNING, listener);

        int threads = Math.max(1, Math.min(config.threadCount(), 500));
        List<Fetcher> activeFetchers = fetcherRegistry.resolveExecutionOrder(config.enabledFetcherIds());
        long totalHosts = range.getHostCount();

        AtomicLong scannedCount = new AtomicLong(0);
        AtomicLong aliveCount = new AtomicLong(0);
        AtomicLong openPortsCount = new AtomicLong(0);
        AtomicInteger activeWorkers = new AtomicInteger(0);
        long startTimeMs = System.currentTimeMillis();

        ExecutorService pool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "pulse-scan-worker");
            t.setDaemon(true);
            return t;
        });
        this.workerPool = pool;

        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "pulse-progress-ticker");
            t.setDaemon(true);
            return t;
        });
        this.progressScheduler = scheduler;

        Runnable emitProgress = () -> listener.onProgress(new ScanProgress(
                scannedCount.get(),
                totalHosts,
                aliveCount.get(),
                openPortsCount.get(),
                activeWorkers.get(),
                System.currentTimeMillis() - startTimeMs
        ));
        this.progressFuture = scheduler.scheduleAtFixedRate(emitProgress, 100, 200, TimeUnit.MILLISECONDS);

        Semaphore permits = new Semaphore(threads * 2);

        Thread dispatcher = new Thread(() -> {
            AtomicLong submittedTasks = new AtomicLong(0);
            AtomicLong completedTasks = new AtomicLong(0);
            CountDownLatch allSubmitted = new CountDownLatch(1);
            Object completionMonitor = new Object();

            try {
                Iterator<IpAddress> iterator = range.iterator();
                while (iterator.hasNext() && !cancelled.get()) {
                    awaitIfPaused();
                    if (cancelled.get()) {
                        break;
                    }
                    IpAddress ip = iterator.next();

                    if (config.skipBroadcastAddresses() && range.getHostCount() > 2 && ip.isBroadcastOrNetworkIpv4()) {
                        scannedCount.incrementAndGet();
                        continue;
                    }

                    permits.acquire();
                    if (cancelled.get()) {
                        permits.release();
                        break;
                    }
                    submittedTasks.incrementAndGet();
                    pool.submit(() -> {
                        activeWorkers.incrementAndGet();
                        try {
                            awaitIfPaused();
                            if (cancelled.get()) {
                                return;
                            }
                            HostResult result = executeHostScan(ip, activeFetchers, config, cancelled);
                            if (result != null && !cancelled.get()) {
                                if (result.isAlive()) {
                                    aliveCount.incrementAndGet();
                                }
                                if (result.hasOpenPorts()) {
                                    openPortsCount.incrementAndGet();
                                }
                                listener.onHostScanned(result);
                            }
                            scannedCount.incrementAndGet();
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        } catch (Throwable t) {
                            listener.onError("Error scanning " + ip.getHostAddress() + ": " + t.getMessage(), t);
                            scannedCount.incrementAndGet();
                        } finally {
                            activeWorkers.decrementAndGet();
                            permits.release();
                            long done = completedTasks.incrementAndGet();
                            if (allSubmitted.getCount() == 0 && done >= submittedTasks.get()) {
                                synchronized (completionMonitor) {
                                    completionMonitor.notifyAll();
                                }
                            }
                        }
                    });
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (Throwable t) {
                listener.onError("Scan dispatcher error: " + t.getMessage(), t);
            } finally {
                allSubmitted.countDown();

                synchronized (completionMonitor) {
                    while (completedTasks.get() < submittedTasks.get()) {
                        if (cancelled.get()) {
                            break;
                        }
                        try {
                            completionMonitor.wait(200);
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                            break;
                        }
                    }
                }
                pool.shutdownNow();
                try {
                    pool.awaitTermination(2, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
                if (progressFuture != null) {
                    progressFuture.cancel(false);
                }
                scheduler.shutdownNow();

                emitProgress.run();

                ScanState finalState = cancelled.get() ? ScanState.CANCELLED : ScanState.COMPLETED;
                setState(finalState, listener);
            }
        }, "pulse-scan-dispatcher");
        dispatcher.setDaemon(true);
        this.dispatcherThread = dispatcher;
        dispatcher.start();
    }

    public void pause(ScanListener listener) {
        pauseLock.lock();
        try {
            if (state.get() == ScanState.RUNNING) {
                paused = true;
                setState(ScanState.PAUSED, listener);
            }
        } finally {
            pauseLock.unlock();
        }
    }

    public void resume(ScanListener listener) {
        pauseLock.lock();
        try {
            if (state.get() == ScanState.PAUSED) {
                paused = false;
                setState(ScanState.RUNNING, listener);
                unpaused.signalAll();
            }
        } finally {
            pauseLock.unlock();
        }
    }

    public void stop(ScanListener listener) {
        if (!isRunningOrPaused()) {
            return;
        }
        cancelled.set(true);
        setState(ScanState.STOPPING, listener);
        pauseLock.lock();
        try {
            paused = false;
            unpaused.signalAll();
        } finally {
            pauseLock.unlock();
        }
        Thread disp = this.dispatcherThread;
        if (disp != null) {
            disp.interrupt();
        }
        ExecutorService pool = this.workerPool;
        if (pool != null) {
            pool.shutdownNow();
        }
    }

    public HostResult scanSingleHost(IpAddress ip, ScanConfig config) {
        List<Fetcher> activeFetchers = fetcherRegistry.resolveExecutionOrder(config.enabledFetcherIds());
        return executeHostScan(ip, activeFetchers, config, new AtomicBoolean(false));
    }

    public HostResult scanPortsForExistingHost(HostResult existing, ScanConfig config) {
        if (config.portSpec() == null || config.portSpec().isEmpty()) {
            return existing;
        }
        List<PortScanResult> portResults = portScanner.scanPorts(
                existing.getIpAddress().toInetAddress(),
                config.portSpec().getPorts(),
                config.portTimeoutMs(),
                new AtomicBoolean(false)
        );
        boolean hasOpen = portResults.stream().anyMatch(p -> p.status() == PortStatus.OPEN);
        Map<String, String> updatedValues = new LinkedHashMap<>(existing.getValues());
        updatedValues.put(FetcherRegistry.ID_PORTS, PortsFetcher.formatOpenPorts(portResults));

        HostStatus newStatus = existing.getStatus();
        if (hasOpen) {
            newStatus = HostStatus.ALIVE_WITH_PORTS;
        } else if (existing.isAlive()) {
            newStatus = HostStatus.ALIVE;
        }

        PingResult ping = existing.getPingResult();
        if (hasOpen && (ping == null || !ping.alive())) {
            long minLatency = portResults.stream()
                    .filter(p -> p.status() == PortStatus.OPEN)
                    .mapToLong(PortScanResult::latencyMs)
                    .min()
                    .orElse(1L);
            ping = PingResult.alive(minLatency, null, "TCP Port Scan");
            updatedValues.put(FetcherRegistry.ID_PING, ping.formatPingCell());
        }

        return new HostResult(
                existing.getIpAddress(),
                newStatus,
                ping,
                portResults,
                updatedValues,
                System.currentTimeMillis()
        );
    }

    private HostResult executeHostScan(
            IpAddress ip,
            List<Fetcher> activeFetchers,
            ScanConfig config,
            AtomicBoolean cancelFlag
    ) {
        HostContext ctx = new HostContext(ip, cancelFlag);
        for (Fetcher fetcher : activeFetchers) {
            if (cancelFlag.get()) {
                return null;
            }

            if (ctx.getPingResult() != null && !ctx.isAlive() && !config.scanDeadHosts() && !fetcher.runOnDeadHosts()) {
                continue;
            }
            try {
                String value = fetcher.fetch(ctx, config);
                ctx.putValue(fetcher.getId(), value);
            } catch (Exception e) {
                ctx.putValue(fetcher.getId(), "");
            }
        }

        boolean alive = ctx.isAlive();
        boolean hasOpenPorts = ctx.getPortResults().stream().anyMatch(p -> p.status() == PortStatus.OPEN);
        HostStatus status;
        if (hasOpenPorts) {
            status = HostStatus.ALIVE_WITH_PORTS;
        } else if (alive) {
            status = HostStatus.ALIVE;
        } else {
            status = HostStatus.DEAD;
        }

        return new HostResult(
                ip,
                status,
                ctx.getPingResult(),
                ctx.getPortResults(),
                ctx.getValuesSnapshot(),
                System.currentTimeMillis()
        );
    }

    private void awaitIfPaused() throws InterruptedException {
        if (!paused) {
            return;
        }
        pauseLock.lock();
        try {
            while (paused && !cancelled.get()) {
                unpaused.await(200, TimeUnit.MILLISECONDS);
            }
        } finally {
            pauseLock.unlock();
        }
    }

    private void setState(ScanState newState, ScanListener listener) {
        state.set(newState);
        if (listener != null) {
            listener.onStateChanged(newState);
        }
    }

    public void shutdown() {
        stop(null);
    }
}

