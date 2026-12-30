package com.pulseip.net;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ArpCache {

    private static final long CACHE_TTL_MS = 1_500L;

    private static final Pattern WIN_ARP_LINE = Pattern.compile(
            "^\\s*(\\d{1,3}(?:\\.\\d{1,3}){3})\\s+([0-9a-fA-F]{2}(?:-[0-9a-fA-F]{2}){5})\\s+.*$");

    private static final Pattern BSD_ARP_LINE = Pattern.compile(
            "\\((\\d{1,3}(?:\\.\\d{1,3}){3})\\)\\s+at\\s+([0-9a-fA-F]{1,2}(?::[0-9a-fA-F]{1,2}){5})");

    private static final Pattern IP_NEIGH_LINE = Pattern.compile(
            "^(\\S+)\\s+dev\\s+\\S+\\s+lladdr\\s+([0-9a-fA-F]{2}(?::[0-9a-fA-F]{2}){5})\\b");

    private volatile Map<String, String> cache = Map.of();
    private volatile long lastRefreshTime = 0L;
    private final Map<String, String> localIpToMac;

    public ArpCache() {
        this.localIpToMac = NetworkUtils.getLocalIpToMacMap();
    }

    public String lookupMac(String ipAddress) {
        if (ipAddress == null || ipAddress.isBlank()) {
            return "";
        }
        String local = localIpToMac.get(ipAddress);
        if (local != null && !local.isEmpty()) {
            return local;
        }
        ensureFresh(false);
        String mac = cache.get(ipAddress);
        if (mac != null && !mac.isEmpty()) {
            return mac;
        }

        if (System.currentTimeMillis() - lastRefreshTime > 400L) {
            ensureFresh(true);
            mac = cache.get(ipAddress);
            if (mac != null) {
                return mac;
            }
        }
        return "";
    }

    public void invalidate() {
        lastRefreshTime = 0L;
    }

    private void ensureFresh(boolean force) {
        long now = System.currentTimeMillis();
        if (!force && (now - lastRefreshTime) < CACHE_TTL_MS && !cache.isEmpty()) {
            return;
        }
        synchronized (this) {
            now = System.currentTimeMillis();
            if (!force && (now - lastRefreshTime) < CACHE_TTL_MS && !cache.isEmpty()) {
                return;
            }
            Map<String, String> fresh = readOsArpTable();
            this.cache = fresh;
            this.lastRefreshTime = System.currentTimeMillis();
        }
    }

    private Map<String, String> readOsArpTable() {
        Map<String, String> result = new HashMap<>();
        if (NetworkUtils.isWindows()) {
            parseWindowsArp(result);
        } else if (NetworkUtils.isLinux()) {
            if (!parseLinuxProcArp(result)) {
                parseLinuxIpNeigh(result);
            }
        } else {
            parseBsdArp(result);
        }
        return result;
    }

    private void parseWindowsArp(Map<String, String> result) {
        Process process = null;
        try {
            process = new ProcessBuilder("arp", "-a")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher m = WIN_ARP_LINE.matcher(line);
                    if (m.matches()) {
                        String ip = m.group(1);
                        String mac = NetworkUtils.normalizeMac(m.group(2));
                        if (!mac.isEmpty()) {
                            result.put(ip, mac);
                        }
                    }
                }
            }
            process.waitFor(3, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        } finally {
            if (process != null) {
                process.destroyForcibly();
            }
        }
    }

    private boolean parseLinuxProcArp(Map<String, String> result) {
        Path procArp = Path.of("/proc/net/arp");
        if (!Files.isReadable(procArp)) {
            return false;
        }
        try (BufferedReader reader = Files.newBufferedReader(procArp, StandardCharsets.UTF_8)) {
            String line = reader.readLine();
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split("\\s+");
                if (parts.length >= 4) {
                    String ip = parts[0];
                    String mac = NetworkUtils.normalizeMac(parts[3]);
                    if (!mac.isEmpty()) {
                        result.put(ip, mac);
                    }
                }
            }
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private void parseLinuxIpNeigh(Map<String, String> result) {
        Process process = null;
        try {
            process = new ProcessBuilder("ip", "neigh", "show")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher m = IP_NEIGH_LINE.matcher(line);
                    if (m.find()) {
                        String ip = m.group(1);
                        String mac = NetworkUtils.normalizeMac(m.group(2));
                        if (!mac.isEmpty()) {
                            result.put(ip, mac);
                        }
                    }
                }
            }
            process.waitFor(3, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        } finally {
            if (process != null) {
                process.destroyForcibly();
            }
        }
    }

    private void parseBsdArp(Map<String, String> result) {
        Process process = null;
        try {
            process = new ProcessBuilder("arp", "-an")
                    .redirectErrorStream(true)
                    .start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher m = BSD_ARP_LINE.matcher(line);
                    if (m.find()) {
                        String ip = m.group(1);
                        String mac = NetworkUtils.normalizeMac(m.group(2));
                        if (!mac.isEmpty()) {
                            result.put(ip, mac);
                        }
                    }
                }
            }
            process.waitFor(3, TimeUnit.SECONDS);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        } finally {
            if (process != null) {
                process.destroyForcibly();
            }
        }
    }
}

