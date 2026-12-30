package com.pulseip.fetchers;

import com.pulseip.detection.PingResult;
import com.pulseip.engine.ScanConfig;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class AdditionalInfoFetcher implements Fetcher {

    @Override
    public String getId() {
        return FetcherRegistry.ID_INFO;
    }

    @Override
    public String getI18nKey() {
        return "col.info";
    }

    @Override
    public String getFallbackName() {
        return "Additional Info";
    }

    @Override
    public int getDefaultColumnWidth() {
        return 175;
    }

    @Override
    public int getExecutionOrder() {
        return 90;
    }

    @Override
    public String fetch(HostContext context, ScanConfig config) {
        List<String> parts = new ArrayList<>();
        PingResult ping = context.getPingResult();
        if (ping != null && ping.alive()) {
            if (ping.methodUsed() != null && !ping.methodUsed().isEmpty()) {
                parts.add("Via " + ping.methodUsed());
            }
            if (ping.ttl() != null) {
                parts.add("TTL=" + ping.ttl() + " (" + inferOsFromTtl(ping.ttl()) + ")");
            }
        }
        List<PortScanResult> ports = context.getPortResults();
        if (ports != null && !ports.isEmpty()) {
            List<PortScanResult> open = ports.stream()
                    .filter(p -> p.status() == PortStatus.OPEN)
                    .toList();
            long filtered = ports.stream()
                    .filter(p -> p.status() == PortStatus.FILTERED)
                    .count();
            if (!open.isEmpty()) {
                String services = open.stream()
                        .map(PortScanResult::formatShort)
                        .limit(5)
                        .collect(Collectors.joining(", "));
                parts.add("Services: " + services + (open.size() > 5 ? " ..." : ""));
            }
            if (filtered > 0) {
                parts.add("Filtered: " + filtered);
            }
        }
        return String.join(" | ", parts);
    }

    private static String inferOsFromTtl(int ttl) {
        if (ttl <= 64) return "Linux/Unix/macOS";
        if (ttl <= 128) return "Windows";
        return "Network Device";
    }
}

