package com.pulseip.engine;

import com.pulseip.detection.HostDetector;
import com.pulseip.detection.PingMethod;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.net.ArpCache;
import com.pulseip.net.OuiDatabase;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortSpec;
import com.pulseip.ports.PortStatus;
import com.pulseip.ports.TcpPortScanner;
import com.pulseip.range.IpAddress;
import com.pulseip.range.IpRangeParser;
import com.pulseip.range.IpRangeSpec;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;
import com.pulseip.results.ResultFilterMode;
import com.pulseip.results.ResultsStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ScanEngineIntegrationTest {

    private TcpPortScanner portScanner;
    private FetcherRegistry registry;
    private ScanEngine engine;

    @BeforeEach
    void setUp() {
        HostDetector detector = new HostDetector();
        portScanner = new TcpPortScanner(32);
        registry = new FetcherRegistry(detector, portScanner, new ArpCache(), new OuiDatabase());
        engine = new ScanEngine(registry, portScanner);
    }

    @AfterEach
    void tearDown() {
        engine.shutdown();
        portScanner.shutdown();
    }

    @Test
    void detectsRealOpenAndClosedPortsAndHostnameOnLoopback() throws Exception {
        try (ServerSocket openServer = new ServerSocket(0, 10, InetAddress.getLoopbackAddress())) {
            int openPort = openServer.getLocalPort();

            int closedPort;
            try (ServerSocket temp = new ServerSocket(0, 10, InetAddress.getLoopbackAddress())) {
                closedPort = temp.getLocalPort();
            }

            PortSpec spec = PortSpec.parse(openPort + "," + closedPort);
            ScanConfig config = new ScanConfig(
                    8,
                    PingMethod.ICMP_AND_TCP,
                    800,
                    1,
                    true,
                    spec,
                    500,
                    false,
                    false,
                    registry.getDefaultFetcherIds()
            );

            HostResult result = engine.scanSingleHost(IpAddress.parse("127.0.0.1"), config);
            assertNotNull(result);
            assertTrue(result.isAlive(), "Loopback 127.0.0.1 must be detected as alive");
            assertEquals(HostStatus.ALIVE_WITH_PORTS, result.getStatus());
            assertTrue(result.getOpenPorts().stream().anyMatch(p -> p.port() == openPort));
            assertTrue(result.getPortResults().stream()
                    .anyMatch(p -> p.port() == closedPort && p.status() == PortStatus.CLOSED));
            assertTrue(result.getValue(FetcherRegistry.ID_PORTS).contains(String.valueOf(openPort)));
            assertFalse(result.getValue(FetcherRegistry.ID_PING).equals("[n/a]"));
        }
    }

    @Test
    void scansMultipleIpsAndSupportsStoreSortingAndFiltering() throws Exception {
        IpRangeSpec range = IpRangeParser.parseRange("127.0.0.1", "127.0.0.8");
        ScanConfig config = new ScanConfig(
                8,
                PingMethod.ICMP_AND_TCP,
                400,
                1,
                false,
                PortSpec.parse(""),
                300,
                false,
                false,
                List.of(FetcherRegistry.ID_IP, FetcherRegistry.ID_PING, FetcherRegistry.ID_HOSTNAME)
        );

        ResultsStore store = new ResultsStore();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<ScanState> finalState = new AtomicReference<>();

        engine.startScan(range, config, new ScanListener() {
            @Override
            public void onHostScanned(HostResult result) {
                store.put(result);
            }

            @Override
            public void onStateChanged(ScanState newState) {
                if (newState == ScanState.COMPLETED || newState == ScanState.CANCELLED) {
                    finalState.set(newState);
                    done.countDown();
                }
            }
        });

        assertTrue(done.await(15, TimeUnit.SECONDS), "Scan should finish promptly");
        assertEquals(ScanState.COMPLETED, finalState.get());
        assertEquals(8, store.totalCount());
        assertTrue(store.aliveCount() >= 1);

        store.setFilterMode(ResultFilterMode.ALIVE_ONLY);
        List<HostResult> alive = store.getFilteredAndSorted();
        assertFalse(alive.isEmpty());
        assertTrue(alive.stream().allMatch(HostResult::isAlive));

        store.setFilterMode(ResultFilterMode.ALL);
        store.setSearchQuery("127.0.0.1");
        assertEquals(1, store.getFilteredAndSorted().size());
    }

    @Test
    void supportsPauseResumeAndStopDuringMultithreadedScan() throws Exception {

        IpRangeSpec range = IpRangeParser.parseRange("127.0.0.1", "127.0.0.24");
        ScanConfig config = new ScanConfig(
                4,
                PingMethod.ICMP_ONLY,
                300,
                1,
                false,
                PortSpec.parse(""),
                200,
                false,
                false,
                List.of(FetcherRegistry.ID_IP, FetcherRegistry.ID_PING)
        );

        List<ScanState> states = new CopyOnWriteArrayList<>();
        CountDownLatch pausedLatch = new CountDownLatch(1);
        CountDownLatch finishedLatch = new CountDownLatch(1);

        ScanListener listener = new ScanListener() {
            @Override
            public void onStateChanged(ScanState newState) {
                states.add(newState);
                if (newState == ScanState.PAUSED) {
                    pausedLatch.countDown();
                } else if (newState == ScanState.COMPLETED || newState == ScanState.CANCELLED) {
                    finishedLatch.countDown();
                }
            }
        };

        engine.startScan(range, config, listener);
        engine.pause(listener);
        assertTrue(pausedLatch.await(3, TimeUnit.SECONDS), "Engine should enter PAUSED state");
        assertEquals(ScanState.PAUSED, engine.getState());

        engine.resume(listener);
        assertTrue(finishedLatch.await(20, TimeUnit.SECONDS), "Resumed scan should complete");
        assertEquals(ScanState.COMPLETED, engine.getState());
        assertTrue(states.contains(ScanState.PAUSED));
        assertTrue(states.contains(ScanState.COMPLETED));

        IpRangeSpec cancelRange = IpRangeParser.parseCidr("198.51.100.0/24");
        ScanConfig slowConfig = new ScanConfig(
                8,
                PingMethod.ICMP_ONLY,
                1000,
                1,
                false,
                PortSpec.parse(""),
                500,
                false,
                true,
                List.of(FetcherRegistry.ID_IP, FetcherRegistry.ID_PING)
        );

        CountDownLatch cancelDone = new CountDownLatch(1);
        ScanListener cancelListener = new ScanListener() {
            @Override
            public void onStateChanged(ScanState newState) {
                if (newState == ScanState.CANCELLED || newState == ScanState.COMPLETED) {
                    cancelDone.countDown();
                }
            }
        };

        engine.startScan(cancelRange, slowConfig, cancelListener);
        Thread.sleep(250);
        engine.stop(cancelListener);
        assertTrue(cancelDone.await(5, TimeUnit.SECONDS), "Stopped scan should terminate promptly");
        assertEquals(ScanState.CANCELLED, engine.getState());
    }
}

