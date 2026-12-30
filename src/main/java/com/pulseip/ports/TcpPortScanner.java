package com.pulseip.ports;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NoRouteToHostException;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class TcpPortScanner {

    private final ExecutorService portPool;
    private final boolean ownsExecutor;

    public TcpPortScanner(int concurrency) {
        int threads = Math.max(4, Math.min(concurrency, 256));
        this.portPool = Executors.newFixedThreadPool(threads, r -> {
            Thread t = new Thread(r, "pulse-port-scanner");
            t.setDaemon(true);
            return t;
        });
        this.ownsExecutor = true;
    }

    public TcpPortScanner(ExecutorService sharedPool) {
        this.portPool = sharedPool;
        this.ownsExecutor = false;
    }

    public PortScanResult scanPort(InetAddress address, int port, int timeoutMs) {
        long startNanos = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(address, port), Math.max(50, timeoutMs));
            long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
            return new PortScanResult(port, PortStatus.OPEN, PortSpec.getServiceName(port), elapsedMs);
        } catch (ConnectException e) {

            long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
            return new PortScanResult(port, PortStatus.CLOSED, PortSpec.getServiceName(port), elapsedMs);
        } catch (SocketTimeoutException | NoRouteToHostException e) {

            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortScanResult(port, PortStatus.FILTERED, PortSpec.getServiceName(port), elapsedMs);
        } catch (IOException e) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortScanResult(port, PortStatus.FILTERED, PortSpec.getServiceName(port), elapsedMs);
        }
    }

    public List<PortScanResult> scanPorts(InetAddress address, List<Integer> ports, int timeoutMs, AtomicBoolean cancelled) {
        if (ports == null || ports.isEmpty() || (cancelled != null && cancelled.get())) {
            return List.of();
        }
        if (ports.size() == 1) {
            return List.of(scanPort(address, ports.getFirst(), timeoutMs));
        }

        List<CompletableFuture<PortScanResult>> futures = new ArrayList<>(ports.size());
        for (int port : ports) {
            if (cancelled != null && cancelled.get()) {
                break;
            }
            futures.add(CompletableFuture.supplyAsync(() -> {
                if (cancelled != null && cancelled.get()) {
                    return null;
                }
                return scanPort(address, port, timeoutMs);
            }, portPool));
        }

        List<PortScanResult> results = new ArrayList<>(futures.size());
        for (CompletableFuture<PortScanResult> future : futures) {
            if (cancelled != null && cancelled.get()) {
                future.cancel(true);
                continue;
            }
            try {
                PortScanResult res = future.join();
                if (res != null) {
                    results.add(res);
                }
            } catch (Exception ignored) {
            }
        }
        results.sort(Comparator.comparingInt(PortScanResult::port));
        return results;
    }

    public void shutdown() {
        if (ownsExecutor) {
            portPool.shutdownNow();
        }
    }
}

