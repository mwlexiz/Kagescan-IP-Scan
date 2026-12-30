package com.pulseip.detection;

public record PingResult(
        boolean alive,
        long rttMs,
        Integer ttl,
        String methodUsed,
        String errorMessage
) {
    public static PingResult alive(long rttMs, Integer ttl, String methodUsed) {
        return new PingResult(true, Math.max(0L, rttMs), ttl, methodUsed, "");
    }

    public static PingResult dead(String methodUsed, String errorMessage) {
        return new PingResult(false, -1L, null, methodUsed, errorMessage == null ? "" : errorMessage);
    }

    public String formatPingCell() {
        if (!alive) {
            return "[n/a]";
        }
        return rttMs <= 0 ? "<1 ms" : rttMs + " ms";
    }
}

