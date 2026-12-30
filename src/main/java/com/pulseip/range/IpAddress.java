package com.pulseip.range;

import java.math.BigInteger;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.Objects;

public final class IpAddress implements Comparable<IpAddress> {

    private final InetAddress inetAddress;
    private final byte[] rawBytes;
    private final BigInteger numericValue;
    private final boolean ipv6;

    private IpAddress(InetAddress inetAddress) {
        this.inetAddress = Objects.requireNonNull(inetAddress, "inetAddress");
        this.rawBytes = inetAddress.getAddress();
        this.numericValue = new BigInteger(1, this.rawBytes);
        this.ipv6 = inetAddress instanceof Inet6Address;
    }

    public static IpAddress of(InetAddress address) {
        return new IpAddress(address);
    }

    public static IpAddress parse(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("IP address cannot be empty.");
        }
        String trimmed = text.trim();

        if (!isLiteralIp(trimmed)) {
            throw new IllegalArgumentException("Invalid IP address format: '" + trimmed + "'");
        }
        try {
            return new IpAddress(InetAddress.getByName(trimmed));
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("Invalid IP address: '" + trimmed + "'", e);
        }
    }

    public static IpAddress fromBigInteger(BigInteger value, boolean ipv6) {
        if (value.signum() < 0) {
            throw new IllegalArgumentException("IP numeric value cannot be negative.");
        }
        int length = ipv6 ? 16 : 4;
        BigInteger max = BigInteger.ONE.shiftLeft(length * 8).subtract(BigInteger.ONE);
        if (value.compareTo(max) > 0) {
            throw new IllegalArgumentException("IP numeric value exceeds " + (ipv6 ? "IPv6" : "IPv4") + " range.");
        }
        byte[] raw = value.toByteArray();
        byte[] padded = new byte[length];
        if (raw.length <= length) {
            System.arraycopy(raw, 0, padded, length - raw.length, raw.length);
        } else {

            System.arraycopy(raw, raw.length - length, padded, 0, length);
        }
        try {
            return new IpAddress(InetAddress.getByAddress(padded));
        } catch (UnknownHostException e) {
            throw new IllegalStateException("Failed to construct InetAddress from bytes", e);
        }
    }

    public static boolean isLiteralIp(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        String s = text.trim();
        if (s.contains(":")) {

            int pct = s.indexOf('%');
            String addrPart = pct >= 0 ? s.substring(0, pct) : s;
            if (addrPart.isEmpty()) {
                return false;
            }
            for (int i = 0; i < addrPart.length(); i++) {
                char c = addrPart.charAt(i);
                boolean ok = (c >= '0' && c <= '9')
                        || (c >= 'a' && c <= 'f')
                        || (c >= 'A' && c <= 'F')
                        || c == ':' || c == '.';
                if (!ok) {
                    return false;
                }
            }
            return true;
        }

        String[] parts = s.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                char c = part.charAt(i);
                if (c < '0' || c > '9') {
                    return false;
                }
            }
            int v = Integer.parseInt(part);
            if (v < 0 || v > 255) {
                return false;
            }
        }
        return true;
    }

    public InetAddress toInetAddress() {
        return inetAddress;
    }

    public byte[] getRawBytes() {
        return Arrays.copyOf(rawBytes, rawBytes.length);
    }

    public BigInteger toBigInteger() {
        return numericValue;
    }

    public boolean isIpv6() {
        return ipv6;
    }

    public boolean isIpv4() {
        return inetAddress instanceof Inet4Address;
    }

    public String getHostAddress() {
        String addr = inetAddress.getHostAddress();

        int pct = addr.indexOf('%');
        return pct >= 0 ? addr.substring(0, pct) : addr;
    }

    public boolean isBroadcastOrNetworkIpv4() {
        if (!isIpv4()) {
            return false;
        }
        int lastOctet = rawBytes[3] & 0xFF;
        return lastOctet == 0 || lastOctet == 255;
    }

    @Override
    public int compareTo(IpAddress other) {
        if (this.ipv6 != other.ipv6) {
            return this.ipv6 ? 1 : -1;
        }
        return this.numericValue.compareTo(other.numericValue);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IpAddress that)) return false;
        return Arrays.equals(this.rawBytes, that.rawBytes);
    }

    @Override
    public int hashCode() {
        return Arrays.hashCode(rawBytes);
    }

    @Override
    public String toString() {
        return getHostAddress();
    }
}

