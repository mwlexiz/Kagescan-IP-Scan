package com.pulseip.ui;

import com.pulseip.detection.HostDetector;
import com.pulseip.detection.PingMethod;
import com.pulseip.detection.PingResult;
import com.pulseip.engine.ScanConfig;
import com.pulseip.engine.ScanEngine;
import com.pulseip.export.ExportManager;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.net.ArpCache;
import com.pulseip.net.LocalNetworkInfo;
import com.pulseip.net.NetworkUtils;
import com.pulseip.net.OuiDatabase;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortSpec;
import com.pulseip.ports.PortStatus;
import com.pulseip.ports.TcpPortScanner;
import com.pulseip.range.IpAddress;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;
import com.pulseip.results.ResultsStore;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import com.pulseip.settings.SettingsManager;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SwtUiAndLocalScanTest {

    @Test
    void scansLocalNetworkInterfaceWithNativePingAndMac() {
        Optional<LocalNetworkInfo> localNet = NetworkUtils.detectPrimaryLocalNetwork();
        HostDetector detector = new HostDetector();
        TcpPortScanner portScanner = new TcpPortScanner(16);
        ArpCache arpCache = new ArpCache();
        OuiDatabase ouiDb = new OuiDatabase();
        FetcherRegistry registry = new FetcherRegistry(detector, portScanner, arpCache, ouiDb);
        ScanEngine engine = new ScanEngine(registry, portScanner);

        try {
            String targetIp = localNet.map(LocalNetworkInfo::localIp).orElse("127.0.0.1");
            ScanConfig config = new ScanConfig(
                    8,
                    PingMethod.NATIVE_PING,
                    1000,
                    1,
                    true,
                    PortSpec.parse(PortSpec.DEFAULT_PORTS),
                    300,
                    false,
                    false,
                    registry.getDefaultFetcherIds()
            );

            HostResult res = engine.scanSingleHost(IpAddress.parse(targetIp), config);
            assertNotNull(res);
            assertTrue(res.isAlive(), "Local interface " + targetIp + " must respond to native ping");
            assertNotNull(res.getPingResult());
            System.out.println("Real local scan result: IP=" + res.getIpString()
                    + " Ping=" + res.getValue(FetcherRegistry.ID_PING)
                    + " Hostname=" + res.getValue(FetcherRegistry.ID_HOSTNAME)
                    + " MAC=" + res.getValue(FetcherRegistry.ID_MAC)
                    + " Vendor=" + res.getValue(FetcherRegistry.ID_VENDOR)
                    + " Ports=" + res.getValue(FetcherRegistry.ID_PORTS)
                    + " Info=" + res.getValue(FetcherRegistry.ID_INFO));

            if (localNet.isPresent() && !localNet.get().macAddress().isEmpty()) {
                assertEquals(localNet.get().macAddress(), res.getValue(FetcherRegistry.ID_MAC));
            }
        } finally {
            engine.shutdown();
            portScanner.shutdown();
        }
    }

    @Test
    void initializesAndClosesSwtMainWindowCleanly(@TempDir Path tempDir) {
        SettingsManager settingsManager = new SettingsManager(tempDir.resolve("settings.json"));
        AppSettings settings = settingsManager.load();
        I18n.setLanguage("en");

        HostDetector detector = new HostDetector();
        TcpPortScanner portScanner = new TcpPortScanner(8);
        FetcherRegistry registry = new FetcherRegistry(detector, portScanner, new ArpCache(), new OuiDatabase());
        ScanEngine engine = new ScanEngine(registry, portScanner);
        ResultsStore store = new ResultsStore();
        ExportManager exporter = new ExportManager();

        Display display = new Display();
        try {
            MainWindow window = new MainWindow(display, settings, settingsManager, registry, engine, store, exporter);

            display.timerExec(300, () -> {
                for (org.eclipse.swt.widgets.Shell s : display.getShells()) {
                    if (!s.isDisposed()) {
                        s.close();
                    }
                }
            });
            window.open();
            assertTrue(settingsManager.getSettingsFile().toFile().exists(), "Settings should be persisted on close");

            store.put(new HostResult(
                    IpAddress.parse("192.168.1.1"),
                    HostStatus.ALIVE_WITH_PORTS,
                    PingResult.alive(1, 64, "ICMP"),
                    List.of(new PortScanResult(80, PortStatus.OPEN, "HTTP", 2)),
                    Map.of(FetcherRegistry.ID_IP, "192.168.1.1", FetcherRegistry.ID_PING, "1 ms", FetcherRegistry.ID_HOSTNAME, "router.lan"),
                    System.currentTimeMillis()
            ));
            store.put(new HostResult(
                    IpAddress.parse("192.168.1.10"),
                    HostStatus.ALIVE,
                    PingResult.alive(3, 128, "ICMP"),
                    List.of(),
                    Map.of(FetcherRegistry.ID_IP, "192.168.1.10", FetcherRegistry.ID_PING, "3 ms", FetcherRegistry.ID_HOSTNAME, "desktop.lan"),
                    System.currentTimeMillis()
            ));
            Shell parentShell = new Shell(display);
            ThemeManager tm = new ThemeManager(display);
            try {
                display.timerExec(250, () -> {
                    for (Shell s : display.getShells()) {
                        if (s != parentShell && !s.isDisposed()) {
                            s.close();
                        }
                    }
                });
                new NetworkMapDialog(parentShell, store, registry, tm).open();
            } finally {
                tm.dispose();
                if (!parentShell.isDisposed()) parentShell.dispose();
            }
        } finally {
            engine.shutdown();
            portScanner.shutdown();
            if (!display.isDisposed()) {
                display.dispose();
            }
        }
    }
}

