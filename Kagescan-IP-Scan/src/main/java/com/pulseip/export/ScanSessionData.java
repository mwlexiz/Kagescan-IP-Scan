package com.pulseip.export;

import com.pulseip.detection.PingResult;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;
import com.pulseip.range.IpAddress;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ScanSessionData {

    public int schemaVersion = 1;
    public String rangeDescription = "";
    public String startIp = "";
    public String endIp = "";
    public String portsExpression = "";
    public long savedAtEpochMs;
    public List<HostEntry> hosts = new ArrayList<>();

    public static final class HostEntry {
        public String ip;
        public String status;
        public boolean alive;
        public long rttMs;
        public Integer ttl;
        public String pingMethod;
        public String pingError;
        public long scannedAtEpochMs;
        public Map<String, String> values = new LinkedHashMap<>();
        public List<PortEntry> ports = new ArrayList<>();
    }

    public static final class PortEntry {
        public int port;
        public String status;
        public String serviceName;
        public long latencyMs;
    }

    public static ScanSessionData fromResults(
            String rangeDescription,
            String startIp,
            String endIp,
            String portsExpression,
            List<HostResult> results
    ) {
        ScanSessionData data = new ScanSessionData();
        data.rangeDescription = rangeDescription == null ? "" : rangeDescription;
        data.startIp = startIp == null ? "" : startIp;
        data.endIp = endIp == null ? "" : endIp;
        data.portsExpression = portsExpression == null ? "" : portsExpression;
        data.savedAtEpochMs = System.currentTimeMillis();

        for (HostResult r : results) {
            HostEntry entry = new HostEntry();
            entry.ip = r.getIpString();
            entry.status = r.getStatus().name();
            entry.scannedAtEpochMs = r.getScannedAtEpochMs();
            if (r.getPingResult() != null) {
                entry.alive = r.getPingResult().alive();
                entry.rttMs = r.getPingResult().rttMs();
                entry.ttl = r.getPingResult().ttl();
                entry.pingMethod = r.getPingResult().methodUsed();
                entry.pingError = r.getPingResult().errorMessage();
            }
            entry.values.putAll(r.getValues());
            for (PortScanResult p : r.getPortResults()) {
                PortEntry pe = new PortEntry();
                pe.port = p.port();
                pe.status = p.status().name();
                pe.serviceName = p.serviceName();
                pe.latencyMs = p.latencyMs();
                entry.ports.add(pe);
            }
            data.hosts.add(entry);
        }
        return data;
    }

    public List<HostResult> toHostResults() {
        List<HostResult> list = new ArrayList<>();
        if (hosts == null) {
            return list;
        }
        for (HostEntry entry : hosts) {
            if (entry.ip == null || entry.ip.isBlank()) {
                continue;
            }
            IpAddress ip = IpAddress.parse(entry.ip);
            HostStatus status = HostStatus.DEAD;
            try {
                if (entry.status != null) {
                    status = HostStatus.valueOf(entry.status);
                }
            } catch (IllegalArgumentException ignored) {
            }
            PingResult ping = new PingResult(
                    entry.alive,
                    entry.rttMs,
                    entry.ttl,
                    entry.pingMethod == null ? "" : entry.pingMethod,
                    entry.pingError == null ? "" : entry.pingError
            );
            List<PortScanResult> ports = new ArrayList<>();
            if (entry.ports != null) {
                for (PortEntry pe : entry.ports) {
                    PortStatus ps = PortStatus.CLOSED;
                    try {
                        if (pe.status != null) ps = PortStatus.valueOf(pe.status);
                    } catch (IllegalArgumentException ignored) {
                    }
                    ports.add(new PortScanResult(pe.port, ps, pe.serviceName == null ? "" : pe.serviceName, pe.latencyMs));
                }
            }
            list.add(new HostResult(ip, status, ping, ports, entry.values, entry.scannedAtEpochMs));
        }
        return list;
    }
}

