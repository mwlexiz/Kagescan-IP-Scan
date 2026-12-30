package com.pulseip;

import com.pulseip.detection.HostDetector;
import com.pulseip.engine.ScanEngine;
import com.pulseip.export.ExportManager;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.net.ArpCache;
import com.pulseip.net.OuiDatabase;
import com.pulseip.ports.TcpPortScanner;
import com.pulseip.results.ResultsStore;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import com.pulseip.settings.SettingsManager;
import com.pulseip.ui.MainWindow;
import org.eclipse.swt.widgets.Display;

public final class PulseIpScannerApp {

    public static void main(String[] args) {
        SettingsManager settingsManager = new SettingsManager();
        AppSettings settings = settingsManager.load();
        I18n.setLanguage(settings.language);

        HostDetector hostDetector = new HostDetector();
        TcpPortScanner portScanner = new TcpPortScanner(64);
        ArpCache arpCache = new ArpCache();
        OuiDatabase ouiDatabase = new OuiDatabase();
        FetcherRegistry fetcherRegistry = new FetcherRegistry(hostDetector, portScanner, arpCache, ouiDatabase);
        ScanEngine scanEngine = new ScanEngine(fetcherRegistry, portScanner);
        ResultsStore resultsStore = new ResultsStore();
        ExportManager exportManager = new ExportManager();

        Display.setAppName("Kagescan IP Scan");
        Display.setAppVersion("1.0.0");
        Display display = new Display();

        try {
            MainWindow mainWindow = new MainWindow(
                    display,
                    settings,
                    settingsManager,
                    fetcherRegistry,
                    scanEngine,
                    resultsStore,
                    exportManager
            );
            mainWindow.open();
        } finally {
            scanEngine.shutdown();
            portScanner.shutdown();
            if (!display.isDisposed()) {
                display.dispose();
            }
        }
    }
}

