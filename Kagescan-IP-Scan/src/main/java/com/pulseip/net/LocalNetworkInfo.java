package com.pulseip.net;

import com.pulseip.range.IpRangeSpec;

public record LocalNetworkInfo(
        String interfaceName,
        String displayName,
        String localIp,
        short prefixLength,
        String macAddress,
        boolean ipv6,
        IpRangeSpec subnetRange
) {
    public String toLabel() {
        return displayName + " — " + localIp + "/" + prefixLength
                + " (" + subnetRange.getStart() + " - " + subnetRange.getEnd() + ")";
    }
}

