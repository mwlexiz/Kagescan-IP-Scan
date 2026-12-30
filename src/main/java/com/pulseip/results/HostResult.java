package com.pulseip.results;

import com.pulseip.detection.PingResult;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;
import com.pulseip.range.IpAddress;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class HostResult {

    private final IpAddress ipAddress;
    private final HostStatus status;
    private final PingResult pingResult;
    private final List<PortScanResult> portResults;
    private final Map<String, String> values;
    private final long scannedAtEpochMs;

    public HostResult(
            IpAddress ipAddress,
            HostStatus status,
            PingResult pingResult,
            List<PortScanResult> portResults,
            Map<String, String> values,
            long scannedAtEpochMs
    ) {
        this.ipAddress = ipAddress;
        this.status = status;
        this.pingResult = pingResult;
        this.portResults = portResults == null ? List.of() : Collections.unmodifiableList(new ArrayList<>(portResults));
        this.values = values == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(values));
        this.scannedAtEpochMs = scannedAtEpochMs > 0 ? scannedAtEpochMs : Instant.now().toEpochMilli();
    }

    public IpAddress getIpAddress() {
        return ipAddress;
    }

    public String getIpString() {
        return ipAddress.getHostAddress();
    }

    public HostStatus getStatus() {
        return status;
    }

    public boolean isAlive() {
        return status == HostStatus.ALIVE || status == HostStatus.ALIVE_WITH_PORTS;
    }

    public boolean hasOpenPorts() {
        return status == HostStatus.ALIVE_WITH_PORTS
                || portResults.stream().anyMatch(p -> p.status() == PortStatus.OPEN);
    }

    public PingResult getPingResult() {
        return pingResult;
    }

    public long getPingMs() {
        return (pingResult != null && pingResult.alive()) ? pingResult.rttMs() : Long.MAX_VALUE;
    }

    public List<PortScanResult> getPortResults() {
        return portResults;
    }

    public List<PortScanResult> getOpenPorts() {
        return portResults.stream().filter(p -> p.status() == PortStatus.OPEN).toList();
    }

    public Map<String, String> getValues() {
        return values;
    }

    public String getValue(String fetcherId) {
        if (FetcherRegistry.ID_IP.equals(fetcherId)) {
            return ipAddress.getHostAddress();
        }
        return values.getOrDefault(fetcherId, "");
    }

    public String getHostname() {
        String v = getValue(FetcherRegistry.ID_HOSTNAME);
        return "[n/a]".equals(v) ? "" : v;
    }

    public String getMacAddress() {
        return getValue(FetcherRegistry.ID_MAC);
    }

    public long getScannedAtEpochMs() {
        return scannedAtEpochMs;
    }

    public String formatCompleteText(List<String> columnIds, Map<String, String> columnLabels) {
        StringBuilder sb = new StringBuilder();
        for (String id : columnIds) {
            String label = columnLabels.getOrDefault(id, id);
            String val = getValue(id);
            if (!val.isEmpty()) {
                if (!sb.isEmpty()) sb.append('\t');
                sb.append(label).append(": ").append(val);
            }
        }
        return sb.toString();
    }
}

