package com.pulseip.ports;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public final class PortSpec {

    public static final String DEFAULT_PORTS = "21-22,23,25,80,443,445,3389,5800,5900";
    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65535;
    public static final int DEFAULT_LARGE_PORT_WARNING_THRESHOLD = 100;

    private static final Map<Integer, String> COMMON_SERVICES = Map.ofEntries(
            Map.entry(20, "FTP-Data"),
            Map.entry(21, "FTP"),
            Map.entry(22, "SSH"),
            Map.entry(23, "Telnet"),
            Map.entry(25, "SMTP"),
            Map.entry(53, "DNS"),
            Map.entry(67, "DHCP"),
            Map.entry(68, "DHCP"),
            Map.entry(69, "TFTP"),
            Map.entry(80, "HTTP"),
            Map.entry(110, "POP3"),
            Map.entry(111, "RPC"),
            Map.entry(123, "NTP"),
            Map.entry(135, "MSRPC"),
            Map.entry(137, "NetBIOS-NS"),
            Map.entry(138, "NetBIOS-DGM"),
            Map.entry(139, "NetBIOS-SSN"),
            Map.entry(143, "IMAP"),
            Map.entry(161, "SNMP"),
            Map.entry(389, "LDAP"),
            Map.entry(443, "HTTPS"),
            Map.entry(445, "SMB"),
            Map.entry(465, "SMTPS"),
            Map.entry(514, "Syslog"),
            Map.entry(548, "AFP"),
            Map.entry(554, "RTSP"),
            Map.entry(587, "Submission"),
            Map.entry(631, "IPP"),
            Map.entry(636, "LDAPS"),
            Map.entry(993, "IMAPS"),
            Map.entry(995, "POP3S"),
            Map.entry(1433, "MSSQL"),
            Map.entry(1521, "Oracle"),
            Map.entry(1883, "MQTT"),
            Map.entry(2049, "NFS"),
            Map.entry(3306, "MySQL"),
            Map.entry(3389, "RDP"),
            Map.entry(5000, "UPnP/HTTP"),
            Map.entry(5432, "PostgreSQL"),
            Map.entry(5800, "VNC-HTTP"),
            Map.entry(5900, "VNC"),
            Map.entry(6379, "Redis"),
            Map.entry(8000, "HTTP-Alt"),
            Map.entry(8080, "HTTP-Proxy"),
            Map.entry(8443, "HTTPS-Alt"),
            Map.entry(9090, "Web-Mgmt"),
            Map.entry(9100, "Printer"),
            Map.entry(27017, "MongoDB")
    );

    private final List<Integer> ports;
    private final String normalizedExpression;

    private PortSpec(List<Integer> ports, String normalizedExpression) {
        this.ports = ports;
        this.normalizedExpression = normalizedExpression;
    }

    public static PortSpec parse(String expression) {
        if (expression == null || expression.isBlank()) {
            return new PortSpec(List.of(), "");
        }
        TreeSet<Integer> uniqueSorted = new TreeSet<>();
        String[] tokens = expression.split("[,;\\s]+");

        for (String rawToken : tokens) {
            String token = rawToken.trim();
            if (token.isEmpty()) {
                continue;
            }
            if (token.contains("-")) {
                String[] bounds = token.split("-", -1);
                if (bounds.length != 2 || bounds[0].isBlank() || bounds[1].isBlank()) {
                    throw new IllegalArgumentException("Invalid port range: '" + token + "'. Use format start-end (e.g. 21-22).");
                }
                int start = parseSinglePort(bounds[0].trim(), token);
                int end = parseSinglePort(bounds[1].trim(), token);
                if (start > end) {
                    throw new IllegalArgumentException("Invalid port range '" + token + "': start port (" + start + ") is greater than end port (" + end + ").");
                }
                for (int p = start; p <= end; p++) {
                    uniqueSorted.add(p);
                }
            } else {
                uniqueSorted.add(parseSinglePort(token, token));
            }
        }

        List<Integer> list = Collections.unmodifiableList(uniqueSorted.stream().toList());
        return new PortSpec(list, formatCompact(list));
    }

    private static int parseSinglePort(String text, String contextToken) {
        int port;
        try {
            port = Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid port number '" + text + "' in '" + contextToken + "'.");
        }
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("Port " + port + " is out of valid range (" + MIN_PORT + "-" + MAX_PORT + ").");
        }
        return port;
    }

    public static String formatCompact(List<Integer> sortedPorts) {
        if (sortedPorts == null || sortedPorts.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        int rangeStart = sortedPorts.getFirst();
        int prev = rangeStart;
        for (int i = 1; i < sortedPorts.size(); i++) {
            int curr = sortedPorts.get(i);
            if (curr == prev + 1) {
                prev = curr;
            } else {
                appendRange(sb, rangeStart, prev);
                rangeStart = curr;
                prev = curr;
            }
        }
        appendRange(sb, rangeStart, prev);
        return sb.toString();
    }

    private static void appendRange(StringBuilder sb, int start, int end) {
        if (!sb.isEmpty()) {
            sb.append(',');
        }
        if (start == end) {
            sb.append(start);
        } else {
            sb.append(start).append('-').append(end);
        }
    }

    public static String getServiceName(int port) {
        return COMMON_SERVICES.getOrDefault(port, "");
    }

    public List<Integer> getPorts() {
        return ports;
    }

    public int count() {
        return ports.size();
    }

    public boolean isEmpty() {
        return ports.isEmpty();
    }

    public boolean isLargeRange(int threshold) {
        return ports.size() > threshold;
    }

    public String getNormalizedExpression() {
        return normalizedExpression;
    }

    @Override
    public String toString() {
        return normalizedExpression;
    }
}

