package com.pulseip.ports;

public record PortScanResult(
        int port,
        PortStatus status,
        String serviceName,
        long latencyMs
) {
    public String formatShort() {
        if (serviceName != null && !serviceName.isEmpty()) {
            return port + " (" + serviceName + ")";
        }
        return String.valueOf(port);
    }
}

