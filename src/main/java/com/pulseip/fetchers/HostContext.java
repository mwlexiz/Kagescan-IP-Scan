package com.pulseip.fetchers;

import com.pulseip.detection.PingResult;
import com.pulseip.net.NetBiosClient;
import com.pulseip.ports.PortScanResult;
import com.pulseip.range.IpAddress;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

public final class HostContext {

    private final IpAddress ipAddress;
    private final AtomicBoolean cancelled;
    private volatile PingResult pingResult;
    private volatile String hostname = "";
    private volatile String macAddress = "";
    private volatile String macVendor = "";
    private volatile NetBiosClient.NetBiosInfo netBiosInfo;
    private volatile List<PortScanResult> portResults = List.of();
    private final Map<String, String> values = new ConcurrentHashMap<>();

    public HostContext(IpAddress ipAddress, AtomicBoolean cancelled) {
        this.ipAddress = ipAddress;
        this.cancelled = cancelled;
    }

    public IpAddress getIpAddress() {
        return ipAddress;
    }

    public AtomicBoolean getCancelled() {
        return cancelled;
    }

    public boolean isCancelled() {
        return cancelled != null && cancelled.get();
    }

    public PingResult getPingResult() {
        return pingResult;
    }

    public void setPingResult(PingResult pingResult) {
        this.pingResult = pingResult;
    }

    public boolean isAlive() {
        return pingResult != null && pingResult.alive();
    }

    public String getHostname() {
        return hostname;
    }

    public void setHostname(String hostname) {
        this.hostname = hostname == null ? "" : hostname;
    }

    public String getMacAddress() {
        return macAddress;
    }

    public void setMacAddress(String macAddress) {
        this.macAddress = macAddress == null ? "" : macAddress;
    }

    public String getMacVendor() {
        return macVendor;
    }

    public void setMacVendor(String macVendor) {
        this.macVendor = macVendor == null ? "" : macVendor;
    }

    public NetBiosClient.NetBiosInfo getNetBiosInfo() {
        return netBiosInfo;
    }

    public void setNetBiosInfo(NetBiosClient.NetBiosInfo netBiosInfo) {
        this.netBiosInfo = netBiosInfo;
        if (netBiosInfo != null && !netBiosInfo.macAddress().isEmpty() && this.macAddress.isEmpty()) {
            this.macAddress = netBiosInfo.macAddress();
        }
    }

    public List<PortScanResult> getPortResults() {
        return portResults;
    }

    public void setPortResults(List<PortScanResult> portResults) {
        this.portResults = portResults == null ? List.of() : Collections.unmodifiableList(portResults);
    }

    public void putValue(String fetcherId, String value) {
        values.put(fetcherId, value == null ? "" : value);
    }

    public String getValue(String fetcherId) {
        return values.getOrDefault(fetcherId, "");
    }

    public Map<String, String> getValuesSnapshot() {
        return Map.copyOf(values);
    }
}

