package com.pulseip.engine;

import com.pulseip.detection.PingMethod;
import com.pulseip.ports.PortSpec;

import java.util.List;

public record ScanConfig(
        int threadCount,
        PingMethod pingMethod,
        int pingTimeoutMs,
        int pingRetries,
        boolean portScanEnabled,
        PortSpec portSpec,
        int portTimeoutMs,
        boolean scanDeadHosts,
        boolean skipBroadcastAddresses,
        List<String> enabledFetcherIds
) {
    public boolean isFetcherEnabled(String id) {
        return enabledFetcherIds.contains(id);
    }
}

