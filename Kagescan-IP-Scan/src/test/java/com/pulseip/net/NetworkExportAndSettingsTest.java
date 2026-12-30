package com.pulseip.net;

import com.pulseip.export.ExportManager;
import com.pulseip.export.ScanSessionData;
import com.pulseip.detection.PingResult;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortStatus;
import com.pulseip.range.IpAddress;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.SettingsManager;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class NetworkExportAndSettingsTest {

    @Test
    void ouiDatabaseResolvesKnownVendorsAndPrivateMacs() {
        OuiDatabase db = new OuiDatabase();
        assertTrue(db.size() > 100);
        assertTrue(db.lookupVendor("B8:27:EB:11:22:33").contains("Raspberry Pi"));
        assertTrue(db.lookupVendor("00-50-56-AA-BB-CC").contains("VMware"));
        assertTrue(db.lookupVendor("02:11:22:33:44:55").contains("Locally Administered"));
    }

    @Test
    void detectsLocalNetworkInterfacesAndNormalizesMac() {
        assertEquals("AA:BB:CC:DD:EE:FF", NetworkUtils.normalizeMac("aa-bb-cc-dd-ee-ff"));
        assertEquals("", NetworkUtils.normalizeMac("FF:FF:FF:FF:FF:FF"));
        List<LocalNetworkInfo> nets = NetworkUtils.detectLocalNetworks();
        assertNotNull(nets);
        assertNotNull(NetworkUtils.detectDefaultGateway());
    }

    @Test
    void exportsCsvTxtAndRoundTripsSessionJson(@TempDir Path tempDir) throws Exception {
        HostResult host = new HostResult(
                IpAddress.parse("192.168.1.10"),
                HostStatus.ALIVE_WITH_PORTS,
                PingResult.alive(2, 64, "ICMP"),
                List.of(new PortScanResult(80, PortStatus.OPEN, "HTTP", 3)),
                Map.of(
                        FetcherRegistry.ID_IP, "192.168.1.10",
                        FetcherRegistry.ID_PING, "2 ms",
                        FetcherRegistry.ID_HOSTNAME, "router.local",
                        FetcherRegistry.ID_PORTS, "80",
                        FetcherRegistry.ID_MAC, "B8:27:EB:00:00:01",
                        FetcherRegistry.ID_VENDOR, "Raspberry Pi Foundation"
                ),
                System.currentTimeMillis()
        );

        ExportManager exporter = new ExportManager();
        List<String> cols = List.of(
                FetcherRegistry.ID_IP, FetcherRegistry.ID_PING,
                FetcherRegistry.ID_HOSTNAME, FetcherRegistry.ID_PORTS,
                FetcherRegistry.ID_MAC, FetcherRegistry.ID_VENDOR
        );
        Map<String, String> labels = Map.of(
                FetcherRegistry.ID_IP, "IP Address",
                FetcherRegistry.ID_PING, "Ping",
                FetcherRegistry.ID_HOSTNAME, "Hostname",
                FetcherRegistry.ID_PORTS, "Ports",
                FetcherRegistry.ID_MAC, "MAC Address",
                FetcherRegistry.ID_VENDOR, "MAC Vendor"
        );

        Path csv = tempDir.resolve("out.csv");
        exporter.exportCsv(csv, List.of(host), cols, labels, ",", true);
        String csvContent = Files.readString(csv);
        assertTrue(csvContent.contains("IP Address,Ping,Hostname,Ports"));
        assertTrue(csvContent.contains("192.168.1.10,2 ms,router.local,80,B8:27:EB:00:00:01,Raspberry Pi Foundation"));

        Path txt = tempDir.resolve("out.txt");
        exporter.exportTxt(txt, List.of(host), cols, labels, "192.168.1.0/24", true);
        String txtContent = Files.readString(txt);
        assertTrue(txtContent.contains("Kagescan IP Scan"));
        assertTrue(txtContent.contains("192.168.1.10"));
        assertTrue(txtContent.contains("router.local"));

        Path sessionFile = tempDir.resolve("session.pulsescan.json");
        ScanSessionData saved = ScanSessionData.fromResults("192.168.1.0/24", "192.168.1.1", "192.168.1.254", "80,443", List.of(host));
        exporter.saveSession(sessionFile, saved);

        ScanSessionData loaded = exporter.loadSession(sessionFile);
        List<HostResult> restored = loaded.toHostResults();
        assertEquals(1, restored.size());
        assertEquals("192.168.1.10", restored.getFirst().getIpString());
        assertEquals(HostStatus.ALIVE_WITH_PORTS, restored.getFirst().getStatus());
        assertEquals(1, restored.getFirst().getOpenPorts().size());
        assertEquals(80, restored.getFirst().getOpenPorts().getFirst().port());
    }

    @Test
    void persistsSettingsBetweenLaunches(@TempDir Path tempDir) throws Exception {
        Path file = tempDir.resolve("settings.json");
        SettingsManager mgr = new SettingsManager(file);
        AppSettings s = mgr.load();
        s.threadCount = 128;
        s.portsExpression = "22,80,443";
        s.language = "it";
        mgr.save(s);

        AppSettings reloaded = mgr.load();
        assertEquals(128, reloaded.threadCount);
        assertEquals("22,80,443", reloaded.portsExpression);
        assertEquals("it", reloaded.language);
    }
}

