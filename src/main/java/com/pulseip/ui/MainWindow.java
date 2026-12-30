package com.pulseip.ui;

import com.pulseip.engine.ScanConfig;
import com.pulseip.engine.ScanEngine;
import com.pulseip.engine.ScanListener;
import com.pulseip.engine.ScanProgress;
import com.pulseip.engine.ScanState;
import com.pulseip.export.ExportFormat;
import com.pulseip.export.ExportManager;
import com.pulseip.export.ScanSessionData;
import com.pulseip.fetchers.Fetcher;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.net.LocalNetworkInfo;
import com.pulseip.net.NetworkUtils;
import com.pulseip.ports.PortScanResult;
import com.pulseip.ports.PortSpec;
import com.pulseip.range.IpRangeMode;
import com.pulseip.range.IpRangeParser;
import com.pulseip.range.IpRangeSpec;
import com.pulseip.results.HostResult;
import com.pulseip.results.HostStatus;
import com.pulseip.results.ResultFilterMode;
import com.pulseip.results.ResultsStore;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import com.pulseip.settings.SettingsManager;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.ProgressBar;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;
import org.eclipse.swt.widgets.Text;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MainWindow implements ScanListener {

    private static final RGB PRIMARY_NORM = new RGB(24, 24, 27);
    private static final RGB PRIMARY_HOVER = new RGB(45, 45, 50);
    private static final RGB PRIMARY_PRESS = new RGB(9, 9, 11);
    private static final RGB PRIMARY_BORDER = new RGB(24, 24, 27);

    private static final RGB STOP_NORM = new RGB(63, 63, 70);
    private static final RGB STOP_HOVER = new RGB(82, 82, 91);
    private static final RGB STOP_PRESS = new RGB(39, 39, 42);
    private static final RGB STOP_BORDER = new RGB(39, 39, 42);

    private static final RGB PAUSE_NORM = new RGB(82, 82, 91);
    private static final RGB PAUSE_HOVER = new RGB(113, 113, 122);
    private static final RGB PAUSE_PRESS = new RGB(63, 63, 70);
    private static final RGB PAUSE_BORDER = new RGB(63, 63, 70);

    private static final RGB LIGHT_BTN_NORM = new RGB(244, 244, 245);
    private static final RGB LIGHT_BTN_HOVER = new RGB(255, 255, 255);
    private static final RGB LIGHT_BTN_PRESS = new RGB(212, 212, 216);
    private static final RGB LIGHT_BTN_BORDER = new RGB(212, 212, 216);

    private static final RGB WHITE_RGB = new RGB(255, 255, 255);
    private static final RGB BLACK_RGB = new RGB(17, 17, 19);

    private final Display display;
    private final Shell shell;
    private final AppSettings settings;
    private final SettingsManager settingsManager;
    private final FetcherRegistry fetcherRegistry;
    private final ScanEngine scanEngine;
    private final ResultsStore resultsStore;
    private final ExportManager exportManager;
    private final AppIcons icons;
    private final ThemeManager themeManager;

    private final Font titleFont;
    private final Font boldFont;
    private final Font smallFont;

    private PillBadge pillTotalBadge;
    private PillBadge pillAliveBadge;
    private PillBadge pillPortsBadge;
    private ModernButton networkMapBtn;

    private Text startIpText;
    private Text endIpText;
    private Label toLabel;
    private Combo rangeModeCombo;
    private Text hostCidrText;
    private Button resolveBtn;
    private Button detectNetBtn;
    private ModernButton startStopBtn;
    private ModernButton pauseResumeBtn;

    private Text portsText;
    private Button enablePortsCheck;
    private Button selectPortsBtn;
    private Button fetchersBtn;
    private Button prefsBtn;

    private Combo filterCombo;
    private Text searchText;

    private Table resultsTable;
    private final List<String> activeColumnIds = new ArrayList<>();
    private List<HostResult> visibleRows = List.of();

    private Label statusStateLabel;
    private Label statusSummaryLabel;
    private ProgressBar progressBar;

    private MenuItem miStart;
    private MenuItem miPause;
    private MenuItem miStop;

    private final ConcurrentLinkedQueue<HostResult> pendingResults = new ConcurrentLinkedQueue<>();
    private final AtomicBoolean flushScheduled = new AtomicBoolean(false);
    private volatile String currentRangeDescription = "";

    private final ExecutorService actionExecutor = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "kagescan-ui-action");
        t.setDaemon(true);
        return t;
    });

    public MainWindow(
            Display display,
            AppSettings settings,
            SettingsManager settingsManager,
            FetcherRegistry fetcherRegistry,
            ScanEngine scanEngine,
            ResultsStore resultsStore,
            ExportManager exportManager
    ) {
        this.display = display;
        this.settings = settings;
        this.settingsManager = settingsManager;
        this.fetcherRegistry = fetcherRegistry;
        this.scanEngine = scanEngine;
        this.resultsStore = resultsStore;
        this.exportManager = exportManager;

        this.icons = new AppIcons(display);
        this.themeManager = new ThemeManager(display);

        FontData baseFd = display.getSystemFont().getFontData()[0];
        this.titleFont = new Font(display, new FontData(baseFd.getName(), baseFd.getHeight() + 4, SWT.BOLD));
        this.boldFont = new Font(display, new FontData(baseFd.getName(), baseFd.getHeight(), SWT.BOLD));
        this.smallFont = new Font(display, new FontData(baseFd.getName(), Math.max(8, baseFd.getHeight() - 1), SWT.NORMAL));

        this.shell = new Shell(display, SWT.SHELL_TRIM);
        this.shell.setText(I18n.t("app.title"));
        this.shell.setImages(new Image[]{icons.appIcon16, icons.appIcon32, icons.appIcon64});
        this.shell.setSize(settings.windowWidth, settings.windowHeight);
        this.shell.setMinimumSize(940, 560);
        this.shell.setLayout(createMainLayout());

        buildMenuBar();
        buildHeaderBanner();
        buildTopControlCard();
        buildFilterStrip();
        buildResultsTable();
        buildStatusBar();

        initializeDefaultRange();
        applySettingsToUi();
        bindLifecycle();
    }

    private static GridLayout createMainLayout() {
        GridLayout layout = new GridLayout(1, false);
        layout.marginWidth = 0;
        layout.marginHeight = 0;
        layout.verticalSpacing = 0;
        return layout;
    }

    public void open() {
        shell.open();
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
    }

    private void buildMenuBar() {
        Menu bar = new Menu(shell, SWT.BAR);
        shell.setMenuBar(bar);

        MenuItem scanHeader = new MenuItem(bar, SWT.CASCADE);
        scanHeader.setText(I18n.t("menu.scan"));
        Menu scanMenu = new Menu(shell, SWT.DROP_DOWN);
        scanHeader.setMenu(scanMenu);

        miStart = addMenuItem(scanMenu, I18n.t("menu.scan.start"), SWT.MOD1 | SWT.CR, e -> startScan());
        miPause = addMenuItem(scanMenu, I18n.t("menu.scan.pause"), SWT.MOD1 | 'P', e -> togglePauseResume());
        miPause.setEnabled(false);
        miStop = addMenuItem(scanMenu, I18n.t("menu.scan.stop"), SWT.ESC, e -> stopScan());
        miStop.setEnabled(false);

        new MenuItem(scanMenu, SWT.SEPARATOR);
        addMenuItem(scanMenu, I18n.t("menu.scan.rescan"), 0, e -> rescanSelectedHosts(false));
        new MenuItem(scanMenu, SWT.SEPARATOR);
        addMenuItem(scanMenu, I18n.t("menu.scan.load"), SWT.MOD1 | 'O', e -> openSavedSession());
        addMenuItem(scanMenu, I18n.t("menu.scan.save"), SWT.MOD1 | 'S', e -> saveSession());
        new MenuItem(scanMenu, SWT.SEPARATOR);
        addMenuItem(scanMenu, I18n.t("menu.scan.exportAll"), 0, e -> exportResults(false));
        addMenuItem(scanMenu, I18n.t("menu.scan.exportSelected"), 0, e -> exportResults(true));
        new MenuItem(scanMenu, SWT.SEPARATOR);
        addMenuItem(scanMenu, I18n.t("menu.scan.quit"), SWT.MOD1 | 'Q', e -> shell.close());

        MenuItem gotoHeader = new MenuItem(bar, SWT.CASCADE);
        gotoHeader.setText(I18n.t("menu.goto"));
        Menu gotoMenu = new Menu(shell, SWT.DROP_DOWN);
        gotoHeader.setMenu(gotoMenu);

        addMenuItem(gotoMenu, I18n.t("menu.goto.nextAlive"), SWT.MOD1 | 'H', e -> jumpToNext(HostStatus.ALIVE));
        addMenuItem(gotoMenu, I18n.t("menu.goto.nextOpenPort"), SWT.MOD1 | 'J', e -> jumpToNext(HostStatus.ALIVE_WITH_PORTS));
        addMenuItem(gotoMenu, I18n.t("menu.goto.nextDead"), SWT.MOD1 | 'K', e -> jumpToNext(HostStatus.DEAD));
        new MenuItem(gotoMenu, SWT.SEPARATOR);
        addMenuItem(gotoMenu, I18n.t("menu.goto.find"), SWT.MOD1 | 'F', e -> openFindDialog());

        MenuItem cmdHeader = new MenuItem(bar, SWT.CASCADE);
        cmdHeader.setText(I18n.t("menu.commands"));
        Menu cmdMenu = new Menu(shell, SWT.DROP_DOWN);
        cmdHeader.setMenu(cmdMenu);

        addMenuItem(cmdMenu, I18n.t("menu.commands.details"), 0, e -> openSelectedHostDetails());
        new MenuItem(cmdMenu, SWT.SEPARATOR);
        addMenuItem(cmdMenu, I18n.t("menu.commands.openHttp"), 0, e -> openSelectedInBrowser(false));
        addMenuItem(cmdMenu, I18n.t("menu.commands.openHttps"), 0, e -> openSelectedInBrowser(true));
        new MenuItem(cmdMenu, SWT.SEPARATOR);
        addMenuItem(cmdMenu, I18n.t("menu.commands.copyIp"), SWT.MOD1 | 'C', e -> copySelectedIps());
        addMenuItem(cmdMenu, I18n.t("menu.commands.copyHostname"), 0, e -> copySelectedField(FetcherRegistry.ID_HOSTNAME));
        addMenuItem(cmdMenu, I18n.t("menu.commands.copyMac"), 0, e -> copySelectedField(FetcherRegistry.ID_MAC));
        addMenuItem(cmdMenu, I18n.t("menu.commands.copyAll"), 0, e -> copySelectedCompleteInfo());
        new MenuItem(cmdMenu, SWT.SEPARATOR);
        addMenuItem(cmdMenu, I18n.t("menu.commands.scanHost"), 0, e -> rescanSelectedHosts(false));
        addMenuItem(cmdMenu, I18n.t("menu.commands.scanPorts"), 0, e -> rescanSelectedHosts(true));

        MenuItem toolsHeader = new MenuItem(bar, SWT.CASCADE);
        toolsHeader.setText(I18n.t("menu.tools"));
        Menu toolsMenu = new Menu(shell, SWT.DROP_DOWN);
        toolsHeader.setMenu(toolsMenu);

        addMenuItem(toolsMenu, I18n.t("menu.tools.networkMap"), SWT.MOD1 | 'M', e -> openNetworkMap());
        new MenuItem(toolsMenu, SWT.SEPARATOR);
        addMenuItem(toolsMenu, I18n.t("menu.tools.preferences"), SWT.MOD1 | ',', e -> openPreferences());
        addMenuItem(toolsMenu, I18n.t("menu.tools.fetchers"), 0, e -> openFetchersDialog());
        addMenuItem(toolsMenu, I18n.t("menu.tools.ports"), 0, e -> openPortSelectionDialog());
        new MenuItem(toolsMenu, SWT.SEPARATOR);
        addMenuItem(toolsMenu, I18n.t("menu.tools.detectNet"), 0, e -> autoDetectLocalNetwork(true));

        MenuItem helpHeader = new MenuItem(bar, SWT.CASCADE);
        helpHeader.setText(I18n.t("menu.help"));
        Menu helpMenu = new Menu(shell, SWT.DROP_DOWN);
        helpHeader.setMenu(helpMenu);

        addMenuItem(helpMenu, I18n.t("menu.help.about"), 0, e -> {
            MessageBox box = new MessageBox(shell, SWT.ICON_INFORMATION | SWT.OK);
            box.setText(I18n.t("app.title"));
            box.setMessage(I18n.t("app.about.text"));
            box.open();
        });
    }

    private static MenuItem addMenuItem(Menu menu, String text, int accelerator, org.eclipse.swt.widgets.Listener listener) {
        MenuItem item = new MenuItem(menu, SWT.PUSH);
        item.setText(text);
        if (accelerator != 0) {
            item.setAccelerator(accelerator);
        }
        item.addListener(SWT.Selection, listener);
        return item;
    }

    private void buildHeaderBanner() {
        Composite header = new Composite(shell, SWT.NONE);
        header.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_HEADER);
        GridLayout layout = new GridLayout(6, false);
        layout.marginWidth = 14;
        layout.marginHeight = 11;
        layout.horizontalSpacing = 10;
        header.setLayout(layout);
        header.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label logo = new Label(header, SWT.NONE);
        logo.setImage(icons.headerLogo);
        logo.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_HEADER);

        Composite titleBox = new Composite(header, SWT.NONE);
        titleBox.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_HEADER);
        GridLayout tb = new GridLayout(1, false);
        tb.marginWidth = 0;
        tb.marginHeight = 0;
        tb.verticalSpacing = 2;
        titleBox.setLayout(tb);
        titleBox.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label title = new Label(titleBox, SWT.NONE);
        title.setText(I18n.t("app.title"));
        title.setFont(titleFont);
        title.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_HEADER_TEXT);

        Label subtitle = new Label(titleBox, SWT.NONE);
        subtitle.setText(I18n.t("app.subtitle"));
        subtitle.setFont(smallFont);
        subtitle.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_HEADER_MUTED);

        pillTotalBadge = new PillBadge(header,
                new RGB(30, 30, 34), new RGB(63, 63, 70), new RGB(228, 228, 231), new RGB(161, 161, 170));
        pillTotalBadge.setFont(boldFont);
        pillTotalBadge.setText("Hosts: 0");
        pillTotalBadge.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, false, false));

        pillAliveBadge = new PillBadge(header,
                new RGB(36, 36, 40), new RGB(82, 82, 91), new RGB(244, 244, 245), new RGB(212, 212, 216));
        pillAliveBadge.setFont(boldFont);
        pillAliveBadge.setText("Alive: 0");
        pillAliveBadge.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, false, false));

        pillPortsBadge = new PillBadge(header,
                new RGB(45, 45, 50), new RGB(113, 113, 122), new RGB(255, 255, 255), new RGB(255, 255, 255));
        pillPortsBadge.setFont(boldFont);
        pillPortsBadge.setText("Open Ports: 0");
        pillPortsBadge.setLayoutData(new GridData(SWT.CENTER, SWT.CENTER, false, false));

        networkMapBtn = new ModernButton(header, LIGHT_BTN_NORM, LIGHT_BTN_HOVER, LIGHT_BTN_PRESS, LIGHT_BTN_BORDER, BLACK_RGB);
        networkMapBtn.setFont(boldFont);
        networkMapBtn.setImage(icons.mapIcon);
        networkMapBtn.setText(I18n.t("toolbar.networkMap"));
        networkMapBtn.setToolTipText("Open visual Modem / Router & Connected Devices topology map (Ctrl+M)");
        GridData mapGd = new GridData(SWT.RIGHT, SWT.CENTER, false, false);
        mapGd.heightHint = 32;
        networkMapBtn.setLayoutData(mapGd);
        networkMapBtn.addListener(SWT.Selection, e -> openNetworkMap());
    }

    private void buildTopControlCard() {
        Composite wrapper = new Composite(shell, SWT.NONE);
        GridLayout wl = new GridLayout(1, false);
        wl.marginWidth = 12;
        wl.marginTop = 10;
        wl.marginBottom = 4;
        wrapper.setLayout(wl);
        wrapper.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Composite card = new Composite(wrapper, SWT.BORDER);
        card.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout cardLayout = new GridLayout(3, false);
        cardLayout.marginWidth = 12;
        cardLayout.marginHeight = 10;
        cardLayout.horizontalSpacing = 14;
        card.setLayout(cardLayout);
        card.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Composite formGrid = new Composite(card, SWT.NONE);
        formGrid.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout fg = new GridLayout(6, false);
        fg.marginWidth = 0;
        fg.marginHeight = 0;
        fg.horizontalSpacing = 8;
        fg.verticalSpacing = 8;
        formGrid.setLayout(fg);
        formGrid.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label rangeLbl = new Label(formGrid, SWT.RIGHT);
        rangeLbl.setText(I18n.t("toolbar.ipRange"));
        rangeLbl.setFont(boldFont);
        GridData lbl1Gd = new GridData(SWT.END, SWT.CENTER, false, false);
        lbl1Gd.widthHint = 82;
        rangeLbl.setLayoutData(lbl1Gd);

        startIpText = new Text(formGrid, SWT.BORDER);
        GridData startGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        startGd.minimumWidth = 135;
        startGd.heightHint = 20;
        startIpText.setLayoutData(startGd);
        startIpText.setMessage("192.168.1.1");

        toLabel = new Label(formGrid, SWT.CENTER);
        toLabel.setText("→");
        toLabel.setFont(boldFont);
        GridData toGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        toGd.widthHint = 74;
        toLabel.setLayoutData(toGd);

        endIpText = new Text(formGrid, SWT.BORDER);
        GridData endGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        endGd.minimumWidth = 145;
        endGd.heightHint = 20;
        endIpText.setLayoutData(endGd);
        endIpText.setMessage("192.168.1.254");

        rangeModeCombo = new Combo(formGrid, SWT.DROP_DOWN | SWT.READ_ONLY);
        rangeModeCombo.setItems(
                I18n.t("toolbar.mode.range"),
                I18n.t("toolbar.mode.cidr"),
                I18n.t("toolbar.mode.single")
        );
        rangeModeCombo.select(0);
        GridData modeGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        modeGd.widthHint = 128;
        rangeModeCombo.setLayoutData(modeGd);
        rangeModeCombo.addListener(SWT.Selection, e -> updateRangeModeControls());

        detectNetBtn = new Button(formGrid, SWT.PUSH);
        detectNetBtn.setText(I18n.t("toolbar.detect"));
        detectNetBtn.setImage(icons.detectIcon);
        detectNetBtn.setToolTipText("Detect active local network interface and subnet");
        GridData detectGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        detectGd.widthHint = 112;
        detectGd.heightHint = 26;
        detectNetBtn.setLayoutData(detectGd);
        detectNetBtn.addListener(SWT.Selection, e -> autoDetectLocalNetwork(true));

        Label hostLbl = new Label(formGrid, SWT.RIGHT);
        hostLbl.setText(I18n.t("toolbar.hostnameCidr"));
        hostLbl.setFont(boldFont);
        GridData lbl2Gd = new GridData(SWT.END, SWT.CENTER, false, false);
        lbl2Gd.widthHint = 82;
        hostLbl.setLayoutData(lbl2Gd);

        hostCidrText = new Text(formGrid, SWT.BORDER);
        GridData hcGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        hcGd.minimumWidth = 135;
        hcGd.heightHint = 20;
        hostCidrText.setLayoutData(hcGd);
        hostCidrText.setMessage("192.168.1.0/24 or hostname");
        hostCidrText.addListener(SWT.DefaultSelection, e -> resolveHostnameOrCidr());

        resolveBtn = new Button(formGrid, SWT.PUSH);
        resolveBtn.setText(I18n.t("toolbar.resolve"));
        resolveBtn.setToolTipText("Apply CIDR subnet or resolve hostname to IP");
        GridData resGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        resGd.widthHint = 74;
        resGd.heightHint = 26;
        resolveBtn.setLayoutData(resGd);
        resolveBtn.addListener(SWT.Selection, e -> resolveHostnameOrCidr());

        Composite portsCell = new Composite(formGrid, SWT.NONE);
        portsCell.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout pcLayout = new GridLayout(2, false);
        pcLayout.marginWidth = 0;
        pcLayout.marginHeight = 0;
        pcLayout.horizontalSpacing = 6;
        portsCell.setLayout(pcLayout);
        portsCell.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label portsLbl = new Label(portsCell, SWT.NONE);
        portsLbl.setText(I18n.t("toolbar.ports"));
        portsLbl.setFont(boldFont);

        portsText = new Text(portsCell, SWT.BORDER);
        GridData portsGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        portsGd.heightHint = 20;
        portsText.setLayoutData(portsGd);
        portsText.setToolTipText("Ports and ranges (1-65535), e.g. 21-22,23,25,80,443,445,3389,5800,5900");
        portsText.addModifyListener(e -> settings.portsExpression = portsText.getText().trim());

        enablePortsCheck = new Button(formGrid, SWT.CHECK);
        enablePortsCheck.setText(I18n.t("toolbar.enablePorts"));
        GridData epGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        epGd.widthHint = 128;
        enablePortsCheck.setLayoutData(epGd);
        enablePortsCheck.addListener(SWT.Selection, e -> {
            settings.portScanEnabled = enablePortsCheck.getSelection();
            portsText.setEnabled(settings.portScanEnabled);
        });

        selectPortsBtn = new Button(formGrid, SWT.PUSH);
        selectPortsBtn.setText(I18n.t("toolbar.selectPorts"));
        selectPortsBtn.setImage(icons.portsIcon);
        GridData spGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        spGd.widthHint = 112;
        spGd.heightHint = 26;
        selectPortsBtn.setLayoutData(spGd);
        selectPortsBtn.addListener(SWT.Selection, e -> openPortSelectionDialog());

        Label vSep = new Label(card, SWT.SEPARATOR | SWT.VERTICAL);
        GridData vSepGd = new GridData(SWT.CENTER, SWT.FILL, false, true);
        vSepGd.heightHint = 56;
        vSep.setLayoutData(vSepGd);

        Composite actionGrid = new Composite(card, SWT.NONE);
        actionGrid.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout ag = new GridLayout(2, false);
        ag.marginWidth = 0;
        ag.marginHeight = 0;
        ag.horizontalSpacing = 8;
        ag.verticalSpacing = 8;
        actionGrid.setLayout(ag);
        actionGrid.setLayoutData(new GridData(SWT.RIGHT, SWT.CENTER, false, false));

        startStopBtn = new ModernButton(actionGrid, PRIMARY_NORM, PRIMARY_HOVER, PRIMARY_PRESS, PRIMARY_BORDER, WHITE_RGB);
        startStopBtn.setFont(boldFont);
        startStopBtn.setImage(icons.startWhiteIcon);
        startStopBtn.setText(I18n.t("toolbar.start"));
        GridData startBtnGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        startBtnGd.widthHint = 116;
        startBtnGd.heightHint = 28;
        startStopBtn.setLayoutData(startBtnGd);
        startStopBtn.addListener(SWT.Selection, e -> {
            if (scanEngine.isRunningOrPaused()) {
                stopScan();
            } else {
                startScan();
            }
        });

        pauseResumeBtn = new ModernButton(actionGrid, PAUSE_NORM, PAUSE_HOVER, PAUSE_PRESS, PAUSE_BORDER, WHITE_RGB);
        pauseResumeBtn.setDisabledPalette(new RGB(228, 228, 231), new RGB(113, 113, 122));
        pauseResumeBtn.setFont(boldFont);
        pauseResumeBtn.setImage(icons.pauseIcon);
        pauseResumeBtn.setText(I18n.t("toolbar.pause"));
        pauseResumeBtn.setEnabled(false);
        GridData pauseBtnGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        pauseBtnGd.widthHint = 104;
        pauseBtnGd.heightHint = 28;
        pauseResumeBtn.setLayoutData(pauseBtnGd);
        pauseResumeBtn.addListener(SWT.Selection, e -> togglePauseResume());

        fetchersBtn = new Button(actionGrid, SWT.PUSH);
        fetchersBtn.setText(I18n.t("toolbar.fetchers"));
        fetchersBtn.setImage(icons.fetchersIcon);
        GridData fetchGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        fetchGd.widthHint = 116;
        fetchGd.heightHint = 26;
        fetchersBtn.setLayoutData(fetchGd);
        fetchersBtn.addListener(SWT.Selection, e -> openFetchersDialog());

        prefsBtn = new Button(actionGrid, SWT.PUSH);
        prefsBtn.setText(I18n.t("toolbar.preferences"));
        prefsBtn.setImage(icons.prefsIcon);
        prefsBtn.setToolTipText("Open Preferences");
        GridData prefGd = new GridData(SWT.FILL, SWT.CENTER, false, false);
        prefGd.widthHint = 104;
        prefGd.heightHint = 26;
        prefsBtn.setLayoutData(prefGd);
        prefsBtn.addListener(SWT.Selection, e -> openPreferences());

        startIpText.addListener(SWT.DefaultSelection, e -> startScan());
        endIpText.addListener(SWT.DefaultSelection, e -> startScan());
    }

    private void buildFilterStrip() {
        Composite bar = new Composite(shell, SWT.NONE);
        GridLayout layout = new GridLayout(6, false);
        layout.marginWidth = 12;
        layout.marginTop = 4;
        layout.marginBottom = 4;
        layout.horizontalSpacing = 8;
        bar.setLayout(layout);
        bar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label fl = new Label(bar, SWT.NONE);
        fl.setText(I18n.t("filter.label"));
        fl.setFont(boldFont);

        filterCombo = new Combo(bar, SWT.DROP_DOWN | SWT.READ_ONLY);
        filterCombo.setItems(
                I18n.t("filter.all"),
                I18n.t("filter.alive"),
                I18n.t("filter.openPorts"),
                I18n.t("filter.dead")
        );
        filterCombo.select(settings.defaultFilterMode.ordinal());
        GridData fcGd = new GridData(SWT.LEFT, SWT.CENTER, false, false);
        fcGd.widthHint = 155;
        filterCombo.setLayoutData(fcGd);
        filterCombo.addListener(SWT.Selection, e -> {
            ResultFilterMode mode = ResultFilterMode.values()[Math.max(0, filterCombo.getSelectionIndex())];
            resultsStore.setFilterMode(mode);
            refreshVisibleRows();
        });

        Label sl = new Label(bar, SWT.NONE);
        sl.setText(I18n.t("filter.search"));
        sl.setFont(boldFont);

        searchText = new Text(bar, SWT.BORDER | SWT.SEARCH);
        GridData stGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        stGd.heightHint = 20;
        searchText.setLayoutData(stGd);
        searchText.setMessage("IP, hostname, MAC, vendor, port...");
        searchText.addModifyListener(e -> {
            resultsStore.setSearchQuery(searchText.getText());
            refreshVisibleRows();
        });

        Button clearSearchBtn = new Button(bar, SWT.PUSH);
        clearSearchBtn.setText(I18n.t("filter.clear"));
        GridData clGd = new GridData(SWT.RIGHT, SWT.CENTER, false, false);
        clGd.widthHint = 76;
        clGd.heightHint = 26;
        clearSearchBtn.setLayoutData(clGd);
        clearSearchBtn.addListener(SWT.Selection, e -> {
            searchText.setText("");
            filterCombo.select(0);
            resultsStore.setFilterMode(ResultFilterMode.ALL);
            resultsStore.setSearchQuery("");
            refreshVisibleRows();
        });

        Button exportBtn = new Button(bar, SWT.PUSH);
        exportBtn.setText(I18n.t("filter.export"));
        exportBtn.setImage(icons.exportIcon);
        GridData exGd = new GridData(SWT.RIGHT, SWT.CENTER, false, false);
        exGd.widthHint = 104;
        exGd.heightHint = 26;
        exportBtn.setLayoutData(exGd);
        exportBtn.addListener(SWT.Selection, e -> exportResults(false));
    }

    private void buildResultsTable() {
        Composite tableWrap = new Composite(shell, SWT.NONE);
        GridLayout tw = new GridLayout(1, false);
        tw.marginWidth = 12;
        tw.marginTop = 2;
        tw.marginBottom = 8;
        tableWrap.setLayout(tw);
        tableWrap.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        resultsTable = new Table(tableWrap, SWT.VIRTUAL | SWT.BORDER | SWT.FULL_SELECTION | SWT.MULTI);
        resultsTable.setHeaderVisible(true);
        resultsTable.setLinesVisible(true);
        resultsTable.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        resultsTable.addListener(SWT.SetData, event -> {
            TableItem item = (TableItem) event.item;
            int index = event.index;
            if (index < 0 || index >= visibleRows.size()) {
                return;
            }
            HostResult host = visibleRows.get(index);
            item.setData(host);

            Image statusIcon = switch (host.getStatus()) {
                case ALIVE_WITH_PORTS -> icons.statusAlivePorts;
                case ALIVE -> icons.statusAlive;
                case DEAD -> icons.statusDead;
            };
            item.setImage(0, statusIcon);

            for (int c = 0; c < activeColumnIds.size(); c++) {
                item.setText(c, host.getValue(activeColumnIds.get(c)));
            }

            if (index % 2 == 1) {
                item.setBackground(themeManager.getTableAltRowBg());
            } else {
                item.setBackground(null);
            }

            if (host.getStatus() == HostStatus.ALIVE_WITH_PORTS) {
                item.setForeground(themeManager.getAliveRowFg());
            } else if (host.getStatus() == HostStatus.DEAD) {
                item.setForeground(themeManager.getDeadRowFg());
            } else {
                item.setForeground(null);
            }
        });

        resultsTable.addListener(SWT.MouseDoubleClick, e -> openSelectedHostDetails());

        Menu ctxMenu = new Menu(resultsTable);
        resultsTable.setMenu(ctxMenu);

        MenuItem cmDetails = addMenuItem(ctxMenu, I18n.t("menu.commands.details"), 0, e -> openSelectedHostDetails());
        new MenuItem(ctxMenu, SWT.SEPARATOR);
        MenuItem cmCopyIp = addMenuItem(ctxMenu, I18n.t("menu.commands.copyIp"), 0, e -> copySelectedIps());
        MenuItem cmCopyHost = addMenuItem(ctxMenu, I18n.t("menu.commands.copyHostname"), 0, e -> copySelectedField(FetcherRegistry.ID_HOSTNAME));
        MenuItem cmCopyMac = addMenuItem(ctxMenu, I18n.t("menu.commands.copyMac"), 0, e -> copySelectedField(FetcherRegistry.ID_MAC));
        MenuItem cmCopyAll = addMenuItem(ctxMenu, I18n.t("menu.commands.copyAll"), 0, e -> copySelectedCompleteInfo());
        new MenuItem(ctxMenu, SWT.SEPARATOR);
        MenuItem cmOpenHttp = addMenuItem(ctxMenu, I18n.t("menu.commands.openHttp"), 0, e -> openSelectedInBrowser(false));
        MenuItem cmOpenHttps = addMenuItem(ctxMenu, I18n.t("menu.commands.openHttps"), 0, e -> openSelectedInBrowser(true));
        new MenuItem(ctxMenu, SWT.SEPARATOR);
        MenuItem cmScanHost = addMenuItem(ctxMenu, I18n.t("menu.commands.scanHost"), 0, e -> rescanSelectedHosts(false));
        MenuItem cmScanPorts = addMenuItem(ctxMenu, I18n.t("menu.commands.scanPorts"), 0, e -> rescanSelectedHosts(true));
        new MenuItem(ctxMenu, SWT.SEPARATOR);
        MenuItem cmExportSel = addMenuItem(ctxMenu, I18n.t("menu.commands.exportSelected"), 0, e -> exportResults(true));

        ctxMenu.addListener(SWT.Show, e -> {
            List<HostResult> selected = getSelectedHosts();
            boolean hasSelection = !selected.isEmpty();
            boolean single = selected.size() == 1;
            cmDetails.setEnabled(single);
            cmCopyIp.setEnabled(hasSelection);
            cmCopyHost.setEnabled(hasSelection);
            cmCopyMac.setEnabled(hasSelection);
            cmCopyAll.setEnabled(hasSelection);
            cmOpenHttp.setEnabled(single);
            cmOpenHttps.setEnabled(single);
            cmScanHost.setEnabled(hasSelection && !scanEngine.isRunningOrPaused());
            cmScanPorts.setEnabled(hasSelection && !scanEngine.isRunningOrPaused());
            cmExportSel.setEnabled(hasSelection);
        });

        rebuildTableColumns();
    }

    private void rebuildTableColumns() {
        saveCurrentColumnLayout();

        for (TableColumn col : resultsTable.getColumns()) {
            col.dispose();
        }
        activeColumnIds.clear();

        List<String> orderedIds = new ArrayList<>();
        for (String id : settings.columnOrder) {
            if (settings.enabledFetcherIds.contains(id) && fetcherRegistry.get(id).isPresent()) {
                orderedIds.add(id);
            }
        }
        for (String id : settings.enabledFetcherIds) {
            if (!orderedIds.contains(id) && fetcherRegistry.get(id).isPresent()) {
                orderedIds.add(id);
            }
        }

        for (String id : orderedIds) {
            Fetcher fetcher = fetcherRegistry.get(id).orElseThrow();
            activeColumnIds.add(id);

            TableColumn col = new TableColumn(resultsTable, SWT.LEFT);
            col.setData(id);
            col.setText(I18n.t(fetcher.getI18nKey()));
            col.setMoveable(true);
            col.setResizable(true);
            int width = settings.columnWidths.getOrDefault(id, fetcher.getDefaultColumnWidth());
            col.setWidth(Math.max(45, width));

            col.addListener(SWT.Selection, e -> {
                String clickedId = (String) col.getData();
                boolean ascending = true;
                if (clickedId.equals(resultsStore.getSortColumnId())) {
                    ascending = !resultsStore.isSortAscending();
                }
                resultsStore.setSort(clickedId, ascending);
                resultsTable.setSortColumn(col);
                resultsTable.setSortDirection(ascending ? SWT.UP : SWT.DOWN);
                refreshVisibleRows();
            });
        }

        for (TableColumn col : resultsTable.getColumns()) {
            if (resultsStore.getSortColumnId().equals(col.getData())) {
                resultsTable.setSortColumn(col);
                resultsTable.setSortDirection(resultsStore.isSortAscending() ? SWT.UP : SWT.DOWN);
                break;
            }
        }
        refreshVisibleRows();
    }

    private void saveCurrentColumnLayout() {
        if (resultsTable == null || resultsTable.isDisposed() || resultsTable.getColumnCount() == 0) {
            return;
        }
        int[] visualOrder = resultsTable.getColumnOrder();
        TableColumn[] cols = resultsTable.getColumns();
        List<String> reordered = new ArrayList<>();
        for (int idx : visualOrder) {
            if (idx >= 0 && idx < cols.length) {
                String id = (String) cols[idx].getData();
                reordered.add(id);
                settings.columnWidths.put(id, cols[idx].getWidth());
            }
        }
        for (String existing : settings.columnOrder) {
            if (!reordered.contains(existing)) {
                reordered.add(existing);
            }
        }
        if (!reordered.isEmpty()) {
            settings.columnOrder = reordered;
        }
    }

    private void buildStatusBar() {
        Label topLine = new Label(shell, SWT.SEPARATOR | SWT.HORIZONTAL);
        topLine.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Composite statusBar = new Composite(shell, SWT.NONE);
        statusBar.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout layout = new GridLayout(5, false);
        layout.marginWidth = 12;
        layout.marginHeight = 6;
        layout.horizontalSpacing = 12;
        statusBar.setLayout(layout);
        statusBar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        statusStateLabel = new Label(statusBar, SWT.NONE);
        statusStateLabel.setText(I18n.t("status.ready"));
        statusStateLabel.setFont(boldFont);
        GridData stGd = new GridData(SWT.LEFT, SWT.CENTER, false, false);
        stGd.widthHint = 120;
        statusStateLabel.setLayoutData(stGd);

        statusSummaryLabel = new Label(statusBar, SWT.NONE);
        statusSummaryLabel.setText("Ready — Only scan networks you are authorized to scan.");
        statusSummaryLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Composite legend = new Composite(statusBar, SWT.NONE);
        legend.setData(ThemeManager.ROLE_KEY, ThemeManager.ROLE_CARD);
        GridLayout ll = new GridLayout(6, false);
        ll.marginWidth = 0;
        ll.marginHeight = 0;
        ll.horizontalSpacing = 5;
        legend.setLayout(ll);
        addLegendDot(legend, icons.statusAlivePorts, "Ports");
        addLegendDot(legend, icons.statusAlive, "Alive");
        addLegendDot(legend, icons.statusDead, "Dead");

        Label sep = new Label(statusBar, SWT.SEPARATOR | SWT.VERTICAL);
        GridData sepGd = new GridData(SWT.CENTER, SWT.CENTER, false, false);
        sepGd.heightHint = 16;
        sep.setLayoutData(sepGd);

        progressBar = new ProgressBar(statusBar, SWT.SMOOTH | SWT.HORIZONTAL);
        progressBar.setMinimum(0);
        progressBar.setMaximum(100);
        progressBar.setSelection(0);
        GridData pbGd = new GridData(SWT.RIGHT, SWT.CENTER, false, false);
        pbGd.widthHint = 180;
        pbGd.heightHint = 16;
        progressBar.setLayoutData(pbGd);
    }

    private void addLegendDot(Composite parent, Image icon, String text) {
        Label i = new Label(parent, SWT.NONE);
        i.setImage(icon);
        Label t = new Label(parent, SWT.NONE);
        t.setText(text + " ");
        t.setFont(smallFont);
    }

    private void initializeDefaultRange() {
        if (!settings.lastStartIp.isBlank() && !settings.lastEndIp.isBlank()) {
            startIpText.setText(settings.lastStartIp);
            endIpText.setText(settings.lastEndIp);
            hostCidrText.setText(settings.lastCidrOrHost);
        } else {
            autoDetectLocalNetwork(false);
        }
        updateRangeModeControls();
    }

    private void applySettingsToUi() {
        I18n.setLanguage(settings.language);
        shell.setText(I18n.t("app.title"));
        portsText.setText(settings.portsExpression);
        enablePortsCheck.setSelection(settings.portScanEnabled);
        portsText.setEnabled(settings.portScanEnabled);
        resultsStore.setFilterMode(settings.defaultFilterMode);
        filterCombo.select(settings.defaultFilterMode.ordinal());
        rebuildTableColumns();
        themeManager.applyTheme(settings.theme, shell);
        updateHeaderStatPills();
    }

    private void updateHeaderStatPills() {
        if (pillTotalBadge == null || pillTotalBadge.isDisposed()) return;
        pillTotalBadge.setText("Hosts: " + resultsStore.totalCount());
        pillAliveBadge.setText("Alive: " + resultsStore.aliveCount());
        pillPortsBadge.setText("Open Ports: " + resultsStore.openPortsHostCount());
        pillTotalBadge.getParent().layout(true, false);
    }

    private void bindLifecycle() {
        shell.addListener(SWT.Close, e -> {
            if (scanEngine.isRunningOrPaused()) {
                scanEngine.stop(null);
            }
            saveCurrentColumnLayout();
            settings.lastStartIp = startIpText.getText().trim();
            settings.lastEndIp = endIpText.getText().trim();
            settings.lastCidrOrHost = hostCidrText.getText().trim();
            if (!shell.getMaximized()) {
                settings.windowWidth = shell.getSize().x;
                settings.windowHeight = shell.getSize().y;
            }
            try {
                settingsManager.save(settings);
            } catch (IOException ignored) {
            }
            actionExecutor.shutdownNow();
            icons.dispose();
            themeManager.dispose();
            if (!titleFont.isDisposed()) titleFont.dispose();
            if (!boldFont.isDisposed()) boldFont.dispose();
            if (!smallFont.isDisposed()) smallFont.dispose();
        });
    }

    private void updateRangeModeControls() {
        int idx = rangeModeCombo.getSelectionIndex();
        IpRangeMode mode = switch (idx) {
            case 1 -> IpRangeMode.CIDR;
            case 2 -> IpRangeMode.SINGLE_IP;
            default -> IpRangeMode.IP_RANGE;
        };
        boolean showEnd = (mode == IpRangeMode.IP_RANGE);
        endIpText.setEnabled(showEnd);
        toLabel.setEnabled(showEnd);
        if (mode == IpRangeMode.CIDR) {
            startIpText.setMessage("192.168.1.0/24");
        } else if (mode == IpRangeMode.SINGLE_IP) {
            startIpText.setMessage("192.168.1.1 or fe80::1");
        } else {
            startIpText.setMessage("192.168.1.1");
        }
    }

    private void autoDetectLocalNetwork(boolean showDialogIfMultiple) {
        List<LocalNetworkInfo> nets = NetworkUtils.detectLocalNetworks();
        if (nets.isEmpty()) {
            if (showDialogIfMultiple) {
                showError("No Active Network Interface", "Could not detect an active local network interface.");
            } else {
                startIpText.setText("192.168.1.1");
                endIpText.setText("192.168.1.254");
                hostCidrText.setText("192.168.1.0/24");
            }
            return;
        }
        if (showDialogIfMultiple && nets.size() > 1) {
            LocalNetworkInfo chosen = promptSelectNetworkInterface(nets);
            if (chosen != null) {
                applyLocalNetwork(chosen);
            }
        } else {
            applyLocalNetwork(nets.getFirst());
        }
    }

    private void applyLocalNetwork(LocalNetworkInfo net) {
        rangeModeCombo.select(0);
        updateRangeModeControls();
        startIpText.setText(net.subnetRange().getStart().getHostAddress());
        endIpText.setText(net.subnetRange().getEnd().getHostAddress());
        hostCidrText.setText(net.localIp() + "/" + net.prefixLength());
        statusSummaryLabel.setText("Detected: " + net.toLabel());
    }

    private LocalNetworkInfo promptSelectNetworkInterface(List<LocalNetworkInfo> nets) {
        Shell dlg = new Shell(shell, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL);
        dlg.setText("Select Local Network Interface");
        dlg.setLayout(new GridLayout(1, false));
        dlg.setSize(520, 260);

        new Label(dlg, SWT.NONE).setText("Choose a detected local network interface:");
        org.eclipse.swt.widgets.List list = new org.eclipse.swt.widgets.List(dlg, SWT.BORDER | SWT.SINGLE | SWT.V_SCROLL);
        list.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));
        for (LocalNetworkInfo n : nets) {
            list.add(n.toLabel());
        }
        list.select(0);

        final LocalNetworkInfo[] chosen = new LocalNetworkInfo[1];
        Composite btns = new Composite(dlg, SWT.NONE);
        btns.setLayout(new GridLayout(2, true));
        btns.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));

        Button ok = new Button(btns, SWT.PUSH);
        ok.setText("Use Selected");
        dlg.setDefaultButton(ok);
        ok.addListener(SWT.Selection, e -> {
            int idx = list.getSelectionIndex();
            if (idx >= 0) chosen[0] = nets.get(idx);
            dlg.close();
        });
        list.addListener(SWT.MouseDoubleClick, e -> {
            int idx = list.getSelectionIndex();
            if (idx >= 0) chosen[0] = nets.get(idx);
            dlg.close();
        });

        Button cancel = new Button(btns, SWT.PUSH);
        cancel.setText("Cancel");
        cancel.addListener(SWT.Selection, e -> dlg.close());

        themeManager.applyTheme(themeManager.getCurrentMode(), dlg);
        dlg.open();
        while (!dlg.isDisposed()) {
            if (!display.readAndDispatch()) display.sleep();
        }
        return chosen[0];
    }

    private void resolveHostnameOrCidr() {
        String input = hostCidrText.getText().trim();
        if (input.isEmpty()) {
            return;
        }
        if (input.contains("/")) {
            try {
                IpRangeSpec spec = IpRangeParser.parseCidr(input);
                rangeModeCombo.select(0);
                updateRangeModeControls();
                startIpText.setText(spec.getStart().getHostAddress());
                endIpText.setText(spec.getEnd().getHostAddress());
                statusSummaryLabel.setText("CIDR " + input + " -> " + spec.getStart() + " to " + spec.getEnd()
                        + " (" + spec.getHostCount() + " hosts)");
            } catch (IllegalArgumentException ex) {
                showError("Invalid CIDR Subnet", ex.getMessage());
            }
            return;
        }
        resolveBtn.setEnabled(false);
        statusSummaryLabel.setText("Resolving '" + input + "'...");
        actionExecutor.submit(() -> {
            try {
                IpRangeSpec single = IpRangeParser.parseSingle(input);
                display.asyncExec(() -> {
                    if (shell.isDisposed()) return;
                    resolveBtn.setEnabled(true);
                    startIpText.setText(single.getStart().getHostAddress());
                    endIpText.setText(single.getEnd().getHostAddress());
                    statusSummaryLabel.setText("Resolved '" + input + "' -> " + single.getStart().getHostAddress());
                });
            } catch (IllegalArgumentException ex) {
                display.asyncExec(() -> {
                    if (shell.isDisposed()) return;
                    resolveBtn.setEnabled(true);
                    showError("Hostname Resolution Failed", ex.getMessage());
                });
            }
        });
    }

    private void startScan() {
        if (scanEngine.isRunningOrPaused()) {
            return;
        }

        IpRangeSpec range;
        try {
            int modeIdx = rangeModeCombo.getSelectionIndex();
            if (modeIdx == 1) {
                String cidr = startIpText.getText().trim();
                if (!cidr.contains("/") && hostCidrText.getText().contains("/")) {
                    cidr = hostCidrText.getText().trim();
                }
                range = IpRangeParser.parseCidr(cidr);
            } else if (modeIdx == 2) {
                range = IpRangeParser.parseSingle(startIpText.getText().trim());
            } else {
                range = IpRangeParser.parseRange(startIpText.getText().trim(), endIpText.getText().trim());
            }
        } catch (IllegalArgumentException ex) {
            showError("Invalid IP Range", ex.getMessage());
            return;
        }

        PortSpec portSpec;
        try {
            portSpec = settings.portScanEnabled ? PortSpec.parse(portsText.getText()) : PortSpec.parse("");
        } catch (IllegalArgumentException ex) {
            showError("Invalid Port Configuration", ex.getMessage());
            return;
        }

        if (settings.portScanEnabled && portSpec.isLargeRange(settings.largePortWarningThreshold)) {
            MessageBox warn = new MessageBox(shell, SWT.ICON_WARNING | SWT.YES | SWT.NO);
            warn.setText("Large Port Range Selected");
            warn.setMessage(I18n.t("ports.warning.large", portSpec.count())
                    + "\n\nScanning " + range.getHostCount() + " host(s) x " + portSpec.count()
                    + " ports. Do you want to continue?");
            if (warn.open() != SWT.YES) {
                return;
            }
        }

        settings.portsExpression = portSpec.getNormalizedExpression();
        if (settings.portScanEnabled) {
            portsText.setText(settings.portsExpression);
        }

        currentRangeDescription = range.getDisplayDescription();
        pendingResults.clear();
        resultsStore.clear();
        refreshVisibleRows();
        updateHeaderStatPills();
        progressBar.setSelection(0);

        ScanConfig config = buildScanConfig(portSpec);
        try {
            scanEngine.startScan(range, config, this);
        } catch (Exception ex) {
            showError("Failed to Start Scan", ex.getMessage());
        }
    }

    private ScanConfig buildScanConfig(PortSpec portSpec) {
        return new ScanConfig(
                settings.threadCount,
                settings.pingMethod,
                settings.pingTimeoutMs,
                settings.pingRetries,
                settings.portScanEnabled,
                portSpec,
                settings.portTimeoutMs,
                settings.scanDeadHosts,
                settings.skipBroadcastAddresses,
                List.copyOf(settings.enabledFetcherIds)
        );
    }

    private void togglePauseResume() {
        if (scanEngine.getState() == ScanState.RUNNING) {
            scanEngine.pause(this);
        } else if (scanEngine.getState() == ScanState.PAUSED) {
            scanEngine.resume(this);
        }
    }

    private void stopScan() {
        if (scanEngine.isRunningOrPaused()) {
            scanEngine.stop(this);
        }
    }

    private void rescanSelectedHosts(boolean portsOnly) {
        if (scanEngine.isRunningOrPaused()) {
            return;
        }
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) {
            return;
        }
        PortSpec portSpec;
        try {
            portSpec = PortSpec.parse(portsText.getText());
            if (portsOnly && portSpec.isEmpty()) {
                showError("No Ports Configured", "Specify at least one port to scan.");
                return;
            }
        } catch (IllegalArgumentException ex) {
            showError("Invalid Port Configuration", ex.getMessage());
            return;
        }

        ScanConfig cfg = new ScanConfig(
                settings.threadCount,
                settings.pingMethod,
                settings.pingTimeoutMs,
                settings.pingRetries,
                portsOnly || settings.portScanEnabled,
                portSpec,
                settings.portTimeoutMs,
                true,
                false,
                List.copyOf(settings.enabledFetcherIds)
        );

        statusStateLabel.setText(portsOnly ? "Scanning ports..." : "Rescanning...");
        actionExecutor.submit(() -> {
            for (HostResult host : selected) {
                HostResult updated = portsOnly
                        ? scanEngine.scanPortsForExistingHost(host, cfg)
                        : scanEngine.scanSingleHost(host.getIpAddress(), cfg);
                if (updated != null) {
                    resultsStore.put(updated);
                }
            }
            display.asyncExec(() -> {
                if (shell.isDisposed()) return;
                refreshVisibleRows();
                updateHeaderStatPills();
                statusStateLabel.setText(I18n.t("status.completed"));
                statusSummaryLabel.setText("Updated " + selected.size() + " selected host(s). Alive: "
                        + resultsStore.aliveCount() + " | Open Ports: " + resultsStore.openPortsHostCount());
            });
        });
    }

    @Override
    public void onHostScanned(HostResult result) {
        pendingResults.add(result);
        if (flushScheduled.compareAndSet(false, true)) {
            display.asyncExec(() -> {
                if (shell.isDisposed()) return;
                display.timerExec(100, this::flushPendingResults);
            });
        }
    }

    private void flushPendingResults() {
        flushScheduled.set(false);
        if (shell.isDisposed()) {
            return;
        }
        List<HostResult> batch = new ArrayList<>();
        HostResult item;
        while ((item = pendingResults.poll()) != null) {
            batch.add(item);
        }
        if (!batch.isEmpty()) {
            resultsStore.putAll(batch);
            refreshVisibleRows();
            updateHeaderStatPills();
        }
    }

    @Override
    public void onProgress(ScanProgress progress) {
        display.asyncExec(() -> {
            if (shell.isDisposed()) return;
            progressBar.setSelection(progress.getPercentComplete());
            String rate = String.format(Locale.US, "%.1f", progress.getHostsPerSecond());
            statusSummaryLabel.setText(I18n.t(
                    "status.summary",
                    progress.scannedHosts(),
                    progress.totalHosts(),
                    progress.aliveHosts(),
                    progress.hostsWithOpenPorts(),
                    progress.activeThreads(),
                    rate
            ));
        });
    }

    @Override
    public void onStateChanged(ScanState newState) {
        display.asyncExec(() -> {
            if (shell.isDisposed()) return;
            if (newState == ScanState.COMPLETED || newState == ScanState.CANCELLED) {
                flushPendingResults();
            }
            switch (newState) {
                case RUNNING -> {
                    statusStateLabel.setText(I18n.t("status.scanning"));
                    startStopBtn.setPalette(STOP_NORM, STOP_HOVER, STOP_PRESS, STOP_BORDER, WHITE_RGB);
                    startStopBtn.setText(I18n.t("toolbar.stop"));
                    startStopBtn.setImage(icons.stopWhiteIcon);
                    pauseResumeBtn.setEnabled(true);
                    pauseResumeBtn.setPalette(PAUSE_NORM, PAUSE_HOVER, PAUSE_PRESS, PAUSE_BORDER, WHITE_RGB);
                    pauseResumeBtn.setText(I18n.t("toolbar.pause"));
                    pauseResumeBtn.setImage(icons.pauseWhiteIcon);
                    miStart.setEnabled(false);
                    miPause.setEnabled(true);
                    miPause.setText(I18n.t("menu.scan.pause"));
                    miStop.setEnabled(true);
                    setInputsEnabled(false);
                }
                case PAUSED -> {
                    statusStateLabel.setText(I18n.t("status.paused"));
                    pauseResumeBtn.setPalette(PRIMARY_NORM, PRIMARY_HOVER, PRIMARY_PRESS, PRIMARY_BORDER, WHITE_RGB);
                    pauseResumeBtn.setText(I18n.t("toolbar.resume"));
                    pauseResumeBtn.setImage(icons.startWhiteIcon);
                    miPause.setText(I18n.t("menu.scan.resume"));
                }
                case STOPPING -> {
                    statusStateLabel.setText(I18n.t("status.stopping"));
                    pauseResumeBtn.setEnabled(false);
                }
                case COMPLETED, CANCELLED, IDLE -> {
                    statusStateLabel.setText(newState == ScanState.CANCELLED
                            ? I18n.t("status.cancelled")
                            : (newState == ScanState.COMPLETED ? I18n.t("status.completed") : I18n.t("status.ready")));
                    startStopBtn.setPalette(PRIMARY_NORM, PRIMARY_HOVER, PRIMARY_PRESS, PRIMARY_BORDER, WHITE_RGB);
                    startStopBtn.setText(I18n.t("toolbar.start"));
                    startStopBtn.setImage(icons.startWhiteIcon);
                    pauseResumeBtn.setEnabled(false);
                    pauseResumeBtn.setPalette(PAUSE_NORM, PAUSE_HOVER, PAUSE_PRESS, PAUSE_BORDER, WHITE_RGB);
                    pauseResumeBtn.setText(I18n.t("toolbar.pause"));
                    pauseResumeBtn.setImage(icons.pauseIcon);
                    miStart.setEnabled(true);
                    miPause.setEnabled(false);
                    miStop.setEnabled(false);
                    setInputsEnabled(true);
                    if (newState == ScanState.COMPLETED) {
                        progressBar.setSelection(100);
                    }
                }
            }
        });
    }

    @Override
    public void onError(String message, Throwable cause) {
        display.asyncExec(() -> {
            if (shell.isDisposed()) return;
            statusSummaryLabel.setText("Warning: " + message);
        });
    }

    private void setInputsEnabled(boolean enabled) {
        startIpText.setEnabled(enabled);
        endIpText.setEnabled(enabled && rangeModeCombo.getSelectionIndex() == 0);
        rangeModeCombo.setEnabled(enabled);
        hostCidrText.setEnabled(enabled);
        resolveBtn.setEnabled(enabled);
        detectNetBtn.setEnabled(enabled);
        portsText.setEnabled(enabled && enablePortsCheck.getSelection());
        enablePortsCheck.setEnabled(enabled);
        selectPortsBtn.setEnabled(enabled);
        fetchersBtn.setEnabled(enabled);
        prefsBtn.setEnabled(enabled);
    }

    private void refreshVisibleRows() {
        if (resultsTable == null || resultsTable.isDisposed()) {
            return;
        }
        visibleRows = resultsStore.getFilteredAndSorted();
        resultsTable.setItemCount(visibleRows.size());
        resultsTable.clearAll();
    }

    private List<HostResult> getSelectedHosts() {
        int[] indices = resultsTable.getSelectionIndices();
        List<HostResult> selected = new ArrayList<>(indices.length);
        for (int idx : indices) {
            if (idx >= 0 && idx < visibleRows.size()) {
                selected.add(visibleRows.get(idx));
            }
        }
        return selected;
    }

    private void copyToClipboard(String text) {
        if (text == null || text.isEmpty()) {
            return;
        }
        Clipboard cb = new Clipboard(display);
        cb.setContents(new Object[]{text}, new Transfer[]{TextTransfer.getInstance()});
        cb.dispose();
    }

    private void copySelectedIps() {
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) return;
        String text = String.join(System.lineSeparator(), selected.stream().map(HostResult::getIpString).toList());
        copyToClipboard(text);
    }

    private void copySelectedField(String fetcherId) {
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) return;
        List<String> vals = selected.stream()
                .map(h -> h.getValue(fetcherId))
                .filter(v -> v != null && !v.isEmpty() && !"[n/a]".equals(v))
                .toList();
        if (!vals.isEmpty()) {
            copyToClipboard(String.join(System.lineSeparator(), vals));
        }
    }

    private void copySelectedCompleteInfo() {
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) return;
        Map<String, String> labels = buildColumnLabelMap();
        List<String> lines = selected.stream()
                .map(h -> h.formatCompleteText(activeColumnIds, labels))
                .toList();
        copyToClipboard(String.join(System.lineSeparator(), lines));
    }

    private void openSelectedInBrowser(boolean preferHttps) {
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) return;
        HostResult host = selected.getFirst();
        String ip = host.getIpAddress().isIpv6() ? "[" + host.getIpString() + "]" : host.getIpString();

        String url;
        List<Integer> openPorts = host.getOpenPorts().stream().map(PortScanResult::port).toList();
        if (preferHttps) {
            int port = openPorts.contains(443) ? 443 : (openPorts.contains(8443) ? 8443 : 443);
            url = "https://" + ip + (port == 443 ? "" : ":" + port);
        } else {
            int port = openPorts.contains(80) ? 80 : (openPorts.contains(8080) ? 8080 : (openPorts.contains(8000) ? 8000 : 80));
            url = "http://" + ip + (port == 80 ? "" : ":" + port);
        }
        Program.launch(url);
    }

    private void openSelectedHostDetails() {
        List<HostResult> selected = getSelectedHosts();
        if (selected.isEmpty()) return;
        new HostDetailsDialog(shell, selected.getFirst(), fetcherRegistry, themeManager).open();
    }

    private void openNetworkMap() {
        new NetworkMapDialog(shell, resultsStore, fetcherRegistry, themeManager).open();
    }

    private void jumpToNext(HostStatus targetStatus) {
        if (visibleRows.isEmpty()) return;
        int startIdx = resultsTable.getSelectionIndex() + 1;
        for (int offset = 0; offset < visibleRows.size(); offset++) {
            int idx = (startIdx + offset) % visibleRows.size();
            HostResult row = visibleRows.get(idx);
            boolean match = switch (targetStatus) {
                case ALIVE_WITH_PORTS -> row.hasOpenPorts();
                case ALIVE -> row.isAlive();
                case DEAD -> !row.isAlive();
            };
            if (match) {
                resultsTable.setSelection(idx);
                resultsTable.showSelection();
                return;
            }
        }
    }

    private void openFindDialog() {
        String query = new FindDialog(shell, searchText.getText(), themeManager).open();
        if (query != null) {
            searchText.setText(query);
            if (!visibleRows.isEmpty()) {
                resultsTable.setSelection(0);
                resultsTable.showSelection();
            }
        }
    }

    private void openPreferences() {
        PreferencesDialog dlg = new PreferencesDialog(shell, settings, fetcherRegistry, themeManager);
        if (dlg.open()) {
            applySettingsToUi();
            try {
                settingsManager.save(settings);
            } catch (IOException ex) {
                showError("Failed to Save Preferences", ex.getMessage());
            }
        }
    }

    private void openPortSelectionDialog() {
        settings.portsExpression = portsText.getText().trim();
        settings.portScanEnabled = enablePortsCheck.getSelection();
        PortSelectionDialog dlg = new PortSelectionDialog(shell, settings, themeManager);
        if (dlg.open()) {
            portsText.setText(settings.portsExpression);
            enablePortsCheck.setSelection(settings.portScanEnabled);
            portsText.setEnabled(settings.portScanEnabled);
            try {
                settingsManager.save(settings);
            } catch (IOException ignored) {
            }
        }
    }

    private void openFetchersDialog() {
        saveCurrentColumnLayout();
        FetchersDialog dlg = new FetchersDialog(shell, settings, fetcherRegistry, themeManager);
        if (dlg.open()) {
            rebuildTableColumns();
            try {
                settingsManager.save(settings);
            } catch (IOException ignored) {
            }
        }
    }

    private void exportResults(boolean selectedOnly) {
        List<HostResult> toExport = selectedOnly ? getSelectedHosts() : visibleRows;
        if (toExport.isEmpty()) {
            showError("Nothing to Export", selectedOnly
                    ? "Select one or more rows first."
                    : "There are no scan results to export.");
            return;
        }

        FileDialog fd = new FileDialog(shell, SWT.SAVE);
        fd.setText(selectedOnly ? "Export Selected Entries" : "Export Scan Results");
        fd.setOverwrite(true);
        if ("TXT".equalsIgnoreCase(settings.defaultExportFormat)) {
            fd.setFilterNames(new String[]{ExportFormat.TXT.getFilterName(), ExportFormat.CSV.getFilterName()});
            fd.setFilterExtensions(new String[]{ExportFormat.TXT.getFilterExtension(), ExportFormat.CSV.getFilterExtension()});
            fd.setFileName("kagescan-results.txt");
        } else {
            fd.setFilterNames(new String[]{ExportFormat.CSV.getFilterName(), ExportFormat.TXT.getFilterName()});
            fd.setFilterExtensions(new String[]{ExportFormat.CSV.getFilterExtension(), ExportFormat.TXT.getFilterExtension()});
            fd.setFileName("kagescan-results.csv");
        }

        String chosen = fd.open();
        if (chosen == null) {
            return;
        }

        Path path = Path.of(chosen);
        Map<String, String> labels = buildColumnLabelMap();
        try {
            if (chosen.toLowerCase(Locale.ROOT).endsWith(".txt")) {
                exportManager.exportTxt(path, toExport, activeColumnIds, labels, currentRangeDescription, settings.exportIncludeHeaders);
            } else {
                exportManager.exportCsv(path, toExport, activeColumnIds, labels, settings.csvDelimiter, settings.exportIncludeHeaders);
            }
            statusSummaryLabel.setText("Exported " + toExport.size() + " host(s) to " + path.getFileName());
        } catch (IOException ex) {
            showError("Export Failed", "Could not write export file:\n" + ex.getMessage());
        }
    }

    private void saveSession() {
        List<HostResult> all = resultsStore.getAllResults();
        if (all.isEmpty()) {
            showError("Nothing to Save", "Run a scan before saving a scan session.");
            return;
        }
        FileDialog fd = new FileDialog(shell, SWT.SAVE);
        fd.setText("Save Scan Session");
        fd.setOverwrite(true);
        fd.setFilterNames(new String[]{ExportFormat.JSON_SESSION.getFilterName()});
        fd.setFilterExtensions(new String[]{ExportFormat.JSON_SESSION.getFilterExtension()});
        fd.setFileName("scan-session.kagescan.json");

        String chosen = fd.open();
        if (chosen == null) return;
        try {
            ScanSessionData data = ScanSessionData.fromResults(
                    currentRangeDescription,
                    startIpText.getText().trim(),
                    endIpText.getText().trim(),
                    portsText.getText().trim(),
                    all
            );
            exportManager.saveSession(Path.of(chosen), data);
            statusSummaryLabel.setText("Saved scan session (" + all.size() + " hosts) to " + Path.of(chosen).getFileName());
        } catch (IOException ex) {
            showError("Save Failed", ex.getMessage());
        }
    }

    private void openSavedSession() {
        if (scanEngine.isRunningOrPaused()) {
            showError("Scan Running", "Stop the current scan before loading a saved session.");
            return;
        }
        FileDialog fd = new FileDialog(shell, SWT.OPEN);
        fd.setText("Open Saved Scan Session");
        fd.setFilterNames(new String[]{ExportFormat.JSON_SESSION.getFilterName(), "All Files (*.*)"});
        fd.setFilterExtensions(new String[]{ExportFormat.JSON_SESSION.getFilterExtension(), "*.*"});

        String chosen = fd.open();
        if (chosen == null) return;
        try {
            ScanSessionData data = exportManager.loadSession(Path.of(chosen));
            List<HostResult> loaded = data.toHostResults();
            resultsStore.clear();
            resultsStore.putAll(loaded);
            if (!data.startIp.isBlank()) startIpText.setText(data.startIp);
            if (!data.endIp.isBlank()) endIpText.setText(data.endIp);
            if (!data.portsExpression.isBlank()) portsText.setText(data.portsExpression);
            currentRangeDescription = data.rangeDescription;
            refreshVisibleRows();
            updateHeaderStatPills();
            statusStateLabel.setText("Loaded session");
            statusSummaryLabel.setText("Loaded " + loaded.size() + " host(s) (Alive: "
                    + resultsStore.aliveCount() + ", Open Ports: " + resultsStore.openPortsHostCount() + ")");
            progressBar.setSelection(100);
        } catch (Exception ex) {
            showError("Open Session Failed", "Could not load scan session:\n" + ex.getMessage());
        }
    }

    private Map<String, String> buildColumnLabelMap() {
        Map<String, String> map = new LinkedHashMap<>();
        for (Fetcher f : fetcherRegistry.getAll()) {
            map.put(f.getId(), I18n.t(f.getI18nKey()));
        }
        return map;
    }

    private void showError(String title, String message) {
        MessageBox box = new MessageBox(shell, SWT.ICON_ERROR | SWT.OK);
        box.setText(title);
        box.setMessage(message == null ? "Unknown error." : message);
        box.open();
    }
}

