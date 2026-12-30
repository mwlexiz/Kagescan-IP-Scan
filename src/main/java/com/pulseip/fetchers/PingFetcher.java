package com.pulseip.fetchers;

import com.pulseip.detection.HostDetector;
import com.pulseip.detection.PingResult;
import com.pulseip.engine.ScanConfig;

import java.util.List;

public final class PingFetcher implements Fetcher {

    private final HostDetector hostDetector;

    public PingFetcher(HostDetector hostDetector) {
        this.hostDetector = hostDetector;
    }

    @Override
    public String getId() {
        return FetcherRegistry.ID_PING;
    }

    @Override
    public String getI18nKey() {
        return "col.ping";
    }

    @Override
    public String getFallbackName() {
        return "Ping";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 80;
    }

    @Override
    public int getExecutionOrder() {
        return 10;
    }

    @Override
    public boolean isRequired() {
        return true;
    }

    @Override
    public boolean runOnDeadHosts() {
        return true;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        List<Integer> extraPorts = config.portSpec() != null ? config.portSpec().getPorts() : List.of();
        PingResult result = hostDetector.detect(
                context.getIpAddress().toInetAddress(),
                config.pingMethod(),
                config.pingTimeoutMs(),
                config.pingRetries(),
                extraPorts,
                context.getCancelled()
        );
        context.setPingResult(result);
        return result.formatPingCell();
    }
}

