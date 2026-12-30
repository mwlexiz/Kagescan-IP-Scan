package com.pulseip.fetchers;

import com.pulseip.engine.ScanConfig;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;
import com.pulseip.ports.TcpPortScanner;

import java.util.List;
import java.util.stream.Collectors;

public final class PortsFetcher implements Fetcher {

    private final TcpPortScanner portScanner;

    public PortsFetcher(TcpPortScanner portScanner) {
        this.portScanner = portScanner;
    }

    @Override
    public String getId() {
        return FetcherRegistry.ID_PORTS;
    }

    @Override
    public String getI18nKey() {
        return "col.ports";
    }

    @Override
    public String getFallbackName() {
        return "Ports";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 125;
    }

    @Override
    public int getExecutionOrder() {
        return 30;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        if (!config.portScanEnabled() || config.portSpec() == null || config.portSpec().isEmpty()) {
            return "";
        }
        if (context.isCancelled()) {
            return "";
        }
        List<PortScanResult> results = portScanner.scanPorts(
                context.getIpAddress().toInetAddress(),
                config.portSpec().getPorts(),
                config.portTimeoutMs(),
                context.getCancelled()
        );
        context.setPortResults(results);
        return formatOpenPorts(results);
    }

    public static String formatOpenPorts(List<PortScanResult> results) {
        if (results == null || results.isEmpty()) {
            return "[n/a]";
        }
        List<PortScanResult> open = results.stream()
                .filter(r -> r.status() == PortStatus.OPEN)
                .toList();
        if (open.isEmpty()) {
            return "[n/a]";
        }
        return open.stream()
                .map(r -> String.valueOf(r.port()))
                .collect(Collectors.joining(", "));
    }
}

