package com.pulseip.ui;

import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.net.LocalNetworkInfo;
import com.pulseip.net.NetworkUtils;
import com.pulseip.ports.PortScanResult;
import com.pulseip.results.HostResult;
import com.pulseip.results.ResultsStore;
import com.pulseip.settings.I18n;
import com.pulseip.settings.ThemeMode;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.FontData;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.ImageLoader;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.program.Program;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Combo;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Menu;
import org.eclipse.swt.widgets.MenuItem;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

public final class NetworkMapDialog extends Dialog {

    private static final class MapNode {
        final String ip;
        final String title;
        final String subtitle;
        final String pingLabel;
        final String portsLabel;
        final String deviceType;
        final HostResult hostResult;
        double worldX;
        double worldY;
        final int radius;

        MapNode(String ip, String title, String subtitle, String pingLabel, String portsLabel,
                String deviceType, HostResult hostResult, int radius) {
            this.ip = ip;
            this.title = title;
            this.subtitle = subtitle;
            this.pingLabel = pingLabel;
            this.portsLabel = portsLabel;
            this.deviceType = deviceType;
            this.hostResult = hostResult;
            this.radius = radius;
        }
    }

    private final ResultsStore resultsStore;
    private final FetcherRegistry fetcherRegistry;
    private final ThemeManager themeManager;

    private Shell shell;
    private Canvas canvas;
    private Combo modemSelector;
    private Label hoverInfoLabel;

    private String detectedGatewayIp;
    private String selectedModemIp;
    private String localIp;

    private final List<MapNode> nodes = new ArrayList<>();
    private MapNode modemNode;
    private MapNode hoveredNode;
    private MapNode selectedNode;

    private double zoom = 1.0;
    private double panX = 0.0;
    private double panY = 0.0;
    private boolean dragging = false;
    private int dragStartX;
    private int dragStartY;
    private double dragStartPanX;
    private double dragStartPanY;

    private Font boldFont;
    private Font smallFont;
    private Font titleFont;

    public NetworkMapDialog(Shell parent, ResultsStore resultsStore, FetcherRegistry fetcherRegistry, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.MAX | SWT.APPLICATION_MODAL);
        this.resultsStore = resultsStore;
        this.fetcherRegistry = fetcherRegistry;
        this.themeManager = themeManager;
    }

    public void open() {
        Display display = getParent().getDisplay();
        shell = new Shell(getParent(), getStyle());
        shell.setText(I18n.t("map.title"));
        shell.setSize(980, 680);
        shell.setMinimumSize(700, 480);
        GridLayout rootLayout = new GridLayout(1, false);
        rootLayout.marginWidth = 8;
        rootLayout.marginHeight = 8;
        rootLayout.verticalSpacing = 6;
        shell.setLayout(rootLayout);

        FontData baseFd = display.getSystemFont().getFontData()[0];
        boldFont = new Font(display, new FontData(baseFd.getName(), baseFd.getHeight(), SWT.BOLD));
        smallFont = new Font(display, new FontData(baseFd.getName(), Math.max(7, baseFd.getHeight() - 1), SWT.NORMAL));
        titleFont = new Font(display, new FontData(baseFd.getName(), baseFd.getHeight() + 1, SWT.BOLD));

        Optional<LocalNetworkInfo> primary = NetworkUtils.detectPrimaryLocalNetwork();
        localIp = primary.map(LocalNetworkInfo::localIp).orElse("");
        detectedGatewayIp = NetworkUtils.detectDefaultGateway().orElse("");
        selectedModemIp = detectedGatewayIp;

        Composite toolbar = new Composite(shell, SWT.NONE);
        GridLayout tbLayout = new GridLayout(8, false);
        tbLayout.marginWidth = 2;
        tbLayout.marginHeight = 2;
        tbLayout.horizontalSpacing = 8;
        toolbar.setLayout(tbLayout);
        toolbar.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Label modemLbl = new Label(toolbar, SWT.NONE);
        modemLbl.setText(I18n.t("map.modem") + ":");
        modemLbl.setFont(boldFont);

        modemSelector = new Combo(toolbar, SWT.DROP_DOWN | SWT.READ_ONLY);
        GridData msGd = new GridData(SWT.FILL, SWT.CENTER, true, false);
        msGd.minimumWidth = 190;
        modemSelector.setLayoutData(msGd);
        modemSelector.addListener(SWT.Selection, e -> {
            String text = modemSelector.getText();
            int space = text.indexOf(' ');
            selectedModemIp = space > 0 ? text.substring(0, space) : text;
            rebuildTopology();
            canvas.redraw();
        });

        Button zoomInBtn = new Button(toolbar, SWT.PUSH);
        zoomInBtn.setText(" + ");
        zoomInBtn.setToolTipText("Zoom In");
        zoomInBtn.addListener(SWT.Selection, e -> {
            zoom = Math.min(2.4, zoom * 1.15);
            canvas.redraw();
        });

        Button zoomOutBtn = new Button(toolbar, SWT.PUSH);
        zoomOutBtn.setText(" - ");
        zoomOutBtn.setToolTipText("Zoom Out");
        zoomOutBtn.addListener(SWT.Selection, e -> {
            zoom = Math.max(0.45, zoom / 1.15);
            canvas.redraw();
        });

        Button resetBtn = new Button(toolbar, SWT.PUSH);
        resetBtn.setText(I18n.t("map.resetView"));
        resetBtn.addListener(SWT.Selection, e -> {
            zoom = 1.0;
            panX = 0.0;
            panY = 0.0;
            canvas.redraw();
        });

        Button refreshBtn = new Button(toolbar, SWT.PUSH);
        refreshBtn.setText(I18n.t("map.refresh"));
        refreshBtn.addListener(SWT.Selection, e -> {
            populateModemSelector();
            rebuildTopology();
            canvas.redraw();
        });

        Button exportPngBtn = new Button(toolbar, SWT.PUSH);
        exportPngBtn.setText(I18n.t("map.exportPng"));
        exportPngBtn.addListener(SWT.Selection, e -> exportMapAsPng());

        Button closeBtn = new Button(toolbar, SWT.PUSH);
        closeBtn.setText("Close");
        closeBtn.addListener(SWT.Selection, e -> shell.close());

        canvas = new Canvas(shell, SWT.BORDER | SWT.DOUBLE_BUFFERED);
        canvas.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        Composite footer = new Composite(shell, SWT.BORDER);
        footer.setLayout(new GridLayout(1, false));
        footer.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        hoverInfoLabel = new Label(footer, SWT.NONE);
        hoverInfoLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        hoverInfoLabel.setText(I18n.t("map.subtitle") + " — Drag to pan, scroll to zoom, double-click a device for details.");

        populateModemSelector();
        rebuildTopology();
        attachCanvasInteractions();

        themeManager.applyTheme(themeManager.getCurrentMode(), shell);
        shell.addListener(SWT.Dispose, e -> {
            if (boldFont != null && !boldFont.isDisposed()) boldFont.dispose();
            if (smallFont != null && !smallFont.isDisposed()) smallFont.dispose();
            if (titleFont != null && !titleFont.isDisposed()) titleFont.dispose();
        });

        shell.open();
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
    }

    private void populateModemSelector() {
        List<HostResult> alive = getAliveHosts();
        modemSelector.removeAll();
        List<String> candidates = new ArrayList<>();

        if (detectedGatewayIp != null && !detectedGatewayIp.isBlank()) {
            candidates.add(detectedGatewayIp + " (Gateway)");
        }
        for (HostResult h : alive) {
            String ip = h.getIpString();
            if (ip.equals(detectedGatewayIp)) continue;
            String host = h.getHostname();
            String label = host.isEmpty() ? ip : ip + " (" + host + ")";
            candidates.add(label);
        }
        if (candidates.isEmpty()) {
            String fallback = localIp.isEmpty() ? "192.168.1.1" : inferDotOne(localIp);
            candidates.add(fallback + " (Router)");
            selectedModemIp = fallback;
        }

        int selectIdx = 0;
        for (int i = 0; i < candidates.size(); i++) {
            modemSelector.add(candidates.get(i));
            if (selectedModemIp != null && !selectedModemIp.isBlank() && candidates.get(i).startsWith(selectedModemIp + " ")) {
                selectIdx = i;
            } else if (candidates.get(i).equals(selectedModemIp)) {
                selectIdx = i;
            }
        }
        modemSelector.select(selectIdx);
        String chosen = modemSelector.getText();
        int sp = chosen.indexOf(' ');
        selectedModemIp = sp > 0 ? chosen.substring(0, sp) : chosen;
    }

    private List<HostResult> getAliveHosts() {
        return resultsStore.getAllResults().stream()
                .filter(HostResult::isAlive)
                .sorted(Comparator.comparing(HostResult::getIpAddress))
                .toList();
    }

    private void rebuildTopology() {
        nodes.clear();
        modemNode = null;
        hoveredNode = null;
        selectedNode = null;

        List<HostResult> alive = getAliveHosts();
        if (alive.isEmpty()) {
            return;
        }

        HostResult modemHost = null;
        List<HostResult> children = new ArrayList<>();
        for (HostResult h : alive) {
            if (h.getIpString().equals(selectedModemIp)) {
                modemHost = h;
            } else {
                children.add(h);
            }
        }

        String modemTitle = I18n.t("map.modem");
        String modemSub = selectedModemIp;
        String modemPorts = "";
        String modemPing = "";
        if (modemHost != null) {
            String hName = modemHost.getHostname();
            String vendor = modemHost.getValue(FetcherRegistry.ID_VENDOR);
            if (!hName.isEmpty()) modemTitle = truncate(hName, 22);
            else if (!vendor.isEmpty()) modemTitle = truncate(vendor, 22);
            modemPing = modemHost.getValue(FetcherRegistry.ID_PING);
            modemPorts = formatPortBadge(modemHost);
        }

        modemNode = new MapNode(
                selectedModemIp,
                modemTitle,
                modemSub,
                modemPing,
                modemPorts,
                "MODEM",
                modemHost,
                34
        );
        modemNode.worldX = 0;
        modemNode.worldY = 0;
        nodes.add(modemNode);

        int total = children.size();
        int maxPerInnerRing = 10;
        int ringIndex = 0;
        int placed = 0;

        while (placed < total) {
            int capacity = ringIndex == 0 ? Math.min(total - placed, maxPerInnerRing) : Math.min(total - placed, maxPerInnerRing + ringIndex * 8);
            double rx = (total <= 6 && ringIndex == 0) ? 265.0 : (275.0 + ringIndex * 185.0);
            double ry = (total <= 6 && ringIndex == 0) ? 175.0 : (195.0 + ringIndex * 145.0);
            double angleOffset = (ringIndex % 2 == 0) ? -Math.PI / 2.0 : (-Math.PI / 2.0 + Math.PI / Math.max(1, capacity));

            for (int i = 0; i < capacity; i++) {
                HostResult h = children.get(placed++);
                double angle = angleOffset + (2.0 * Math.PI * i) / capacity;

                String type = classifyDevice(h);
                String name = buildDeviceTitle(h, type);
                String vendor = h.getValue(FetcherRegistry.ID_VENDOR);
                String sub = vendor.isEmpty() ? h.getIpString() : h.getIpString() + " • " + truncate(vendor, 18);
                String ping = h.getValue(FetcherRegistry.ID_PING);
                String ports = formatPortBadge(h);

                MapNode node = new MapNode(h.getIpString(), name, sub, ping, ports, type, h, 24);
                node.worldX = Math.cos(angle) * rx;
                node.worldY = Math.sin(angle) * ry;
                nodes.add(node);
            }
            ringIndex++;
        }
    }

    private String classifyDevice(HostResult h) {
        if (h.getIpString().equals(localIp)) {
            return "THIS_PC";
        }
        String vendor = h.getValue(FetcherRegistry.ID_VENDOR).toLowerCase(Locale.ROOT);
        String info = h.getValue(FetcherRegistry.ID_INFO).toLowerCase(Locale.ROOT);
        if (vendor.contains("apple") || vendor.contains("samsung") || vendor.contains("xiaomi") || vendor.contains("huawei") || vendor.contains("google")) {
            return "MOBILE";
        }
        if (vendor.contains("espressif") || vendor.contains("raspberry") || vendor.contains("philips") || vendor.contains("sonos")
                || vendor.contains("epson") || vendor.contains("brother") || vendor.contains("canon") || vendor.contains("hikvision")) {
            return "IOT";
        }
        if (h.hasOpenPorts() || info.contains("windows") || info.contains("linux")) {
            return "SERVER";
        }
        return "DEVICE";
    }

    private String buildDeviceTitle(HostResult h, String type) {
        if ("THIS_PC".equals(type)) {
            String hn = h.getHostname();
            return hn.isEmpty() ? I18n.t("map.thisPc") : I18n.t("map.thisPc") + " (" + truncate(hn, 14) + ")";
        }
        String hn = h.getHostname();
        if (!hn.isEmpty()) {
            return truncate(hn, 20);
        }
        String nb = h.getValue(FetcherRegistry.ID_NETBIOS);
        if (!nb.isEmpty()) {
            return truncate(nb, 20);
        }
        return h.getIpString();
    }

    private static String formatPortBadge(HostResult h) {
        List<PortScanResult> open = h.getOpenPorts();
        if (open.isEmpty()) {
            return "";
        }
        String joined = open.stream().limit(4).map(p -> String.valueOf(p.port())).collect(Collectors.joining(","));
        return open.size() > 4 ? "Ports: " + joined + "+" : "Ports: " + joined;
    }

    private void attachCanvasInteractions() {
        canvas.addPaintListener(e -> drawScene(e.gc, canvas.getClientArea()));

        canvas.addListener(SWT.MouseWheel, e -> {
            double factor = e.count > 0 ? 1.12 : (1.0 / 1.12);
            zoom = Math.max(0.45, Math.min(2.5, zoom * factor));
            canvas.redraw();
        });

        canvas.addListener(SWT.MouseDown, e -> {
            if (e.button == 1) {
                MapNode hit = hitTest(e.x, e.y);
                selectedNode = hit;
                if (hit == null) {
                    dragging = true;
                    dragStartX = e.x;
                    dragStartY = e.y;
                    dragStartPanX = panX;
                    dragStartPanY = panY;
                } else {
                    updateHoverLabel(hit);
                }
                canvas.redraw();
            } else if (e.button == 3) {
                MapNode hit = hitTest(e.x, e.y);
                if (hit != null) {
                    selectedNode = hit;
                    canvas.redraw();
                    showNodeContextMenu(hit);
                }
            }
        });

        canvas.addListener(SWT.MouseUp, e -> dragging = false);

        canvas.addListener(SWT.MouseMove, e -> {
            if (dragging) {
                panX = dragStartPanX + (e.x - dragStartX);
                panY = dragStartPanY + (e.y - dragStartY);
                canvas.redraw();
                return;
            }
            MapNode hit = hitTest(e.x, e.y);
            if (hit != hoveredNode) {
                hoveredNode = hit;
                updateHoverLabel(hit);
                canvas.redraw();
            }
        });

        canvas.addListener(SWT.MouseDoubleClick, e -> {
            MapNode hit = hitTest(e.x, e.y);
            if (hit != null && hit.hostResult != null) {
                new HostDetailsDialog(shell, hit.hostResult, fetcherRegistry, themeManager).open();
            }
        });
    }

    private void showNodeContextMenu(MapNode node) {
        Menu menu = new Menu(canvas);

        if (node.hostResult != null) {
            MenuItem details = new MenuItem(menu, SWT.PUSH);
            details.setText(I18n.t("menu.commands.details"));
            details.addListener(SWT.Selection, e -> new HostDetailsDialog(shell, node.hostResult, fetcherRegistry, themeManager).open());
        }

        MenuItem copyIp = new MenuItem(menu, SWT.PUSH);
        copyIp.setText(I18n.t("menu.commands.copyIp") + " (" + node.ip + ")");
        copyIp.addListener(SWT.Selection, e -> {
            Clipboard cb = new Clipboard(shell.getDisplay());
            cb.setContents(new Object[]{node.ip}, new Transfer[]{TextTransfer.getInstance()});
            cb.dispose();
        });

        MenuItem openHttp = new MenuItem(menu, SWT.PUSH);
        openHttp.setText(I18n.t("menu.commands.openHttp"));
        openHttp.addListener(SWT.Selection, e -> Program.launch("http://" + node.ip));

        MenuItem openHttps = new MenuItem(menu, SWT.PUSH);
        openHttps.setText(I18n.t("menu.commands.openHttps"));
        openHttps.addListener(SWT.Selection, e -> Program.launch("https://" + node.ip));

        if (!"MODEM".equals(node.deviceType)) {
            new MenuItem(menu, SWT.SEPARATOR);
            MenuItem setModem = new MenuItem(menu, SWT.PUSH);
            setModem.setText("Set as Center Modem / Router");
            setModem.addListener(SWT.Selection, e -> {
                selectedModemIp = node.ip;
                populateModemSelector();
                rebuildTopology();
                canvas.redraw();
            });
        }

        menu.setVisible(true);
    }

    private void updateHoverLabel(MapNode node) {
        if (node == null) {
            int deviceCount = Math.max(0, nodes.size() - 1);
            hoverInfoLabel.setText("Modem/Router: " + selectedModemIp + "  |  Connected Alive Devices: " + deviceCount
                    + "  —  Drag to pan, scroll to zoom, double-click any device for full details.");
            return;
        }
        StringBuilder sb = new StringBuilder();
        sb.append(node.title).append("  [").append(node.ip).append("]");
        if (node.pingLabel != null && !node.pingLabel.isEmpty()) {
            sb.append("  |  Ping: ").append(node.pingLabel);
        }
        if (node.hostResult != null) {
            String mac = node.hostResult.getMacAddress();
            String vendor = node.hostResult.getValue(FetcherRegistry.ID_VENDOR);
            if (!mac.isEmpty()) sb.append("  |  MAC: ").append(mac);
            if (!vendor.isEmpty()) sb.append(" (").append(vendor).append(")");
            if (!node.portsLabel.isEmpty()) sb.append("  |  ").append(node.portsLabel);
        }
        hoverInfoLabel.setText(sb.toString());
    }

    private MapNode hitTest(int screenX, int screenY) {
        Rectangle area = canvas.getClientArea();
        double cx = area.width / 2.0 + panX;
        double cy = area.height / 2.0 + panY;

        for (int i = nodes.size() - 1; i >= 0; i--) {
            MapNode n = nodes.get(i);
            double sx = cx + n.worldX * zoom;
            double sy = cy + n.worldY * zoom;
            double dx = screenX - sx;
            double dy = screenY - sy;
            double hitR = (n.radius + 14) * zoom;
            if (dx * dx + dy * dy <= hitR * hitR) {
                return n;
            }
        }
        return null;
    }

    private void drawScene(GC gc, Rectangle area) {
        Display d = gc.getDevice() instanceof Display disp ? disp : shell.getDisplay();
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON);

        boolean dark = themeManager.getCurrentMode() != ThemeMode.LIGHT;

        Color bg = new Color(d, dark ? 18 : 246, dark ? 18 : 246, dark ? 20 : 247);
        Color grid = new Color(d, dark ? 34 : 228, dark ? 34 : 228, dark ? 38 : 231);
        Color lineColor = new Color(d, dark ? 100 : 155, dark ? 100 : 155, dark ? 108 : 162);
        Color lineActive = new Color(d, dark ? 255 : 17, dark ? 255 : 17, dark ? 255 : 19);
        Color modemFill = new Color(d, 17, 17, 19);
        Color modemGlow = new Color(d, dark ? 161 : 82, dark ? 161 : 82, dark ? 170 : 91);
        Color pcFill = new Color(d, 39, 39, 42);
        Color serverFill = new Color(d, 63, 63, 70);
        Color mobileFill = new Color(d, 82, 82, 91);
        Color iotFill = new Color(d, 113, 113, 122);
        Color defaultFill = new Color(d, 90, 90, 98);
        Color cardBg = new Color(d, dark ? 28 : 255, dark ? 28 : 255, dark ? 31 : 255);
        Color cardBorder = new Color(d, dark ? 63 : 212, dark ? 63 : 212, dark ? 70 : 216);
        Color textPrimary = new Color(d, dark ? 244 : 17, dark ? 244 : 17, dark ? 245 : 19);
        Color textMuted = new Color(d, dark ? 161 : 113, dark ? 161 : 113, dark ? 170 : 122);
        Color pillBg = new Color(d, dark ? 44 : 240, dark ? 44 : 240, dark ? 48 : 242);
        Color pillFg = new Color(d, dark ? 244 : 24, dark ? 244 : 24, dark ? 245 : 27);
        Color white = d.getSystemColor(SWT.COLOR_WHITE);

        try {

            gc.setBackground(bg);
            gc.fillRectangle(area);

            gc.setForeground(grid);
            gc.setLineWidth(1);
            int step = Math.max(24, (int) Math.round(36 * zoom));
            int ox = ((int) Math.round(panX)) % step;
            int oy = ((int) Math.round(panY)) % step;
            for (int x = ox; x < area.width; x += step) {
                gc.drawLine(x, 0, x, area.height);
            }
            for (int y = oy; y < area.height; y += step) {
                gc.drawLine(0, y, area.width, y);
            }

            if (nodes.isEmpty() || modemNode == null) {
                gc.setFont(titleFont);
                gc.setForeground(textMuted);
                String msg = I18n.t("map.empty");
                Point ext = gc.textExtent(msg);
                gc.drawText(msg, Math.max(20, (area.width - ext.x) / 2), (area.height - ext.y) / 2, true);
                return;
            }

            double cx = area.width / 2.0 + panX;
            double cy = area.height / 2.0 + panY;

            gc.setForeground(grid);
            gc.setLineStyle(SWT.LINE_DASH);
            for (int r = 180; r <= 540; r += 165) {
                int sr = (int) Math.round(r * zoom);
                gc.drawOval((int) Math.round(cx - sr), (int) Math.round(cy - sr), sr * 2, sr * 2);
            }
            gc.setLineStyle(SWT.LINE_SOLID);

            int mx = (int) Math.round(cx + modemNode.worldX * zoom);
            int my = (int) Math.round(cy + modemNode.worldY * zoom);

            for (MapNode n : nodes) {
                if (n == modemNode) continue;
                int nx = (int) Math.round(cx + n.worldX * zoom);
                int ny = (int) Math.round(cy + n.worldY * zoom);
                boolean highlighted = (n == hoveredNode || n == selectedNode);

                gc.setForeground(highlighted ? lineActive : lineColor);
                gc.setLineWidth(highlighted ? 3 : 2);
                gc.drawLine(mx, my, nx, ny);

                if (n.pingLabel != null && !n.pingLabel.isEmpty() && !"[n/a]".equals(n.pingLabel)) {
                    double t = (n.worldY > 60) ? 0.68 : 0.52;
                    int midX = (int) Math.round(mx + (nx - mx) * t);
                    int midY = (int) Math.round(my + (ny - my) * t);
                    gc.setFont(smallFont);
                    Point pe = gc.textExtent(n.pingLabel);
                    int bw = pe.x + 10;
                    int bh = pe.y + 4;
                    gc.setBackground(cardBg);
                    gc.fillRoundRectangle(midX - bw / 2, midY - bh / 2, bw, bh, 8, 8);
                    gc.setForeground(highlighted ? lineActive : cardBorder);
                    gc.setLineWidth(1);
                    gc.drawRoundRectangle(midX - bw / 2, midY - bh / 2, bw, bh, 8, 8);
                    gc.setForeground(textMuted);
                    gc.drawText(n.pingLabel, midX - pe.x / 2, midY - pe.y / 2, true);
                }
            }

            for (MapNode n : nodes) {
                int sx = (int) Math.round(cx + n.worldX * zoom);
                int sy = (int) Math.round(cy + n.worldY * zoom);
                int r = Math.max(14, (int) Math.round(n.radius * zoom));
                boolean highlighted = (n == hoveredNode || n == selectedNode);

                Color fill = switch (n.deviceType) {
                    case "MODEM" -> modemFill;
                    case "THIS_PC" -> pcFill;
                    case "SERVER" -> serverFill;
                    case "MOBILE" -> mobileFill;
                    case "IOT" -> iotFill;
                    default -> defaultFill;
                };

                if ("MODEM".equals(n.deviceType) || highlighted) {
                    gc.setForeground(highlighted ? lineActive : modemGlow);
                    gc.setLineWidth(highlighted ? 3 : 2);
                    gc.drawOval(sx - r - 5, sy - r - 5, (r + 5) * 2, (r + 5) * 2);
                }

                gc.setBackground(fill);
                gc.fillOval(sx - r, sy - r, r * 2, r * 2);
                gc.setForeground(white);
                gc.setLineWidth(2);
                gc.drawOval(sx - r, sy - r, r * 2, r * 2);

                drawDeviceGlyph(gc, n.deviceType, sx, sy, r, white);

                gc.setFont(boldFont);
                Point tExt = gc.textExtent(n.title);
                gc.setFont(smallFont);
                Point sExt = gc.textExtent(n.subtitle);
                Point pExt = n.portsLabel.isEmpty() ? new Point(0, 0) : gc.textExtent(n.portsLabel);

                int cardW = Math.max(tExt.x, Math.max(sExt.x, pExt.x)) + 16;
                int cardH = tExt.y + sExt.y + (n.portsLabel.isEmpty() ? 10 : pExt.y + 14);
                int cardX = sx - cardW / 2;

                boolean placeAbove = !"MODEM".equals(n.deviceType) && n.worldY < -70;
                int cardY = placeAbove ? (sy - r - cardH - 8) : (sy + r + 8);

                gc.setBackground(cardBg);
                gc.fillRoundRectangle(cardX, cardY, cardW, cardH, 8, 8);
                gc.setForeground(highlighted ? lineActive : cardBorder);
                gc.setLineWidth(highlighted ? 2 : 1);
                gc.drawRoundRectangle(cardX, cardY, cardW, cardH, 8, 8);

                gc.setFont(boldFont);
                gc.setForeground(textPrimary);
                gc.drawText(n.title, sx - tExt.x / 2, cardY + 4, true);

                gc.setFont(smallFont);
                gc.setForeground(textMuted);
                gc.drawText(n.subtitle, sx - sExt.x / 2, cardY + 4 + tExt.y, true);

                if (!n.portsLabel.isEmpty()) {
                    int py = cardY + 6 + tExt.y + sExt.y;
                    int pw = pExt.x + 10;
                    gc.setBackground(pillBg);
                    gc.fillRoundRectangle(sx - pw / 2, py, pw, pExt.y + 3, 6, 6);
                    gc.setForeground(pillFg);
                    gc.drawText(n.portsLabel, sx - pExt.x / 2, py + 1, true);
                }
            }

            gc.setFont(titleFont);
            gc.setForeground(textPrimary);
            gc.drawText("Kagescan IP Scan — Network Map", 14, 10, true);
            gc.setFont(smallFont);
            gc.setForeground(textMuted);
            gc.drawText("Modem/Router + " + Math.max(0, nodes.size() - 1) + " connected device(s)", 14, 30, true);

        } finally {
            bg.dispose();
            grid.dispose();
            lineColor.dispose();
            lineActive.dispose();
            modemFill.dispose();
            modemGlow.dispose();
            pcFill.dispose();
            serverFill.dispose();
            mobileFill.dispose();
            iotFill.dispose();
            defaultFill.dispose();
            cardBg.dispose();
            cardBorder.dispose();
            textPrimary.dispose();
            textMuted.dispose();
            pillBg.dispose();
            pillFg.dispose();
        }
    }

    private static void drawDeviceGlyph(GC gc, String type, int cx, int cy, int r, Color fg) {
        gc.setForeground(fg);
        gc.setBackground(fg);
        gc.setLineWidth(Math.max(1, r / 12));
        int s = Math.max(6, r / 2);

        switch (type) {
            case "MODEM" -> {

                gc.drawRoundRectangle(cx - s, cy, s * 2, (int) (s * 0.75), 4, 4);
                gc.drawLine(cx - s / 2, cy, cx - s / 2, cy - s / 2);
                gc.drawLine(cx + s / 2, cy, cx + s / 2, cy - s / 2);
                gc.drawArc(cx - s / 2, cy - s, s, s, 35, 110);
                gc.fillOval(cx - s + 4, cy + s / 3, 3, 3);
                gc.fillOval(cx - s + 10, cy + s / 3, 3, 3);
            }
            case "THIS_PC", "SERVER" -> {

                gc.drawRoundRectangle(cx - s, cy - (int) (s * 0.7), s * 2, (int) (s * 1.25), 3, 3);
                gc.drawLine(cx, cy + (int) (s * 0.55), cx, cy + (int) (s * 0.85));
                gc.drawLine(cx - s / 2, cy + (int) (s * 0.85), cx + s / 2, cy + (int) (s * 0.85));
            }
            case "MOBILE" -> {

                int mw = Math.max(8, (int) (s * 0.95));
                int mh = (int) (s * 1.5);
                gc.drawRoundRectangle(cx - mw / 2, cy - mh / 2, mw, mh, 4, 4);
                gc.fillOval(cx - 1, cy + mh / 2 - 4, 3, 3);
            }
            case "IOT" -> {

                gc.drawOval(cx - s / 2, cy - s / 2, s, s);
                gc.drawLine(cx, cy - s, cx, cy - s / 2);
                gc.drawLine(cx, cy + s / 2, cx, cy + s);
                gc.drawLine(cx - s, cy, cx - s / 2, cy);
                gc.drawLine(cx + s / 2, cy, cx + s, cy);
            }
            default -> {

                gc.drawRoundRectangle(cx - s + 2, cy - s / 2, (s - 2) * 2, s, 4, 4);
            }
        }
    }

    private void exportMapAsPng() {
        FileDialog fd = new FileDialog(shell, SWT.SAVE);
        fd.setText("Save Network Map Image");
        fd.setOverwrite(true);
        fd.setFilterNames(new String[]{"PNG Image (*.png)"});
        fd.setFilterExtensions(new String[]{"*.png"});
        fd.setFileName("kagescan-network-map.png");
        String path = fd.open();
        if (path == null) return;

        Rectangle area = canvas.getClientArea();
        int width = Math.max(900, area.width);
        int height = Math.max(600, area.height);
        Image img = new Image(shell.getDisplay(), width, height);
        GC gc = new GC(img);
        try {
            drawScene(gc, new Rectangle(0, 0, width, height));
            ImageLoader loader = new ImageLoader();
            loader.data = new ImageData[]{img.getImageData()};
            loader.save(path, SWT.IMAGE_PNG);
            hoverInfoLabel.setText("Saved network topology image to " + path);
        } catch (Exception ex) {
            MessageBox box = new MessageBox(shell, SWT.ICON_ERROR | SWT.OK);
            box.setText("Export Failed");
            box.setMessage(ex.getMessage());
            box.open();
        } finally {
            gc.dispose();
            img.dispose();
        }
    }

    private static String inferDotOne(String ip) {
        int lastDot = ip.lastIndexOf('.');
        return lastDot > 0 ? ip.substring(0, lastDot + 1) + "1" : "192.168.1.1";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}

