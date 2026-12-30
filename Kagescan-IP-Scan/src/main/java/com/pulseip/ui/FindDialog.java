package com.pulseip.ui;

import org.eclipse.swt.SWT;
import org.eclipse.swt.layout.GridData;
import org.eclipse.swt.layout.GridLayout;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Dialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.swt.widgets.Text;

public final class FindDialog extends Dialog {

    private final ThemeManager themeManager;
    private final String initialQuery;
    private String result;

    public FindDialog(Shell parent, String initialQuery, ThemeManager themeManager) {
        super(parent, SWT.DIALOG_TRIM | SWT.APPLICATION_MODAL);
        this.initialQuery = initialQuery == null ? "" : initialQuery;
        this.themeManager = themeManager;
    }

    public String open() {
        Shell shell = new Shell(getParent(), getStyle());
        shell.setText("Find IP / Host");
        shell.setLayout(new GridLayout(2, false));
        shell.setSize(380, 145);

        new Label(shell, SWT.NONE).setText("Search text (IP, hostname, MAC, port):");
        new Label(shell, SWT.NONE);

        Text input = new Text(shell, SWT.BORDER);
        input.setText(initialQuery);
        input.selectAll();
        input.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false, 2, 1));

        Composite btns = new Composite(shell, SWT.NONE);
        btns.setLayout(new GridLayout(2, true));
        btns.setLayoutData(new GridData(SWT.END, SWT.CENTER, true, false, 2, 1));

        Button findBtn = new Button(btns, SWT.PUSH);
        findBtn.setText("Find");
        findBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));
        shell.setDefaultButton(findBtn);

        Button cancelBtn = new Button(btns, SWT.PUSH);
        cancelBtn.setText("Cancel");
        cancelBtn.setLayoutData(new GridData(SWT.FILL, SWT.CENTER, true, false));

        findBtn.addListener(SWT.Selection, e -> {
            result = input.getText().trim();
            shell.close();
        });
        cancelBtn.addListener(SWT.Selection, e -> {
            result = null;
            shell.close();
        });

        themeManager.applyTheme(themeManager.getCurrentMode(), shell);
        shell.open();
        input.setFocus();
        Display display = getParent().getDisplay();
        while (!shell.isDisposed()) {
            if (!display.readAndDispatch()) {
                display.sleep();
            }
        }
        return result;
    }
}

