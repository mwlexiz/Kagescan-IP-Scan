package com.pulseip.range;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IpRangeParserTest {

    @Test
    void parsesSingleIpv4AndIpv6() {
        IpRangeSpec v4 = IpRangeParser.parseSingle("192.168.1.10");
        assertEquals(1, v4.getHostCount());
        assertEquals("192.168.1.10", v4.getStart().getHostAddress());
        assertFalse(v4.isIpv6());

        IpRangeSpec v6 = IpRangeParser.parseSingle("::1");
        assertEquals(1, v6.getHostCount());
        assertTrue(v6.isIpv6());
    }

    @Test
    void parsesCustomIpv4RangeAndStreamsInOrder() {
        IpRangeSpec spec = IpRangeParser.parseRange("192.168.1.1", "192.168.1.254");
        assertEquals(254, spec.getHostCount());
        assertEquals(IpRangeMode.IP_RANGE, spec.getMode());

        List<String> list = new ArrayList<>();
        spec.forEach(ip -> list.add(ip.getHostAddress()));
        assertEquals(254, list.size());
        assertEquals("192.168.1.1", list.getFirst());
        assertEquals("192.168.1.254", list.getLast());
    }

    @Test
    void parsesIpv4CidrSubnet() {
        IpRangeSpec spec = IpRangeParser.parseCidr("192.168.1.0/24");
        assertEquals(254, spec.getHostCount());
        assertEquals("192.168.1.1", spec.getStart().getHostAddress());
        assertEquals("192.168.1.254", spec.getEnd().getHostAddress());
    }

    @Test
    void parsesIpv6CidrAndRange() {
        IpRangeSpec cidr = IpRangeParser.parseCidr("fe80::/125");
        assertEquals(8, cidr.getHostCount());
        assertTrue(cidr.isIpv6());

        IpRangeSpec range = IpRangeParser.parseRange("2001:db8::1", "2001:db8::5");
        assertEquals(5, range.getHostCount());
    }

    @Test
    void rejectsInvalidRangesAndMismatchedVersions() {
        assertThrows(IllegalArgumentException.class, () -> IpRangeParser.parseRange("192.168.1.10", "192.168.1.5"));
        assertThrows(IllegalArgumentException.class, () -> IpRangeParser.parseRange("999.1.1.1", "999.1.1.2"));
        assertThrows(IllegalArgumentException.class, () -> IpRangeParser.parseRange("192.168.1.1", "::1"));
        assertThrows(IllegalArgumentException.class, () -> IpRangeParser.parseCidr("192.168.1.0/33"));
        assertThrows(IllegalArgumentException.class, () -> IpRangeParser.parseCidr("10.0.0.0/8"));
    }

    @Test
    void numericIpOrderingWorksProperly() {
        IpAddress ip2 = IpAddress.parse("192.168.1.2");
        IpAddress ip10 = IpAddress.parse("192.168.1.10");
        assertTrue(ip2.compareTo(ip10) < 0);
    }
}

