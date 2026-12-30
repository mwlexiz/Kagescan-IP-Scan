package com.pulseip.ui;

import org.eclipse.swt.SWT;
import org.eclipse.swt.graphics.Color;
import org.eclipse.swt.graphics.Font;
import org.eclipse.swt.graphics.GC;
import org.eclipse.swt.graphics.Point;
import org.eclipse.swt.graphics.RGB;
import org.eclipse.swt.graphics.Rectangle;
import org.eclipse.swt.widgets.Canvas;
import org.eclipse.swt.widgets.Composite;
import org.eclipse.swt.widgets.Display;

public final class PillBadge extends Canvas {

    private String text = "";
    private Color pillFill;
    private Color pillBorder;
    private Color textColor;
    private Color dotColor;

    public PillBadge(Composite parent, RGB fillRgb, RGB borderRgb, RGB textRgb, RGB dotRgb) {
        super(parent, SWT.DOUBLE_BUFFERED);
        Display d = getDisplay();
        this.pillFill = new Color(d, fillRgb);
        this.pillBorder = new Color(d, borderRgb);
        this.textColor = new Color(d, textRgb);
        this.dotColor = dotRgb != null ? new Color(d, dotRgb) : null;

        addPaintListener(e -> paintBadge(e.gc));
        addDisposeListener(e -> {
            if (pillFill != null && !pillFill.isDisposed()) pillFill.dispose();
            if (pillBorder != null && !pillBorder.isDisposed()) pillBorder.dispose();
            if (textColor != null && !textColor.isDisposed()) textColor.dispose();
            if (dotColor != null && !dotColor.isDisposed()) dotColor.dispose();
        });
    }

    public void setText(String text) {
        this.text = text == null ? "" : text;
        redraw();
    }

    public String getText() {
        return text;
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
        int dotExtra = dotColor != null ? 13 : 0;
        int w = wHint == SWT.DEFAULT ? ext.x + 22 + dotExtra : wHint;
        int h = hHint == SWT.DEFAULT ? Math.max(26, ext.y + 10) : hHint;
        return new Point(w, h);
    }

    private void paintBadge(GC gc) {
        Rectangle r = getClientArea();
        gc.setAntialias(SWT.ON);
        gc.setTextAntialias(SWT.ON);

        gc.setBackground(getParent().getBackground());
        gc.fillRectangle(r);

        int arc = Math.min(r.height, 14);
        gc.setBackground(pillFill);
        gc.fillRoundRectangle(1, 1, r.width - 2, r.height - 2, arc, arc);

        gc.setForeground(pillBorder);
        gc.setLineWidth(1);
        gc.drawRoundRectangle(1, 1, r.width - 3, r.height - 3, arc, arc);

        gc.setFont(getFont());
        Point ext = gc.textExtent(text);
        int dotSpace = dotColor != null ? 12 : 0;
        int totalContentW = ext.x + dotSpace;
        int startX = (r.width - totalContentW) / 2;

        if (dotColor != null) {
            int dotSize = 7;
            gc.setBackground(dotColor);
            gc.fillOval(startX, (r.height - dotSize) / 2, dotSize, dotSize);
            startX += dotSpace;
        }

        gc.setForeground(textColor);
        gc.drawText(text, startX, (r.height - ext.y) / 2, true);
    }
}

