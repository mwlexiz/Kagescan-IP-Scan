package com.pulseip.ui;

import com.pulseip.settings.ThemeMode;
import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.widgets.Button;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Control;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Label;
import org.eclipse.swt.widgets.Table;
import org.eclipse.swt.widgets.Text;

import java.util.ArrayList;
import java.util.List;

public final class ThemeManager {

    public static final String ROLE_KEY = "theme.role";
    public static final String ROLE_HEADER = "header";
    public static final String ROLE_HEADER_TEXT = "headerText";
    public static final String ROLE_HEADER_MUTED = "headerMuted";
    public static final String ROLE_CARD = "card";
    public static final String ROLE_PILL_ALIVE = "pillAlive";
    public static final String ROLE_PILL_PORTS = "pillPorts";
    public static final String ROLE_PILL_TOTAL = "pillTotal";

    private final Display display;
    private final List<Color> allocatedColors = new ArrayList<>();

    private Color bgMain;
    private Color bgCard;
    private Color bgHeader;
    private Color fgHeader;
    private Color fgHeaderMuted;
    private Color bgInput;
    private Color fgPrimary;
    private Color fgMuted;
    private Color tableBg;
    private Color tableAltRowBg;
    private Color tableFg;
    private Color aliveRowFg;
    private Color deadRowFg;
    private Color warningBg;
    private Color warningFg;
    private Color pillAliveBg;
    private Color pillAliveFg;
    private Color pillPortsBg;
    private Color pillPortsFg;
    private Color pillTotalBg;
    private Color pillTotalFg;

    private ThemeMode currentMode = ThemeMode.LIGHT;

    public ThemeManager(Display display) {
        this.display = display;
        rebuildColors(ThemeMode.LIGHT);
    }

    public void applyTheme(ThemeMode mode, Composite root) {
        rebuildColors(mode == null ? ThemeMode.LIGHT : mode);
        if (root != null && !root.isDisposed()) {
            applyRecursive(root);
        }
    }

    private void rebuildColors(ThemeMode mode) {
        disposeColors();
        this.currentMode = mode;

        bgHeader = alloc(17, 17, 19);
        fgHeader = alloc(255, 255, 255);
        fgHeaderMuted = alloc(161, 161, 170);

        if (mode == ThemeMode.DARK) {
            bgMain = alloc(24, 24, 27);
            bgCard = alloc(34, 34, 38);
            bgInput = alloc(20, 20, 23);
            fgPrimary = alloc(244, 244, 245);
            fgMuted = alloc(161, 161, 170);
            tableBg = alloc(22, 22, 25);
            tableAltRowBg = alloc(30, 30, 34);
            tableFg = alloc(244, 244, 245);
            aliveRowFg = alloc(255, 255, 255);
            deadRowFg = alloc(113, 113, 122);
            warningBg = alloc(48, 48, 52);
            warningFg = alloc(244, 244, 245);
            pillAliveBg = alloc(39, 39, 42);
            pillAliveFg = alloc(250, 250, 250);
            pillPortsBg = alloc(63, 63, 70);
            pillPortsFg = alloc(255, 255, 255);
            pillTotalBg = alloc(32, 32, 36);
            pillTotalFg = alloc(212, 212, 216);
        } else if (mode == ThemeMode.LIGHT) {
            bgMain = alloc(243, 243, 245);
            bgCard = alloc(255, 255, 255);
            bgInput = alloc(255, 255, 255);
            fgPrimary = alloc(24, 24, 27);
            fgMuted = alloc(113, 113, 122);
            tableBg = alloc(255, 255, 255);
            tableAltRowBg = alloc(248, 248, 249);
            tableFg = alloc(24, 24, 27);
            aliveRowFg = alloc(10, 10, 12);
            deadRowFg = alloc(161, 161, 170);
            warningBg = alloc(244, 244, 245);
            warningFg = alloc(39, 39, 42);
            pillAliveBg = alloc(39, 39, 42);
            pillAliveFg = alloc(250, 250, 250);
            pillPortsBg = alloc(63, 63, 70);
            pillPortsFg = alloc(255, 255, 255);
            pillTotalBg = alloc(32, 32, 36);
            pillTotalFg = alloc(212, 212, 216);
        } else {
            bgMain = null;
            bgCard = null;
            bgInput = null;
            fgPrimary = null;
            fgMuted = display.getSystemColor(SWT.COLOR_DARK_GRAY);
            tableBg = null;
            tableAltRowBg = alloc(248, 248, 249);
            tableFg = null;
            aliveRowFg = alloc(10, 10, 12);
            deadRowFg = alloc(161, 161, 170);
            warningBg = alloc(244, 244, 245);
            warningFg = alloc(39, 39, 42);
            pillAliveBg = alloc(39, 39, 42);
            pillAliveFg = alloc(250, 250, 250);
            pillPortsBg = alloc(63, 63, 70);
            pillPortsFg = alloc(255, 255, 255);
            pillTotalBg = alloc(32, 32, 36);
            pillTotalFg = alloc(212, 212, 216);
        }
    }

    private Color alloc(int r, int g, int b) {
        Color c = new Color(display, r, g, b);
        allocatedColors.add(c);
        return c;
    }

    private void applyRecursive(Control control) {
        if (control == null || control.isDisposed()) {
            return;
        }
        if (control instanceof PillBadge || control instanceof ModernButton) {
            control.redraw();
            return;
        }
        Object role = control.getData(ROLE_KEY);
        if (ROLE_HEADER.equals(role)) {
            control.setBackground(bgHeader);
            control.setForeground(fgHeader);
        } else if (ROLE_HEADER_TEXT.equals(role)) {
            control.setBackground(bgHeader);
            control.setForeground(fgHeader);
        } else if (ROLE_HEADER_MUTED.equals(role)) {
            control.setBackground(bgHeader);
            control.setForeground(fgHeaderMuted);
        } else if (ROLE_PILL_ALIVE.equals(role)) {
            control.setBackground(pillAliveBg);
            control.setForeground(pillAliveFg);
        } else if (ROLE_PILL_PORTS.equals(role)) {
            control.setBackground(pillPortsBg);
            control.setForeground(pillPortsFg);
        } else if (ROLE_PILL_TOTAL.equals(role)) {
            control.setBackground(pillTotalBg);
            control.setForeground(pillTotalFg);
        } else if (ROLE_CARD.equals(role)) {
            control.setBackground(bgCard);
            control.setForeground(fgPrimary);
        } else if (control instanceof Table table) {
            table.setBackground(tableBg);
            table.setForeground(tableFg);
            table.setHeaderBackground(bgCard);
            table.setHeaderForeground(fgPrimary);
        } else if (control instanceof Text text) {
            text.setBackground(bgInput);
            text.setForeground(fgPrimary);
        } else if (control instanceof Button) {

            if ((control.getStyle() & SWT.CHECK) != 0) {
                Control parent = control.getParent();
                control.setBackground(parent != null ? parent.getBackground() : bgMain);
                control.setForeground(fgPrimary);
            }
        } else if (control instanceof Label) {
            Control parent = control.getParent();
            control.setBackground(parent != null ? parent.getBackground() : bgMain);
            control.setForeground(fgPrimary);
        } else {
            Control parent = control.getParent();
            boolean insideCard = parent != null && (ROLE_CARD.equals(parent.getData(ROLE_KEY))
                    || (parent.getParent() != null && ROLE_CARD.equals(parent.getParent().getData(ROLE_KEY))));
            boolean insideHeader = parent != null && (ROLE_HEADER.equals(parent.getData(ROLE_KEY))
                    || (parent.getParent() != null && ROLE_HEADER.equals(parent.getParent().getData(ROLE_KEY))));
            if (insideHeader) {
                control.setBackground(bgHeader);
                control.setForeground(fgHeader);
            } else if (insideCard) {
                control.setBackground(bgCard);
                control.setForeground(fgPrimary);
            } else {
                control.setBackground(bgMain);
                control.setForeground(fgPrimary);
            }
        }

        if (control instanceof Composite comp) {
            for (Control child : comp.getChildren()) {
                applyRecursive(child);
            }
        }
    }

    public ThemeMode getCurrentMode() {
        return currentMode;
    }

    public Color getAliveRowFg() {
        return aliveRowFg;
    }

    public Color getDeadRowFg() {
        return deadRowFg;
    }

    public Color getTableAltRowBg() {
        return tableAltRowBg;
    }

    public Color getWarningBg() {
        return warningBg;
    }

    public Color getWarningFg() {
        return warningFg;
    }

    public Color getFgMuted() {
        return fgMuted;
    }

    private void disposeColors() {
        for (Color c : allocatedColors) {
            if (c != null && !c.isDisposed()) {
                c.dispose();
            }
        }
        allocatedColors.clear();
    }

    public void dispose() {
        disposeColors();
    }
}

