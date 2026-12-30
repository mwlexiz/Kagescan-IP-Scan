package com.pulseip.range;

import java.math.BigInteger;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;

public final class IpRangeSpec implements Iterable<IpAddress> {

    public static final long MAX_SAFE_SCAN_HOSTS = 1_048_576L;

    private final IpAddress start;
    private final IpAddress end;
    private final IpRangeMode mode;
    private final String displayDescription;
    private final BigInteger totalCount;

    public IpRangeSpec(IpAddress start, IpAddress end, IpRangeMode mode, String displayDescription) {
        this.start = Objects.requireNonNull(start, "start");
        this.end = Objects.requireNonNull(end, "end");
        this.mode = Objects.requireNonNull(mode, "mode");
        if (start.isIpv6() != end.isIpv6()) {
            throw new IllegalArgumentException("Start IP and End IP must use the same IP version (both IPv4 or both IPv6).");
        }
        if (start.compareTo(end) > 0) {
            throw new IllegalArgumentException("Start IP (" + start + ") must be less than or equal to End IP (" + end + ").");
        }
        this.totalCount = end.toBigInteger().subtract(start.toBigInteger()).add(BigInteger.ONE);
        if (this.totalCount.compareTo(BigInteger.valueOf(MAX_SAFE_SCAN_HOSTS)) > 0) {
            throw new IllegalArgumentException(
                    "IP range is too large (" + totalCount + " hosts). Maximum supported range is "
                            + MAX_SAFE_SCAN_HOSTS + " hosts.");
        }
        this.displayDescription = displayDescription != null ? displayDescription : (start + " - " + end);
    }

    public IpAddress getStart() {
        return start;
    }

    public IpAddress getEnd() {
        return end;
    }

    public IpRangeMode getMode() {
        return mode;
    }

    public String getDisplayDescription() {
        return displayDescription;
    }

    public long getHostCount() {
        return totalCount.longValueExact();
    }

    public boolean isIpv6() {
        return start.isIpv6();
    }

    @Override
    public Iterator<IpAddress> iterator() {
        return new Iterator<>() {
            private BigInteger current = start.toBigInteger();
            private final BigInteger last = end.toBigInteger();
            private final boolean ipv6 = start.isIpv6();

            @Override
            public boolean hasNext() {
                return current.compareTo(last) <= 0;
            }

            @Override
            public IpAddress next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                IpAddress addr = IpAddress.fromBigInteger(current, ipv6);
                current = current.add(BigInteger.ONE);
                return addr;
            }
        };
    }

    @Override
    public String toString() {
        return displayDescription + " (" + getHostCount() + " hosts)";
    }
}

