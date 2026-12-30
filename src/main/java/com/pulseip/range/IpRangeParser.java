package com.pulseip.range;

import java.math.BigInteger;
import java.net.InetAddress;
import java.net.UnknownHostException;

public final class IpRangeParser {

    private IpRangeParser() {
    }

    public static IpRangeSpec parseRange(String startIpText, String endIpText) {
        if (startIpText == null || startIpText.isBlank()) {
            throw new IllegalArgumentException("Start IP address is required.");
        }
        String startTrimmed = startIpText.trim();

        if (startTrimmed.contains("/")) {
            return parseCidr(startTrimmed);
        }
        IpAddress start = IpAddress.parse(startTrimmed);
        if (endIpText == null || endIpText.isBlank()) {
            return new IpRangeSpec(start, start, IpRangeMode.SINGLE_IP, start.getHostAddress());
        }
        IpAddress end = IpAddress.parse(endIpText.trim());
        IpRangeMode mode = start.equals(end) ? IpRangeMode.SINGLE_IP : IpRangeMode.IP_RANGE;
        return new IpRangeSpec(start, end, mode, start + " - " + end);
    }

    public static IpRangeSpec parseSingle(String ipOrHostText) {
        if (ipOrHostText == null || ipOrHostText.isBlank()) {
            throw new IllegalArgumentException("Target IP address or hostname is required.");
        }
        String trimmed = ipOrHostText.trim();
        if (trimmed.contains("/")) {
            return parseCidr(trimmed);
        }
        IpAddress ip;
        if (IpAddress.isLiteralIp(trimmed)) {
            ip = IpAddress.parse(trimmed);
        } else {
            try {
                InetAddress resolved = InetAddress.getByName(trimmed);
                ip = IpAddress.of(resolved);
            } catch (UnknownHostException e) {
                throw new IllegalArgumentException("Cannot resolve hostname '" + trimmed + "': " + e.getMessage(), e);
            }
        }
        return new IpRangeSpec(ip, ip, IpRangeMode.SINGLE_IP, ip.getHostAddress());
    }

    public static IpRangeSpec parseCidr(String cidrText) {
        if (cidrText == null || cidrText.isBlank()) {
            throw new IllegalArgumentException("CIDR expression cannot be empty.");
        }
        String trimmed = cidrText.trim();
        String[] parts = trimmed.split("/", -1);
        if (parts.length != 2) {
            throw new IllegalArgumentException("Invalid CIDR notation: '" + trimmed + "'. Expected format like 192.168.1.0/24.");
        }
        IpAddress base = IpAddress.parse(parts[0].trim());
        int prefixLength;
        try {
            prefixLength = Integer.parseInt(parts[1].trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid CIDR prefix length: '" + parts[1] + "'");
        }
        int totalBits = base.isIpv6() ? 128 : 32;
        if (prefixLength < 0 || prefixLength > totalBits) {
            throw new IllegalArgumentException("CIDR prefix length must be between 0 and " + totalBits + " for "
                    + (base.isIpv6() ? "IPv6" : "IPv4") + ".");
        }
        int hostBits = totalBits - prefixLength;
        if (hostBits > 20) {
            throw new IllegalArgumentException(
                    "CIDR block /" + prefixLength + " is too large to scan (exceeds "
                            + IpRangeSpec.MAX_SAFE_SCAN_HOSTS + " hosts). Use a narrower prefix.");
        }

        BigInteger fullMask = BigInteger.ONE.shiftLeft(totalBits).subtract(BigInteger.ONE);
        BigInteger hostMask = hostBits == 0
                ? BigInteger.ZERO
                : BigInteger.ONE.shiftLeft(hostBits).subtract(BigInteger.ONE);
        BigInteger networkMask = fullMask.xor(hostMask);

        BigInteger network = base.toBigInteger().and(networkMask);
        BigInteger broadcast = network.or(hostMask);

        BigInteger firstHost = network;
        BigInteger lastHost = broadcast;
        if (!base.isIpv6() && prefixLength <= 30 && hostBits >= 2) {
            firstHost = network.add(BigInteger.ONE);
            lastHost = broadcast.subtract(BigInteger.ONE);
        }

        IpAddress start = IpAddress.fromBigInteger(firstHost, base.isIpv6());
        IpAddress end = IpAddress.fromBigInteger(lastHost, base.isIpv6());
        return new IpRangeSpec(start, end, IpRangeMode.CIDR, trimmed);
    }

    public static IpRangeSpec fromInterfaceAddress(InetAddress localAddress, short prefixLength) {
        IpAddress base = IpAddress.of(localAddress);
        int effectivePrefix = prefixLength;
        if (!base.isIpv6() && (effectivePrefix < 16 || effectivePrefix > 32)) {
            effectivePrefix = 24;
        }
        if (base.isIpv6() && effectivePrefix < 120) {
            effectivePrefix = 120;
        }
        return parseCidr(base.getHostAddress() + "/" + effectivePrefix);
    }
}

