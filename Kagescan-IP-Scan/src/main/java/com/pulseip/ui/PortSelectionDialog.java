package com.pulseip.ui;

import com.pulseip.ports.PortSpec;
import com.pulseip.settings.AppSettings;
import com.pulseip.settings.I18n;
import com.pulseip.settings.PortPreset;
import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Group;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.List;
import org.eclipse.swt.widgets.MessageBox;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Spinner;
import org.eclipse.swt.widgets.Text;

import java.util.ArrayList;

public final class PortSelectionDialog extends Dialog {

    private final AppSettings settings;
    private final ThemeManager themeManager;
    private boolean confirmed = false;

    public PortSelectionDialog(Shell parent, AppSettings settings, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.RESIZE | SWT.APPLICATION_MODAL);
        this.settings = settings;
        this.themeManager = themeManager;
    }

    public boolean open() {
        Shell shell = new Shell(getParent(), getStyle());
        shell.setText(I18n.t("ports.title"));
        shell.setLayout(new GridLayout(1, false));
        shell.setSize(620, 520);

        Button enablePortsCheck = new Button(shell, SWT.CHECK);
        enablePortsCheck.setText("Enable TCP Port Scanning");
        enablePortsCheck.setSelection(settings.portScanEnabled);

        Group specGroup = new Group(shell, SWT.NONE);
        specGroup.setText("Ports & Port Ranges (1-65535)");
        specGroup.setLayout(new GridLayout(2, false));
        specGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, false));

        Label helpLabel = new Label(specGroup, SWT.WRAP);
        helpLabel.setText("Enter individual ports and/or ranges separated by commas (e.g. 21-22,23,25,80,443,445,3389,5800,5900). Duplicates are automatically removed.");
        GridData helpGd = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
        helpGd.widthHint = 560;
        helpLabel.setLayoutData(helpGd);

        Text portsText = new Text(specGroup, SWT.BORDER | SWT.MULTI | SWT.WRAP | SWT.V_SCROLL);
        portsText.setText(settings.portsExpression);
        GridData portsGd = new GridData(SWT.FILL, SWT.FILL, true, false, 2, 1);
        portsGd.heightHint = 64;
        portsText.setLayoutData(portsGd);

        Label statusLabel = new Label(specGroup, SWT.WRAP);
        statusLabel.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        Label warningLabel = new Label(specGroup, SWT.WRAP);
        GridData warnGd = new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1);
        warnGd.exclude = true;
        warningLabel.setLayoutData(warnGd);
        warningLabel.setBackground(themeManager.getWarningBg());
        warningLabel.setForeground(themeManager.getWarningFg());

        Composite timeoutRow = new Composite(specGroup, SWT.NONE);
        timeoutRow.setLayout(new GridLayout(4, false));
        timeoutRow.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        new Label(timeoutRow, SWT.NONE).setText("Port Connect Timeout (ms):");
        Spinner timeoutSpinner = new Spinner(timeoutRow, SWT.BORDER);
        timeoutSpinner.setMinimum(50);
        timeoutSpinner.setMaximum(15000);
        timeoutSpinner.setIncrement(50);
        timeoutSpinner.setSelection(settings.portTimeoutMs);

        Button normalizeBtn = new Button(timeoutRow, SWT.PUSH);
        normalizeBtn.setText("Deduplicate & Format");

        Button resetDefaultBtn = new Button(timeoutRow, SWT.PUSH);
        resetDefaultBtn.setText("Reset Default Ports");

        Group presetsGroup = new Group(shell, SWT.NONE);
        presetsGroup.setText("Saved Port Lists");
        presetsGroup.setLayout(new GridLayout(2, false));
        presetsGroup.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        List presetsList = new List(presetsGroup, SWT.BORDER | SWT.SINGLE | SWT.V_SCROLL);
        presetsList.setLayoutData(new GridData(SWT.FILL, SWT.FILL, true, true));

        java.util.List<PortPreset> workingPresets = new ArrayList<>();
        for (PortPreset p : settings.savedPortPresets) {
            workingPresets.add(new PortPreset(p.name, p.portsExpression));
        }

        Runnable refreshPresetsList = () -> {
            presetsList.removeAll();
            for (PortPreset p : workingPresets) {
                presetsList.add(p.name + "  [" + p.portsExpression + "]");
            }
        };
        refreshPresetsList.run();

        Composite presetActions = new Composite(presetsGroup, SWT.NONE);
        presetActions.setLayout(new GridLayout(1, false));
        presetActions.setLayoutData(new GridData(SWT.FILL, SWT.TOP, false, false));

        Button applyPresetBtn = new Button(presetActions, SWT.PUSH);
        applyPresetBtn.setText("Apply Selected");
        applyPresetBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Button deletePresetBtn = new Button(presetActions, SWT.PUSH);
        deletePresetBtn.setText("Delete Selected");
        deletePresetBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        new Label(presetsGroup, SWT.NONE).setText("Save current list as preset name:");
        new Label(presetsGroup, SWT.NONE);

        Text presetNameText = new Text(presetsGroup, SWT.BORDER);
        presetNameText.setMessage("e.g. Internal Web & Admin");
        presetNameText.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        Button savePresetBtn = new Button(presetsGroup, SWT.PUSH);
        savePresetBtn.setText("Save Preset");
        savePresetBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, false, false));

        Runnable validatePorts = () -> {
            String raw = portsText.getText();
            try {
                PortSpec spec = PortSpec.parse(raw);
                statusLabel.setText("Valid: " + spec.count() + " unique port(s) — Normalized: "
                        + (spec.getNormalizedExpression().length() > 80
                        ? spec.getNormalizedExpression().substring(0, 80) + "..."
                        : spec.getNormalizedExpression()));
                boolean isLarge = spec.isLargeRange(settings.largePortWarningThreshold);
                warnGd.exclude = !isLarge;
                warningLabel.setVisible(isLarge);
                if (isLarge) {
                    warningLabel.setText(I18n.t("ports.warning.large", spec.count()));
                }
            } catch (IllegalArgumentException ex) {
                statusLabel.setText("Invalid: " + ex.getMessage());
                warnGd.exclude = true;
                warningLabel.setVisible(false);
            }
            specGroup.layout(true, true);
            shell.layout(true, true);
        };

        portsText.addModifyListener(e -> validatePorts.run());
        validatePorts.run();

        normalizeBtn.addListener(SWT.Selection, e -> {
            try {
                PortSpec spec = PortSpec.parse(portsText.getText());
                portsText.setText(spec.getNormalizedExpression());
            } catch (IllegalArgumentException ex) {
                showError(shell, ex.getMessage());
            }
        });

        resetDefaultBtn.addListener(SWT.Selection, e -> portsText.setText(PortSpec.DEFAULT_PORTS));

        applyPresetBtn.addListener(SWT.Selection, e -> {
            int idx = presetsList.getSelectionIndex();
            if (idx >= 0 && idx < workingPresets.size()) {
                portsText.setText(workingPresets.get(idx).portsExpression);
            }
        });

        presetsList.addListener(SWT.MouseDoubleClick, e -> {
            int idx = presetsList.getSelectionIndex();
            if (idx >= 0 && idx < workingPresets.size()) {
                portsText.setText(workingPresets.get(idx).portsExpression);
            }
        });

        deletePresetBtn.addListener(SWT.Selection, e -> {
            int idx = presetsList.getSelectionIndex();
            if (idx >= 0 && idx < workingPresets.size()) {
                workingPresets.remove(idx);
                refreshPresetsList.run();
            }
        });

        savePresetBtn.addListener(SWT.Selection, e -> {
            String name = presetNameText.getText().trim();
            if (name.isEmpty()) {
                showError(shell, "Enter a preset name first.");
                return;
            }
            try {
                PortSpec spec = PortSpec.parse(portsText.getText());
                if (spec.isEmpty()) {
                    showError(shell, "Port list cannot be empty.");
                    return;
                }
                workingPresets.removeIf(p -> p.name.equalsIgnoreCase(name));
                workingPresets.add(new PortPreset(name, spec.getNormalizedExpression()));
                presetNameText.setText("");
                refreshPresetsList.run();
            } catch (IllegalArgumentException ex) {
                showError(shell, ex.getMessage());
            }
        });

        Composite btnBar = new Composite(shell, SWT.NONE);
        btnBar.setLayout(new GridLayout(2, true));
        btnBar.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false));

        Button okBtn = new Button(btnBar, SWT.PUSH);
        okBtn.setText("OK");
        okBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        shell.setDefaultButton(okBtn);

        Button cancelBtn = new Button(btnBar, SWT.PUSH);
        cancelBtn.setText("Cancel");
        cancelBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        okBtn.addListener(SWT.Selection, e -> {
            try {
                PortSpec spec = PortSpec.parse(portsText.getText());
                settings.portScanEnabled = enablePortsCheck.getSelection();
                settings.portsExpression = spec.getNormalizedExpression();
                settings.portTimeoutMs = timeoutSpinner.getSelection();
                settings.savedPortPresets = new ArrayList<>(workingPresets);
                confirmed = true;
                shell.close();
            } catch (IllegalArgumentException ex) {
                showError(shell, ex.getMessage());
            }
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

    private static void showError(Shell shell, String msg) {
        MessageBox box = new MessageBox(shell, SWT.ICON_ERROR | SWT.OK);
        box.setText("Invalid Port Configuration");
        box.setMessage(msg);
        box.open();
    }
}

