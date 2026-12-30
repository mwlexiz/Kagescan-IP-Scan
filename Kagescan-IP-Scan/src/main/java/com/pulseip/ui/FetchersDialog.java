package com.pulseip.ui;

import com.pulseip.fetchers.Fetcher;
import com.pulseip.fetchers.FetcherRegistry;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.TableColumn;
import org.eclipse.swt.widgets.TableItem;

import java.util.ArrayList;
import java.util.List;

public final class FetchersDialog extends Dialog {

    private final AppSettings settings;
    private final FetcherRegistry registry;
    private final ThemeManager themeManager;
    private boolean confirmed = false;

    public FetchersDialog(Shell parent, AppSettings settings, FetcherRegistry registry, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.APPLICATION_MODAL);
        this.settings = settings;
        this.registry = registry;
        this.themeManager = themeManager;
    }

    public boolean open() {
        Shell shell = new Shell(getParent(), getStyle());
        shell.setText("Fetchers & Columns");
        shell.setLayout(new GridLayout(2, false));
        shell.setSize(480, 420);

        Label info = new Label(shell, SWT.WRAP);
        info.setText("Check the fetchers you want to run and display as columns. Use Move Up / Move Down to change column order.");
        info.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        Table table = new Table(shell, SWT.BORDER | SWT.CHECK | SWT.FULL_SELECTION | SWT.SINGLE);
        table.setHeaderVisible(true);
        table.setLinesVisible(true);
        table.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        TableColumn nameCol = new TableColumn(table, SWT.LEFT);
        nameCol.setText("Fetcher / Column");
        nameCol.setWidth(210);

        TableColumn reqCol = new TableColumn(table, SWT.LEFT);
        reqCol.setText("Type");
        reqCol.setWidth(110);

        List<Fetcher> ordered = new ArrayList<>();
        for (String id : settings.columnOrder) {
            registry.get(id).ifPresent(ordered::add);
        }
        for (Fetcher f : registry.getAll()) {
            if (!ordered.contains(f)) {
                ordered.add(f);
            }
        }

        List<String> enabled = new ArrayList<>(settings.enabledFetcherIds);

        Runnable populate = () -> {
            table.removeAll();
            for (Fetcher f : ordered) {
                TableItem item = new TableItem(table, SWT.NONE);
                item.setData(f);
                item.setText(0, I18n.t(f.getI18nKey()));
                item.setText(1, f.isRequired() ? "Required" : "Optional");
                item.setChecked(f.isRequired() || enabled.contains(f.getId()));
            }
        };
        populate.run();

        table.addListener(SWT.Selection, e -> {
            if (e.detail == SWT.CHECK && e.item instanceof TableItem item) {
                Fetcher f = (Fetcher) item.getData();
                if (f.isRequired()) {
                    item.setChecked(true);
                } else {
                    if (item.getChecked()) {
                        if (!enabled.contains(f.getId())) enabled.add(f.getId());
                    } else {
                        enabled.remove(f.getId());
                    }
                }
            }
        });

        Composite sideBtns = new Composite(shell, SWT.NONE);
        sideBtns.setLayout(new GridLayout(1, false));
        sideBtns.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));

        Button upBtn = new Button(sideBtns, SWT.PUSH);
        upBtn.setText("Move Up");
        upBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Button downBtn = new Button(sideBtns, SWT.PUSH);
        downBtn.setText("Move Down");
        downBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Button defaultsBtn = new Button(sideBtns, SWT.PUSH);
        defaultsBtn.setText("Reset Defaults");
        defaultsBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        upBtn.addListener(SWT.Selection, e -> {
            int idx = table.getSelectionIndex();
            if (idx > 0) {
                Fetcher f = ordered.remove(idx);
                ordered.add(idx - 1, f);
                populate.run();
                table.setSelection(idx - 1);
            }
        });

        downBtn.addListener(SWT.Selection, e -> {
            int idx = table.getSelectionIndex();
            if (idx >= 0 && idx < ordered.size() - 1) {
                Fetcher f = ordered.remove(idx);
                ordered.add(idx + 1, f);
                populate.run();
                table.setSelection(idx + 1);
            }
        });

        defaultsBtn.addListener(SWT.Selection, e -> {
            ordered.clear();
            ordered.addAll(registry.getAll());
            enabled.clear();
            enabled.addAll(registry.getDefaultFetcherIds());
            populate.run();
        });

        Composite btnBar = new Composite(shell, SWT.NONE);
        btnBar.setLayout(new GridLayout(2, true));
        btnBar.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false, 2, 1));

        Button okBtn = new Button(btnBar, SWT.PUSH);
        okBtn.setText("OK");
        okBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        shell.setDefaultButton(okBtn);

        Button cancelBtn = new Button(btnBar, SWT.PUSH);
        cancelBtn.setText("Cancel");
        cancelBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        okBtn.addListener(SWT.Selection, e -> {
            List<String> newOrder = new ArrayList<>();
            List<String> newEnabled = new ArrayList<>();
            for (TableItem item : table.getItems()) {
                Fetcher f = (Fetcher) item.getData();
                newOrder.add(f.getId());
                if (f.isRequired() || item.getChecked()) {
                    newEnabled.add(f.getId());
                }
            }
            settings.columnOrder = newOrder;
            settings.enabledFetcherIds = newEnabled;
            confirmed = true;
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
        return confirmed;
    }
}

