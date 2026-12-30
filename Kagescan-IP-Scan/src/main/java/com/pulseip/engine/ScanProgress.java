package com.pulseip.engine;

public record ScanProgress(
        long scannedHosts,
        long totalHosts,
        long aliveHosts,
        long hostsWithOpenPorts,
        int activeThreads,
        long elapsedMs
) {
    public int getPercentComplete() {
        if (totalHosts <= 0) {
            return 0;
        }
        return (int) Math.min(100L, (scannedHosts * 100L) / totalHosts);
    }

    public double getHostsPerSecond() {
        if (elapsedMs <= 0) {
            return 0.0;
        }
        return (scannedHosts * 1000.0) / elapsedMs;
    }
}

