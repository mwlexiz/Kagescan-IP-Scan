package com.pulseip.ui;

import com.pulseip.fetchers.Fetcher;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.ports.PortScanResult;
import com.pulseip.results.HostResult;
import com.pulseip.settings.I18n;
import org.eclipse.swt.SWT;
import org.eclipse.swt.dnd.Clipboard;
import org.eclipse.swt.dnd.TextTransfer;
import org.eclipse.swt.dnd.Transfer;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;

public final class HostDetailsDialog extends Dialog {

    private final HostResult host;
    private final FetcherRegistry registry;
    private final ThemeManager themeManager;

    public HostDetailsDialog(Shell parent, HostResult host, FetcherRegistry registry, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.APPLICATION_MODAL);
        this.host = host;
        this.registry = registry;
        this.themeManager = themeManager;
    }

    public void open() {
        Shell shell = new Shell(getParent(), getStyle());
        shell.setText("Host Details — " + host.getIpString());
        shell.setLayout(new GridLayout(1, false));
        shell.setSize(580, 520);

        Group infoGroup = new Group(shell, SWT.NONE);
        infoGroup.setText("Host Information");
        infoGroup.setLayout(new GridLayout(1, false));
        infoGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        Table infoTable = new Table(infoGroup, SWT.BORDER | SWT.FULL_SELECTION);
        infoTable.setHeaderVisible(true);
        infoTable.setLinesVisible(true);
        infoTable.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        TableColumn keyCol = new TableColumn(infoTable, SWT.LEFT);
        keyCol.setText("Property");
        keyCol.setWidth(160);

        TableColumn valCol = new TableColumn(infoTable, SWT.LEFT);
        valCol.setText("Value");
        valCol.setWidth(370);

        addRow(infoTable, "Status", host.getStatus().name());
        for (Fetcher f : registry.getAll()) {
            String v = host.getValue(f.getId());
            if (!v.isEmpty()) {
                addRow(infoTable, I18n.t(f.getI18nKey()), v);
            }
        }
        if (host.getPingResult() != null) {
            addRow(infoTable, "Detection Method", host.getPingResult().methodUsed());
            if (host.getPingResult().ttl() != null) {
                addRow(infoTable, "TTL", String.valueOf(host.getPingResult().ttl()));
            }
        }

        Group portsGroup = new Group(shell, SWT.NONE);
        portsGroup.setText("Scanned TCP Ports (" + host.getPortResults().size() + ")");
        portsGroup.setLayout(new GridLayout(1, false));
        portsGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        Table portsTable = new Table(portsGroup, SWT.BORDER | SWT.FULL_SELECTION);
        portsTable.setHeaderVisible(true);
        portsTable.setLinesVisible(true);
        portsTable.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        String[] pHeaders = {"Port", "Status", "Service", "Latency"};
        int[] pWidths = {80, 110, 180, 100};
        for (int i = 0; i < pHeaders.length; i++) {
            TableColumn c = new TableColumn(portsTable, SWT.LEFT);
            c.setText(pHeaders[i]);
            c.setWidth(pWidths[i]);
        }

        for (PortScanResult pr : host.getPortResults()) {
            TableItem item = new TableItem(portsTable, SWT.NONE);
            item.setText(0, String.valueOf(pr.port()));
            item.setText(1, pr.status().name());
            item.setText(2, pr.serviceName());
            item.setText(3, pr.latencyMs() + " ms");
        }

        Composite btnBar = new Composite(shell, SWT.NONE);
        btnBar.setLayout(new GridLayout(2, false));
        btnBar.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));

        Button copyAllBtn = new Button(btnBar, SWT.PUSH);
        copyAllBtn.setText("Copy Summary");
        copyAllBtn.addListener(SWT.Selection, e -> {
            StringBuilder sb = new StringBuilder();
            for (TableItem it : infoTable.getItems()) {
                sb.append(it.getText(0)).append(": ").append(it.getText(1)).append('\n');
            }
            Clipboard cb = new Clipboard(shell.getDisplay());
            cb.setContents(new Object[]{sb.toString()}, new Transfer[]{TextTransfer.getInstance()});
            cb.dispose();
        });

        Button closeBtn = new Button(btnBar, SWT.PUSH);
        closeBtn.setText("Close");
        shell.setDefaultButton(closeBtn);
        closeBtn.addListener(SWT.Selection, e -> shell.close());

        themeManager.applyTheme(themeManager.getCurrentMode(), shell);
        shell.open();
        Display display = getParent().getDisplay();
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
    }

    private static void addRow(Table table, String key, String value) {
        TableItem item = new TableItem(table, SWT.NONE);
        item.setText(0, key);
        item.setText(1, value == null ? "" : value);
    }
}

