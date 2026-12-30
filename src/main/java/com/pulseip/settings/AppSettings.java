package com.pulseip.settings;

import com.pulseip.detection.PingMethod;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.ports.PortSpec;
import com.pulseip.results.ResultFilterMode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class AppSettings {

    public int threadCount = 64;
    public PingMethod pingMethod = PingMethod.ICMP_AND_TCP;
    public int pingTimeoutMs = 1000;
    public int pingRetries = 1;
    public boolean scanDeadHosts = false;
    public boolean skipBroadcastAddresses = true;

    public boolean portScanEnabled = true;
    public String portsExpression = PortSpec.DEFAULT_PORTS;
    public int portTimeoutMs = 500;
    public int largePortWarningThreshold = PortSpec.DEFAULT_LARGE_PORT_WARNING_THRESHOLD;
    public List<PortPreset> savedPortPresets = new ArrayList<>();

    public List<String> enabledFetcherIds = new ArrayList<>();
    public List<String> columnOrder = new ArrayList<>();
    public Map<String, Integer> columnWidths = new LinkedHashMap<>();

    public ResultFilterMode defaultFilterMode = ResultFilterMode.ALL;
    public String language = "en";
    public ThemeMode theme = ThemeMode.LIGHT;

    public String csvDelimiter = ",";
    public boolean exportIncludeHeaders = true;
    public String defaultExportFormat = "CSV";

    public String lastStartIp = "";
    public String lastEndIp = "";
    public String lastCidrOrHost = "";
    public int windowWidth = 1180;
    public int windowHeight = 720;

    public static AppSettings createDefaults() {
        AppSettings s = new AppSettings();
        s.enabledFetcherIds = new ArrayList<>(List.of(
                FetcherRegistry.ID_IP,
                FetcherRegistry.ID_PING,
                FetcherRegistry.ID_HOSTNAME,
                FetcherRegistry.ID_PORTS,
                FetcherRegistry.ID_MAC,
                FetcherRegistry.ID_VENDOR,
                FetcherRegistry.ID_DNS,
                FetcherRegistry.ID_NETBIOS,
                FetcherRegistry.ID_INFO
        ));
        s.columnOrder = new ArrayList<>(s.enabledFetcherIds);

        s.savedPortPresets = new ArrayList<>(List.of(
                new PortPreset("Default (Classic)", PortSpec.DEFAULT_PORTS),
                new PortPreset("Web Servers", "80,443,8000,8080,8443,8888"),
                new PortPreset("Remote Admin", "22,23,3389,5800,5900,5985-5986"),
                new PortPreset("Windows / SMB / AD", "53,88,135,137-139,389,445,636,3389"),
                new PortPreset("Databases", "1433,1521,3306,5432,6379,27017"),
                new PortPreset("Common Top 25", "21-23,25,53,80,110,111,135,139,143,443,445,993,995,1433,1723,3306,3389,5432,5900,8080,8443")
        ));
        return s;
    }

    public void normalize() {
        if (threadCount < 1) threadCount = 1;
        if (threadCount > 500) threadCount = 500;
        if (pingMethod == null) pingMethod = PingMethod.ICMP_AND_TCP;
        if (pingTimeoutMs < 100) pingTimeoutMs = 100;
        if (pingTimeoutMs > 15000) pingTimeoutMs = 15000;
        if (pingRetries < 1) pingRetries = 1;
        if (pingRetries > 10) pingRetries = 10;
        if (portTimeoutMs < 50) portTimeoutMs = 50;
        if (portTimeoutMs > 15000) portTimeoutMs = 15000;
        if (largePortWarningThreshold < 10) largePortWarningThreshold = 10;
        if (portsExpression == null) portsExpression = PortSpec.DEFAULT_PORTS;
        if (enabledFetcherIds == null || enabledFetcherIds.isEmpty()) {
            enabledFetcherIds = new ArrayList<>(createDefaults().enabledFetcherIds);
        }
        if (!enabledFetcherIds.contains(FetcherRegistry.ID_IP)) {
            enabledFetcherIds.addFirst(FetcherRegistry.ID_IP);
        }
        if (!enabledFetcherIds.contains(FetcherRegistry.ID_PING)) {
            enabledFetcherIds.add(1, FetcherRegistry.ID_PING);
        }
        if (columnOrder == null || columnOrder.isEmpty()) {
            columnOrder = new ArrayList<>(enabledFetcherIds);
        }
        if (columnWidths == null) {
            columnWidths = new LinkedHashMap<>();
        }
        if (savedPortPresets == null || savedPortPresets.isEmpty()) {
            savedPortPresets = new ArrayList<>(createDefaults().savedPortPresets);
        }
        if (defaultFilterMode == null) defaultFilterMode = ResultFilterMode.ALL;
        if (language == null || (!language.equals("en") && !language.equals("it"))) language = "en";
        if (theme == null) theme = ThemeMode.LIGHT;
        if (csvDelimiter == null || csvDelimiter.isEmpty()) csvDelimiter = ",";
        if (defaultExportFormat == null || defaultExportFormat.isBlank()) defaultExportFormat = "CSV";
        if (windowWidth < 760) windowWidth = 1180;
        if (windowHeight < 480) windowHeight = 720;
    }
}

