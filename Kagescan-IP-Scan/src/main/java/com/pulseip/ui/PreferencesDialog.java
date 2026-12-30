package com.pulseip.ui;

import com.pulseip.detection.PingMethod;
import com.pulseip.fetchers.Fetcher;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.ports.PortSpec;
import com.pulseip.results.ResultFilterMode;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import com.pulseip.settings.ThemeMode;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.TabFolder;
import org.eclipse.swt.widgets.TabItem;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

import java.util.ArrayList;
import java.util.List;

public final class PreferencesDialog extends Dialog {

    private final AppSettings settings;
    private final FetcherRegistry registry;
    private final ThemeManager themeManager;
    private boolean saved = false;

    public PreferencesDialog(Shell parent, AppSettings settings, FetcherRegistry registry, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.APPLICATION_MODAL);
        this.settings = settings;
        this.registry = registry;
        this.themeManager = themeManager;
    }

    public boolean open() {
        Shell shell = new Shell(getParent(), getStyle());
        shell.setText(I18n.t("prefs.title"));
        shell.setLayout(new GridLayout(1, false));
        shell.setSize(620, 490);

        TabFolder tabs = new TabFolder(shell, SWT.NONE);
        tabs.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        Composite scanTab = new Composite(tabs, SWT.NONE);
        scanTab.setLayout(new GridLayout(2, false));
        TabItem scanItem = new TabItem(tabs, SWT.NONE);
        scanItem.setText(I18n.t("prefs.tab.scanning"));
        scanItem.setControl(scanTab);

        new Label(scanTab, SWT.NONE).setText("Maximum Scanning Threads:");
        Spinner threadsSpinner = new Spinner(scanTab, SWT.BORDER);
        threadsSpinner.setMinimum(1);
        threadsSpinner.setMaximum(500);
        threadsSpinner.setSelection(settings.threadCount);

        new Label(scanTab, SWT.NONE).setText("Host Detection / Ping Method:");
        Combo pingMethodCombo = new Combo(scanTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        PingMethod[] methods = PingMethod.values();
        for (PingMethod m : methods) {
            pingMethodCombo.add(m.getLabel());
        }
        pingMethodCombo.select(settings.pingMethod.ordinal());
        pingMethodCombo.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        new Label(scanTab, SWT.NONE).setText("Ping Timeout (ms):");
        Spinner pingTimeoutSpinner = new Spinner(scanTab, SWT.BORDER);
        pingTimeoutSpinner.setMinimum(100);
        pingTimeoutSpinner.setMaximum(15000);
        pingTimeoutSpinner.setIncrement(100);
        pingTimeoutSpinner.setSelection(settings.pingTimeoutMs);

        new Label(scanTab, SWT.NONE).setText("Ping Retries:");
        Spinner retriesSpinner = new Spinner(scanTab, SWT.BORDER);
        retriesSpinner.setMinimum(1);
        retriesSpinner.setMaximum(10);
        retriesSpinner.setSelection(settings.pingRetries);

        Button skipBroadcastCheck = new Button(scanTab, SWT.CHECK);
        skipBroadcastCheck.setText("Skip IPv4 network (.0) and broadcast (.255) addresses in ranges");
        skipBroadcastCheck.setSelection(settings.skipBroadcastAddresses);
        skipBroadcastCheck.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        Button scanDeadCheck = new Button(scanTab, SWT.CHECK);
        scanDeadCheck.setText("Continue running fetchers & port scan on non-responding hosts");
        scanDeadCheck.setSelection(settings.scanDeadHosts);
        scanDeadCheck.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        Composite portsTab = new Composite(tabs, SWT.NONE);
        portsTab.setLayout(new GridLayout(2, false));
        TabItem portsItem = new TabItem(tabs, SWT.NONE);
        portsItem.setText(I18n.t("prefs.tab.ports"));
        portsItem.setControl(portsTab);

        Button enablePortsCheck = new Button(portsTab, SWT.CHECK);
        enablePortsCheck.setText("Enable TCP Port Scanning");
        enablePortsCheck.setSelection(settings.portScanEnabled);
        enablePortsCheck.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        new Label(portsTab, SWT.NONE).setText("Ports & Ranges (1-65535):");
        new Label(portsTab, SWT.NONE);

        Text portsText = new Text(portsTab, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
        portsText.setText(settings.portsExpression);
        GridData ptGd = new GridData(SWT.FILL, SWT.FILL, true, false, 2, 1);
        ptGd.heightHint = 70;
        portsText.setLayoutData(ptGd);

        new Label(portsTab, SWT.NONE).setText("Port Connect Timeout (ms):");
        Spinner portTimeoutSpinner = new Spinner(portsTab, SWT.BORDER);
        portTimeoutSpinner.setMinimum(50);
        portTimeoutSpinner.setMaximum(15000);
        portTimeoutSpinner.setIncrement(50);
        portTimeoutSpinner.setSelection(settings.portTimeoutMs);

        new Label(portsTab, SWT.NONE).setText("Large Port Range Warning Threshold:");
        Spinner warnThresholdSpinner = new Spinner(portsTab, SWT.BORDER);
        warnThresholdSpinner.setMinimum(10);
        warnThresholdSpinner.setMaximum(10000);
        warnThresholdSpinner.setIncrement(50);
        warnThresholdSpinner.setSelection(settings.largePortWarningThreshold);

        Button managePresetsBtn = new Button(portsTab, SWT.PUSH);
        managePresetsBtn.setText("Open Full Port Selection & Saved Presets...");
        managePresetsBtn.setLayoutData(new GridData(SWT.LEFT, SWT.CENTER, false, false, 2, 1));
        managePresetsBtn.addListener(SWT.Selection, e -> {
            settings.portsExpression = portsText.getText();
            settings.portScanEnabled = enablePortsCheck.getSelection();
            settings.portTimeoutMs = portTimeoutSpinner.getSelection();
            PortSelectionDialog dlg = new PortSelectionDialog(shell, settings, themeManager);
            if (dlg.open()) {
                portsText.setText(settings.portsExpression);
                enablePortsCheck.setSelection(settings.portScanEnabled);
                portTimeoutSpinner.setSelection(settings.portTimeoutMs);
            }
        });

        Composite fetchersTab = new Composite(tabs, SWT.NONE);
        fetchersTab.setLayout(new GridLayout(2, false));
        TabItem fetchersItem = new TabItem(tabs, SWT.NONE);
        fetchersItem.setText(I18n.t("prefs.tab.fetchers"));
        fetchersItem.setControl(fetchersTab);

        Table fetchersTable = new Table(fetchersTab, SWT.BORDER | SWT.CHECK | SWT.FULL_SELECTION | SWT.SINGLE);
        fetchersTable.setHeaderVisible(true);
        fetchersTable.setLinesVisible(true);
        fetchersTable.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        TableColumn fNameCol = new TableColumn(fetchersTable, SWT.LEFT);
        fNameCol.setText("Fetcher / Column");
        fNameCol.setWidth(240);

        TableColumn fTypeCol = new TableColumn(fetchersTable, SWT.LEFT);
        fTypeCol.setText("Requirement");
        fTypeCol.setWidth(110);

        List<Fetcher> orderedFetchers = new ArrayList<>();
        for (String id : settings.columnOrder) {
            registry.get(id).ifPresent(orderedFetchers::add);
        }
        for (Fetcher f : registry.getAll()) {
            if (!orderedFetchers.contains(f)) {
                orderedFetchers.add(f);
            }
        }
        List<String> enabledFetchers = new ArrayList<>(settings.enabledFetcherIds);

        Runnable populateFetchers = () -> {
            fetchersTable.removeAll();
            for (Fetcher f : orderedFetchers) {
                TableItem it = new TableItem(fetchersTable, SWT.NONE);
                it.setData(f);
                it.setText(0, I18n.t(f.getI18nKey()));
                it.setText(1, f.isRequired() ? "Required" : "Optional");
                it.setChecked(f.isRequired() || enabledFetchers.contains(f.getId()));
            }
        };
        populateFetchers.run();

        fetchersTable.addListener(SWT.Selection, e -> {
            if (e.detail == SWT.CHECK && e.item instanceof TableItem it) {
                Fetcher f = (Fetcher) it.getData();
                if (f.isRequired()) {
                    it.setChecked(true);
                } else if (it.getChecked()) {
                    if (!enabledFetchers.contains(f.getId())) enabledFetchers.add(f.getId());
                } else {
                    enabledFetchers.remove(f.getId());
                }
            }
        });

        Composite fBtns = new Composite(fetchersTab, SWT.NONE);
        fBtns.setLayout(new GridLayout(1, false));
        fBtns.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));

        Button fUp = new Button(fBtns, SWT.PUSH);
        fUp.setText("Move Up");
        fUp.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        fUp.addListener(SWT.Selection, e -> {
            int idx = fetchersTable.getSelectionIndex();
            if (idx > 0) {
                Fetcher f = orderedFetchers.remove(idx);
                orderedFetchers.add(idx - 1, f);
                populateFetchers.run();
                fetchersTable.setSelection(idx - 1);
            }
        });

        Button fDown = new Button(fBtns, SWT.PUSH);
        fDown.setText("Move Down");
        fDown.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        fDown.addListener(SWT.Selection, e -> {
            int idx = fetchersTable.getSelectionIndex();
            if (idx >= 0 && idx < orderedFetchers.size() - 1) {
                Fetcher f = orderedFetchers.remove(idx);
                orderedFetchers.add(idx + 1, f);
                populateFetchers.run();
                fetchersTable.setSelection(idx + 1);
            }
        });

        Composite displayTab = new Composite(tabs, SWT.NONE);
        displayTab.setLayout(new GridLayout(2, false));
        TabItem displayItem = new TabItem(tabs, SWT.NONE);
        displayItem.setText(I18n.t("prefs.tab.display"));
        displayItem.setControl(displayTab);

        new Label(displayTab, SWT.NONE).setText("Default Results Filter:");
        Combo filterCombo = new Combo(displayTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        filterCombo.setItems("All Hosts", "Alive Only", "With Open Ports", "Dead Only");
        filterCombo.select(settings.defaultFilterMode.ordinal());

        new Label(displayTab, SWT.NONE).setText("Language:");
        Combo langCombo = new Combo(displayTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        langCombo.setItems("English (en)", "Italiano (it)");
        langCombo.select("it".equalsIgnoreCase(settings.language) ? 1 : 0);

        new Label(displayTab, SWT.NONE).setText("Theme:");
        Combo themeCombo = new Combo(displayTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        ThemeMode[] themeModes = ThemeMode.values();
        for (ThemeMode tm : themeModes) {
            themeCombo.add(tm.getLabel());
        }
        themeCombo.select(settings.theme.ordinal());

        Label restartHint = new Label(displayTab, SWT.WRAP);
        restartHint.setText("Note: Changing language updates column headers and main labels immediately; menus update fully on next launch.");
        GridData hintGd = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
        hintGd.widthHint = 500;
        restartHint.setLayoutData(hintGd);

        Composite exportTab = new Composite(tabs, SWT.NONE);
        exportTab.setLayout(new GridLayout(2, false));
        TabItem exportItem = new TabItem(tabs, SWT.NONE);
        exportItem.setText(I18n.t("prefs.tab.export"));
        exportItem.setControl(exportTab);

        new Label(exportTab, SWT.NONE).setText("CSV Delimiter:");
        Combo delimCombo = new Combo(exportTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        delimCombo.setItems(", (Comma)", "; (Semicolon)", "\\t (Tab)");
        if (";".equals(settings.csvDelimiter)) delimCombo.select(1);
        else if ("\t".equals(settings.csvDelimiter)) delimCombo.select(2);
        else delimCombo.select(0);

        Button headersCheck = new Button(exportTab, SWT.CHECK);
        headersCheck.setText("Include column headers in CSV and TXT exports");
        headersCheck.setSelection(settings.exportIncludeHeaders);
        headersCheck.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        new Label(exportTab, SWT.NONE).setText("Default Export Format:");
        Combo formatCombo = new Combo(exportTab, SWT.DROP_DOWN | SWT.READ_ONLY);
        formatCombo.setItems("CSV", "TXT");
        formatCombo.select("TXT".equalsIgnoreCase(settings.defaultExportFormat) ? 1 : 0);

        Composite btnBar = new Composite(shell, SWT.NONE);
        btnBar.setLayout(new GridLayout(2, true));
        btnBar.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));

        Button okBtn = new Button(btnBar, SWT.PUSH);
        okBtn.setText("Save");
        okBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        shell.setDefaultButton(okBtn);

        Button cancelBtn = new Button(btnBar, SWT.PUSH);
        cancelBtn.setText("Cancel");
        cancelBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        okBtn.addListener(SWT.Selection, e -> {

            try {
                PortSpec parsedPorts = PortSpec.parse(portsText.getText());
                settings.portsExpression = parsedPorts.getNormalizedExpression();
            } catch (IllegalArgumentException ex) {
                MessageBox box = new MessageBox(shell, SWT.ICON_ERROR | SWT.OK);
                box.setText("Invalid Ports");
                box.setMessage(ex.getMessage());
                box.open();
                tabs.setSelection(1);
                return;
            }

            settings.threadCount = threadsSpinner.getSelection();
            settings.pingMethod = methods[Math.max(0, pingMethodCombo.getSelectionIndex())];
            settings.pingTimeoutMs = pingTimeoutSpinner.getSelection();
            settings.pingRetries = retriesSpinner.getSelection();
            settings.skipBroadcastAddresses = skipBroadcastCheck.getSelection();
            settings.scanDeadHosts = scanDeadCheck.getSelection();

            settings.portScanEnabled = enablePortsCheck.getSelection();
            settings.portTimeoutMs = portTimeoutSpinner.getSelection();
            settings.largePortWarningThreshold = warnThresholdSpinner.getSelection();

            List<String> newOrder = new ArrayList<>();
            List<String> newEnabled = new ArrayList<>();
            for (TableItem it : fetchersTable.getItems()) {
                Fetcher f = (Fetcher) it.getData();
                newOrder.add(f.getId());
                if (f.isRequired() || it.getChecked()) {
                    newEnabled.add(f.getId());
                }
            }
            settings.columnOrder = newOrder;
            settings.enabledFetcherIds = newEnabled;

            settings.defaultFilterMode = ResultFilterMode.values()[Math.max(0, filterCombo.getSelectionIndex())];
            settings.language = langCombo.getSelectionIndex() == 1 ? "it" : "en";
            settings.theme = themeModes[Math.max(0, themeCombo.getSelectionIndex())];

            settings.csvDelimiter = switch (delimCombo.getSelectionIndex()) {
                case 1 -> ";";
                case 2 -> "\t";
                default -> ",";
            };
            settings.exportIncludeHeaders = headersCheck.getSelection();
            settings.defaultExportFormat = formatCombo.getSelectionIndex() == 1 ? "TXT" : "CSV";

            settings.normalize();
            saved = true;
            shell.close();
        });

        cancelBtn.addListener(SWT.Selection, e -> shell.close());

        themeManager.applyTheme(themeManager.getCurrentMode(), shell);
        shell.open();
        Display display = getParent().getDisplay();
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
        return saved;
    }
}

