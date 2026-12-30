package com.pulseip.detection;

import com.pulseip.net.NetworkUtils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ConnectException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class HostDetector {

    private static final int[] DEFAULT_TCP_PROBE_PORTS = {80, 443, 445, 22, 135, 3389};

    private static final Pattern TTL_PATTERN = Pattern.compile("(?i)\\bttl[=:]\\s*(\\d+)");
    private static final Pattern TIME_PATTERN = Pattern.compile("(?i)(?:time|tempo)[=<:]\\s*([0-9]+(?:\\.[0-9]+)?)\\s*ms");

    public PingResult detect(
            InetAddress address,
            PingMethod method,
            int timeoutMs,
            int retries,
            List<Integer> extraTcpProbePorts,
            AtomicBoolean cancelled
    ) {
        int attempts = Math.max(1, retries);
        int effectiveTimeout = Math.max(100, timeoutMs);

        PingResult lastResult = PingResult.dead(method.name(), "No response");

        for (int attempt = 0; attempt < attempts; attempt++) {
            if (cancelled != null && cancelled.get()) {
                return PingResult.dead("Cancelled", "Scan cancelled");
            }
            lastResult = switch (method) {
                case ICMP_ONLY -> tryIcmpOrNative(address, effectiveTimeout);
                case NATIVE_PING -> tryNativePing(address, effectiveTimeout);
                case TCP_ONLY -> tryTcpProbe(address, effectiveTimeout, extraTcpProbePorts, cancelled);
                case ICMP_AND_TCP -> {
                    PingResult icmp = tryIcmpOrNative(address, effectiveTimeout);
                    if (icmp.alive()) {
                        yield icmp;
                    }
                    yield tryTcpProbe(address, Math.min(effectiveTimeout, 600), extraTcpProbePorts, cancelled);
                }
            };
            if (lastResult.alive()) {
                return lastResult;
            }
        }
        return lastResult;
    }

    private PingResult tryIcmpOrNative(InetAddress address, int timeoutMs) {
        long startNanos = System.nanoTime();
        try {
            boolean reachable = address.isReachable(timeoutMs);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            if (reachable) {
                return PingResult.alive(elapsedMs, null, "ICMP");
            }
        } catch (IOException e) {

            return tryNativePing(address, timeoutMs);
        }
        return PingResult.dead("ICMP", "Timed out");
    }

    public PingResult tryNativePing(InetAddress address, int timeoutMs) {
        String host = address.getHostAddress();
        boolean ipv6 = address instanceof Inet6Address;
        List<String> command;

        if (NetworkUtils.isWindows()) {
            command = ipv6
                    ? List.of("ping", "-6", "-n", "1", "-w", String.valueOf(timeoutMs), host)
                    : List.of("ping", "-4", "-n", "1", "-w", String.valueOf(timeoutMs), host);
        } else if (NetworkUtils.isMac()) {
            int timeoutSec = Math.max(1, (timeoutMs + 999) / 1000);
            command = ipv6
                    ? List.of("ping6", "-c", "1", host)
                    : List.of("ping", "-c", "1", "-W", String.valueOf(timeoutMs), "-t", String.valueOf(timeoutSec), host);
        } else {
            int timeoutSec = Math.max(1, (timeoutMs + 999) / 1000);
            command = ipv6
                    ? List.of("ping", "-6", "-c", "1", "-W", String.valueOf(timeoutSec), host)
                    : List.of("ping", "-4", "-c", "1", "-W", String.valueOf(timeoutSec), host);
        }

        Process process = null;
        long startNanos = System.nanoTime();
        try {
            process = new ProcessBuilder(command).redirectErrorStream(true).start();
            StringBuilder output = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    output.append(line).append('\n');
                }
            }
            boolean finished = process.waitFor(timeoutMs + 1500L, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return PingResult.dead("Native Ping", "Process timed out");
            }
            int exitCode = process.exitValue();
            long fallbackElapsed = (System.nanoTime() - startNanos) / 1_000_000L;
            String text = output.toString();

            Matcher ttlMatcher = TTL_PATTERN.matcher(text);
            Integer ttl = ttlMatcher.find() ? Integer.parseInt(ttlMatcher.group(1)) : null;

            Matcher timeMatcher = TIME_PATTERN.matcher(text);
            Long parsedMs = null;
            if (timeMatcher.find()) {
                parsedMs = Math.round(Double.parseDouble(timeMatcher.group(1)));
            }

            boolean confirmedReply = exitCode == 0 && (ttl != null || parsedMs != null || !NetworkUtils.isWindows());
            if (confirmedReply) {
                return PingResult.alive(parsedMs != null ? parsedMs : fallbackElapsed, ttl, "ICMP (Ping)");
            }
            return PingResult.dead("Native Ping", "Host unreachable");
        } catch (IOException e) {
            return PingResult.dead("Native Ping", e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return PingResult.dead("Native Ping", "Interrupted");
        } finally {
            if (process != null) {
                process.destroyForcibly();
            }
        }
    }

    private PingResult tryTcpProbe(
            InetAddress address,
            int timeoutMs,
            List<Integer> extraPorts,
            AtomicBoolean cancelled
    ) {
        int[] probePorts = buildProbePortList(extraPorts);
        int perPortTimeout = Math.max(120, Math.min(timeoutMs, 450));

        for (int port : probePorts) {
            if (cancelled != null && cancelled.get()) {
                return PingResult.dead("TCP", "Cancelled");
            }
            long startNanos = System.nanoTime();
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(address, port), perPortTimeout);
                long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
                return PingResult.alive(elapsedMs, null, "TCP:" + port + " (SYN/ACK)");
            } catch (ConnectException refused) {

                long elapsedMs = Math.max(1L, (System.nanoTime() - startNanos) / 1_000_000L);
                return PingResult.alive(elapsedMs, null, "TCP:" + port + " (RST)");
            } catch (IOException ignored) {

            }
        }
        return PingResult.dead("TCP", "No TCP response");
    }

    private int[] buildProbePortList(List<Integer> extraPorts) {
        if (extraPorts == null || extraPorts.isEmpty()) {
            return DEFAULT_TCP_PROBE_PORTS;
        }
        int limit = Math.min(extraPorts.size(), 4);
        int[] combined = new int[limit + 3];
        for (int i = 0; i < limit; i++) {
            combined[i] = extraPorts.get(i);
        }
        combined[limit] = 80;
        combined[limit + 1] = 443;
        combined[limit + 2] = 445;
        return combined;
    }
}

