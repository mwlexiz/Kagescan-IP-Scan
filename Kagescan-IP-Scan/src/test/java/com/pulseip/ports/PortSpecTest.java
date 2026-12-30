package com.pulseip.ports;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PortSpecTest {

    @Test
    void parsesDefaultPortConfiguration() {
        PortSpec spec = PortSpec.parse(PortSpec.DEFAULT_PORTS);
        assertEquals(List.of(21, 22, 23, 25, 80, 443, 445, 3389, 5800, 5900), spec.getPorts());
        assertEquals(10, spec.count());
        assertFalse(spec.isLargeRange(PortSpec.DEFAULT_LARGE_PORT_WARNING_THRESHOLD));
    }

    @Test
    void deduplicatesAndSortsMixedRangesAndIndividualPorts() {
        PortSpec spec = PortSpec.parse("443, 80, 21-23, 22, 80, 8080-8082, 8081");
        assertEquals(List.of(21, 22, 23, 80, 443, 8080, 8081, 8082), spec.getPorts());
        assertEquals("21-23,80,443,8080-8082", spec.getNormalizedExpression());
    }

    @Test
    void warnsOnLargePortRanges() {
        PortSpec spec = PortSpec.parse("1-1024");
        assertEquals(1024, spec.count());
        assertTrue(spec.isLargeRange(100));
    }

    @Test
    void validatesBoundsAndSyntax() {
        assertThrows(IllegalArgumentException.class, () -> PortSpec.parse("0"));
        assertThrows(IllegalArgumentException.class, () -> PortSpec.parse("65536"));
        assertThrows(IllegalArgumentException.class, () -> PortSpec.parse("100-50"));
        assertThrows(IllegalArgumentException.class, () -> PortSpec.parse("80-"));
        assertThrows(IllegalArgumentException.class, () -> PortSpec.parse("abc"));
    }
}

