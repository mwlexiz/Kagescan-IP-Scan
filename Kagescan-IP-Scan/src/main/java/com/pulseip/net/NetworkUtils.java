package com.pulseip.net;

import com.pulseip.range.IpRangeParser;
import com.pulseip.range.IpRangeSpec;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class NetworkUtils {

    private NetworkUtils() {
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win");
    }

    public static boolean isMac() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac");
    }

    public static boolean isLinux() {
        return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("nux");
    }

    public static List<LocalNetworkInfo> detectLocalNetworks() {
        List<LocalNetworkInfo> ipv4Nets = new ArrayList<>();
        List<LocalNetworkInfo> ipv6Nets = new ArrayList<>();

        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return List.of();
            }
            for (NetworkInterface nif : Collections.list(interfaces)) {
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                String mac = formatMac(nif.getHardwareAddress());
                for (InterfaceAddress ifAddr : nif.getInterfaceAddresses()) {
                    InetAddress addr = ifAddr.getAddress();
                    if (addr == null || addr.isLoopbackAddress()) {
                        continue;
                    }
                    short prefix = ifAddr.getNetworkPrefixLength();
                    if (addr instanceof Inet4Address) {
                        if (prefix <= 0 || prefix > 32) {
                            prefix = 24;
                        }
                        try {
                            IpRangeSpec range = IpRangeParser.fromInterfaceAddress(addr, prefix);
                            ipv4Nets.add(new LocalNetworkInfo(
                                    nif.getName(),
                                    nif.getDisplayName(),
                                    addr.getHostAddress(),
                                    prefix,
                                    mac,
                                    false,
                                    range
                            ));
                        } catch (IllegalArgumentException ignored) {

                        }
                    } else if (addr instanceof Inet6Address && !addr.isLinkLocalAddress()) {
                        if (prefix <= 0 || prefix > 128) {
                            prefix = 120;
                        }
                        try {
                            IpRangeSpec range = IpRangeParser.fromInterfaceAddress(addr, prefix);
                            String cleanIp = addr.getHostAddress();
                            int pct = cleanIp.indexOf('%');
                            if (pct >= 0) {
                                cleanIp = cleanIp.substring(0, pct);
                            }
                            ipv6Nets.add(new LocalNetworkInfo(
                                    nif.getName(),
                                    nif.getDisplayName(),
                                    cleanIp,
                                    prefix,
                                    mac,
                                    true,
                                    range
                            ));
                        } catch (IllegalArgumentException ignored) {
                        }
                    }
                }
            }
        } catch (SocketException ignored) {
            return List.of();
        }

        ipv4Nets.sort((a, b) -> Integer.compare(scoreInterface(b), scoreInterface(a)));

        List<LocalNetworkInfo> combined = new ArrayList<>(ipv4Nets);
        combined.addAll(ipv6Nets);
        return combined;
    }

    public static Optional<LocalNetworkInfo> detectPrimaryLocalNetwork() {
        List<LocalNetworkInfo> nets = detectLocalNetworks();
        return nets.isEmpty() ? Optional.empty() : Optional.of(nets.getFirst());
    }

    private static int scoreInterface(LocalNetworkInfo info) {
        int score = 0;
        String ip = info.localIp();
        String name = (info.displayName() + " " + info.interfaceName()).toLowerCase(Locale.ROOT);

        if (ip.startsWith("192.168.")) score += 50;
        else if (ip.startsWith("10.")) score += 45;
        else if (ip.startsWith("172.")) score += 40;
        else if (ip.startsWith("169.254.")) score -= 100;

        if (name.contains("wi-fi") || name.contains("wifi") || name.contains("wireless") || name.contains("wlan")) {
            score += 20;
        }
        if (name.contains("ethernet") || name.contains("eth") || name.contains("en0")) {
            score += 25;
        }
        if (name.contains("virtual") || name.contains("vmware") || name.contains("vbox")
                || name.contains("hyper-v") || name.contains("wsl") || name.contains("docker")
                || name.contains("vpn") || name.contains("tailscale") || name.contains("loopback")
                || name.contains("vethernet")) {
            score -= 40;
        }
        if (info.macAddress() != null && !info.macAddress().isBlank()) {
            score += 10;
        }
        return score;
    }

    public static Map<String, String> getLocalIpToMacMap() {
        Map<String, String> map = new HashMap<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return map;
            }
            for (NetworkInterface nif : Collections.list(interfaces)) {
                String mac = formatMac(nif.getHardwareAddress());
                if (mac.isEmpty()) {
                    continue;
                }
                for (InterfaceAddress ifAddr : nif.getInterfaceAddresses()) {
                    InetAddress addr = ifAddr.getAddress();
                    if (addr != null) {
                        String hostAddr = addr.getHostAddress();
                        int pct = hostAddr.indexOf('%');
                        if (pct >= 0) {
                            hostAddr = hostAddr.substring(0, pct);
                        }
                        map.put(hostAddr, mac);
                    }
                }
            }
        } catch (SocketException ignored) {
        }
        return map;
    }

    public static String formatMac(byte[] hardwareAddress) {
        if (hardwareAddress == null || hardwareAddress.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(hardwareAddress.length * 3 - 1);
        for (int i = 0; i < hardwareAddress.length; i++) {
            if (i > 0) sb.append(':');
            sb.append(String.format("%02X", hardwareAddress[i] & 0xFF));
        }
        return sb.toString();
    }

    public static String normalizeMac(String rawMac) {
        if (rawMac == null || rawMac.isBlank()) {
            return "";
        }
        String cleaned = rawMac.trim().replace('-', ':').toUpperCase(Locale.ROOT);
        String[] parts = cleaned.split(":");
        if (parts.length != 6) {
            return "";
        }
        StringBuilder sb = new StringBuilder(17);
        for (int i = 0; i < 6; i++) {
            String p = parts[i].trim();
            if (p.length() == 1) {
                p = "0" + p;
            }
            if (p.length() != 2 || !p.matches("[0-9A-F]{2}")) {
                return "";
            }
            if (i > 0) sb.append(':');
            sb.append(p);
        }
        String normalized = sb.toString();
        if (normalized.equals("FF:FF:FF:FF:FF:FF") || normalized.equals("00:00:00:00:00:00")) {
            return "";
        }
        return normalized;
    }

    private static final Pattern WIN_DEFAULT_ROUTE = Pattern.compile(
            "^\\s*0\\.0\\.0\\.0\\s+0\\.0\\.0\\.0\\s+(\\d{1,3}(?:\\.\\d{1,3}){3})\\s+\\d{1,3}(?:\\.\\d{1,3}){3}\\s+(\\d+)\\s*$");
    private static final Pattern LINUX_DEFAULT_ROUTE = Pattern.compile(
            "default\\s+via\\s+(\\d{1,3}(?:\\.\\d{1,3}){3})");
    private static final Pattern MAC_DEFAULT_GATEWAY = Pattern.compile(
            "gateway:\\s*(\\d{1,3}(?:\\.\\d{1,3}){3})");

    public static Optional<String> detectDefaultGateway() {
        Process process = null;
        try {
            if (isWindows()) {
                process = new ProcessBuilder("route", "print", "0.0.0.0")
                        .redirectErrorStream(true)
                        .start();
                String bestGateway = null;
                int bestMetric = Integer.MAX_VALUE;
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        Matcher m = WIN_DEFAULT_ROUTE.matcher(line);
                        if (m.matches()) {
                            String gw = m.group(1);
                            int metric = Integer.parseInt(m.group(2));
                            if (metric < bestMetric && !gw.equals("0.0.0.0")) {
                                bestMetric = metric;
                                bestGateway = gw;
                            }
                        }
                    }
                }
                process.waitFor(3, TimeUnit.SECONDS);
                return Optional.ofNullable(bestGateway);
            } else if (isLinux()) {
                process = new ProcessBuilder("ip", "route", "show", "default")
                        .redirectErrorStream(true)
                        .start();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        Matcher m = LINUX_DEFAULT_ROUTE.matcher(line);
                        if (m.find()) {
                            return Optional.of(m.group(1));
                        }
                    }
                }
                process.waitFor(3, TimeUnit.SECONDS);
            } else if (isMac()) {
                process = new ProcessBuilder("route", "-n", "get", "default")
                        .redirectErrorStream(true)
                        .start();
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        Matcher m = MAC_DEFAULT_GATEWAY.matcher(line);
                        if (m.find()) {
                            return Optional.of(m.group(1));
                        }
                    }
                }
                process.waitFor(3, TimeUnit.SECONDS);
            }
        } catch (IOException | InterruptedException | NumberFormatException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        } finally {
            if (process != null) {
                process.destroyForcibly();
            }
        }
        return Optional.empty();
    }
}

