package com.pulseip.ui;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Cursor;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Event;

public final class ModernButton extends Canvas {

    private String text = "";
    private Image icon;
    private boolean hovered = false;
    private boolean pressed = false;
    private boolean enabledState = true;

    private RGB normalRgb;
    private RGB hoverRgb;
    private RGB pressedRgb;
    private RGB borderRgb;
    private RGB textRgb;
    private RGB disabledBgRgb = new RGB(226, 232, 240);
    private RGB disabledFgRgb = new RGB(148, 163, 184);

    private Color normalColor;
    private Color hoverColor;
    private Color pressedColor;
    private Color borderColor;
    private Color textColor;
    private Color disabledBgColor;
    private Color disabledFgColor;
    private Cursor handCursor;

    public ModernButton(Composite parent, RGB normal, RGB hover, RGB pressedColorRgb, RGB border, RGB text) {
        super(parent, SWT.DOUBLE_BUFFERED);
        this.handCursor = new Cursor(getDisplay(), SWT.CURSOR_HAND);
        setCursor(handCursor);
        setPalette(normal, hover, pressedColorRgb, border, text);

        addPaintListener(e -> paintButton(e.gc));
        addListener(SWT.MouseEnter, e -> {
            hovered = true;
            redraw();
        });
        addListener(SWT.MouseExit, e -> {
            hovered = false;
            pressed = false;
            redraw();
        });
        addListener(SWT.MouseDown, e -> {
            if (e.button == 1 && enabledState) {
                pressed = true;
                redraw();
            }
        });
        addListener(SWT.MouseUp, e -> {
            if (e.button == 1 && pressed) {
                pressed = false;
                redraw();
                if (enabledState && getClientArea().contains(e.x, e.y)) {
                    Event sel = new Event();
                    sel.widget = this;
                    notifyListeners(SWT.Selection, sel);
                }
            }
        });
        addDisposeListener(e -> {
            disposeColors();
            if (handCursor != null && !handCursor.isDisposed()) handCursor.dispose();
        });
    }

    public void setPalette(RGB normal, RGB hover, RGB pressed, RGB border, RGB text) {
        disposeColors();
        this.normalRgb = normal;
        this.hoverRgb = hover;
        this.pressedRgb = pressed;
        this.borderRgb = border;
        this.textRgb = text;
        Display d = getDisplay();
        this.normalColor = new Color(d, normalRgb);
        this.hoverColor = new Color(d, hoverRgb);
        this.pressedColor = new Color(d, pressedRgb);
        this.borderColor = new Color(d, borderRgb);
        this.textColor = new Color(d, textRgb);
        this.disabledBgColor = new Color(d, disabledBgRgb);
        this.disabledFgColor = new Color(d, disabledFgRgb);
        redraw();
    }

    public void setDisabledPalette(RGB bg, RGB fg) {
        this.disabledBgRgb = bg;
        this.disabledFgRgb = fg;
        if (disabledBgColor != null && !disabledBgColor.isDisposed()) disabledBgColor.dispose();
        if (disabledFgColor != null && !disabledFgColor.isDisposed()) disabledFgColor.dispose();
        Display d = getDisplay();
        this.disabledBgColor = new Color(d, disabledBgRgb);
        this.disabledFgColor = new Color(d, disabledFgRgb);
        redraw();
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
        redraw();
    }

    public String getText() {
        return text;
    }

    public void setImage(Image icon) {
        this.icon = icon;
        redraw();
    }

    @Override
    public void setEnabled(boolean enabled) {
        this.enabledState = enabled;
        super.setEnabled(enabled);
        setCursor(enabled ? handCursor : null);
        if (!enabled) {
            hovered = false;
            pressed = false;
        }
        redraw();
    }

    @Override
    public boolean getEnabled() {
        return enabledState;
    }

    @Override
    public void setFont(Font font) {
        super.setFont(font);
        redraw();
    }

    @Override
    public Point computeSize(int wHint, int hHint, boolean changed) {
        GC gc = new GC(this);
        gc.setFont(getFont());
        Point ext = gc.textExtent(text.isEmpty() ? " " : text);
        gc.dispose();
        int iconW = icon != null && !icon.isDisposed() ? icon.getBounds().width + 6 : 0;
        int w = wHint == SWT.DEFAULT ? ext.x + iconW + 24 : wHint;
        int h = hHint == SWT.DEFAULT ? Math.max(28, ext.y + 12) : hHint;
        return new Point(w, h);
    }

    private void paintButton(GC gc) {
        Rectangle r = getClientArea();
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON);

        gc.setBackground(getParent().getBackground());
        gc.fillRectangle(r);

        Color bg;
        Color fg;
        Color brd;
        if (!enabledState) {
            bg = disabledBgColor;
            fg = disabledFgColor;
            brd = disabledBgColor;
        } else if (pressed) {
            bg = pressedColor;
            fg = textColor;
            brd = borderColor;
        } else if (hovered) {
            bg = hoverColor;
            fg = textColor;
            brd = borderColor;
        } else {
            bg = normalColor;
            fg = textColor;
            brd = borderColor;
        }

        int arc = 10;
        gc.setBackground(bg);
        gc.fillRoundRectangle(1, 1, r.width - 2, r.height - 2, arc, arc);
        gc.setForeground(brd);
        gc.setLineWidth(1);
        gc.drawRoundRectangle(1, 1, r.width - 3, r.height - 3, arc, arc);

        gc.setFont(getFont());
        Point ext = gc.textExtent(text);
        int iconW = (icon != null && !icon.isDisposed()) ? icon.getBounds().width : 0;
        int iconH = (icon != null && !icon.isDisposed()) ? icon.getBounds().height : 0;
        int gap = (iconW > 0 && !text.isEmpty()) ? 6 : 0;
        int totalW = iconW + gap + ext.x;
        int startX = (r.width - totalW) / 2;
        int yOffset = pressed ? 1 : 0;

        if (iconW > 0) {
            gc.drawImage(icon, startX, (r.height - iconH) / 2 + yOffset);
            startX += iconW + gap;
        }
        gc.setForeground(fg);
        gc.drawText(text, startX, (r.height - ext.y) / 2 + yOffset, true);
    }

    private void disposeColors() {
        if (normalColor != null && !normalColor.isDisposed()) normalColor.dispose();
        if (hoverColor != null && !hoverColor.isDisposed()) hoverColor.dispose();
        if (pressedColor != null && !pressedColor.isDisposed()) pressedColor.dispose();
        if (borderColor != null && !borderColor.isDisposed()) borderColor.dispose();
        if (textColor != null && !textColor.isDisposed()) textColor.dispose();
        if (disabledBgColor != null && !disabledBgColor.isDisposed()) disabledBgColor.dispose();
        if (disabledFgColor != null && !disabledFgColor.isDisposed()) disabledFgColor.dispose();
    }
}

