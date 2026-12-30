package com.pulseip.detection;

public enum PingMethod {
    ICMP_AND_TCP("ICMP + TCP Fallback"),
    ICMP_ONLY("ICMP (Java Reachable / Native Ping)"),
    NATIVE_PING("Native OS Ping (with TTL)"),
    TCP_ONLY("TCP Probe Only");

    private final String label;

    PingMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

