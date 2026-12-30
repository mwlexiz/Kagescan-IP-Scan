package com.pulseip.ui;

import org.eclipse.swt.graphics.Image;
import org.eclipse.swt.graphics.ImageData;
import org.eclipse.swt.graphics.PaletteData;
import org.eclipse.swt.widgets.Display;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

public final class AppIcons {

    public final Image appIcon16;
    public final Image appIcon32;
    public final Image appIcon64;
    public final Image headerLogo;
    public final Image statusAlivePorts;
    public final Image statusAlive;
    public final Image statusDead;
    public final Image startIcon;
    public final Image startWhiteIcon;
    public final Image stopIcon;
    public final Image stopWhiteIcon;
    public final Image pauseIcon;
    public final Image pauseWhiteIcon;
    public final Image detectIcon;
    public final Image mapIcon;
    public final Image mapWhiteIcon;
    public final Image portsIcon;
    public final Image fetchersIcon;
    public final Image prefsIcon;
    public final Image exportIcon;

    private final List<Image> managedImages = new ArrayList<>();

    public AppIcons(Display display) {
        this.appIcon16 = track(loadResourceImage(display, "/icons/kagescan-icon-16.png", 16));
        this.appIcon32 = track(loadResourceImage(display, "/icons/kagescan-icon-32.png", 32));
        this.appIcon64 = track(loadResourceImage(display, "/icons/kagescan-icon-64.png", 64));
        this.headerLogo = track(loadResourceImage(display, "/icons/kagescan-header.png", 38));

        this.statusAlivePorts = track(drawStatusDot(display, new Color(17, 17, 19), new Color(0, 0, 0)));
        this.statusAlive = track(drawStatusDot(display, new Color(113, 113, 122), new Color(63, 63, 70)));
        this.statusDead = track(drawStatusDot(display, new Color(228, 228, 231), new Color(161, 161, 170)));

        Color darkInk = new Color(24, 24, 27);
        Color mutedInk = new Color(82, 82, 91);
        Color pureWhite = Color.WHITE;

        this.startIcon = track(drawPlayIcon(display, darkInk));
        this.startWhiteIcon = track(drawPlayIcon(display, pureWhite));
        this.stopIcon = track(drawStopIcon(display, darkInk));
        this.stopWhiteIcon = track(drawStopIcon(display, pureWhite));
        this.pauseIcon = track(drawPauseIcon(display, mutedInk));
        this.pauseWhiteIcon = track(drawPauseIcon(display, pureWhite));
        this.detectIcon = track(drawRadarIcon(display, darkInk));
        this.mapIcon = track(drawTopologyIcon(display, false));
        this.mapWhiteIcon = track(drawTopologyIcon(display, true));
        this.portsIcon = track(drawPortsIcon(display, darkInk));
        this.fetchersIcon = track(drawColumnsIcon(display, darkInk));
        this.prefsIcon = track(drawGearIcon(display, darkInk));
        this.exportIcon = track(drawExportIcon(display, darkInk));
    }

    private Image track(Image img) {
        managedImages.add(img);
        return img;
    }

    private static Image loadResourceImage(Display display, String resourcePath, int fallbackSize) {
        try (InputStream is = AppIcons.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                return new Image(display, is);
            }
        } catch (Exception ignored) {
        }
        return renderRgba(display, fallbackSize, g -> {
            g.setColor(new Color(17, 17, 19));
            g.fillRoundRect(1, 1, fallbackSize - 2, fallbackSize - 2, 6, 6);
            g.setColor(Color.WHITE);
            g.drawOval(4, 4, fallbackSize - 8, fallbackSize - 8);
        });
    }

    private static Image renderRgba(Display display, int size, Consumer<Graphics2D> painter) {
        BufferedImage bi = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = bi.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        painter.accept(g);
        g.dispose();

        PaletteData palette = new PaletteData(0xFF0000, 0x00FF00, 0x0000FF);
        ImageData data = new ImageData(size, size, 24, palette);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int argb = bi.getRGB(x, y);
                int a = (argb >>> 24) & 0xFF;
                int rgb = argb & 0x00FFFFFF;
                data.setPixel(x, y, rgb);
                data.setAlpha(x, y, a);
            }
        }
        return new Image(display, data);
    }

    private static Image drawStatusDot(Display display, Color fill, Color border) {
        return renderRgba(display, 14, g -> {
            g.setColor(fill);
            g.fillOval(2, 2, 10, 10);
            g.setColor(border);
            g.setStroke(new BasicStroke(1.2f));
            g.drawOval(2, 2, 10, 10);
        });
    }

    private static Image drawPlayIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.fillPolygon(new int[]{4, 13, 4}, new int[]{2, 8, 14}, 3);
        });
    }

    private static Image drawStopIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.fillRoundRect(3, 3, 10, 10, 2, 2);
        });
    }

    private static Image drawPauseIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.fillRoundRect(3, 2, 4, 12, 1, 1);
            g.fillRoundRect(9, 2, 4, 12, 1, 1);
        });
    }

    private static Image drawRadarIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.3f));
            g.drawOval(2, 2, 11, 11);
            g.drawOval(5, 5, 5, 5);
            g.drawLine(8, 8, 13, 3);
        });
    }

    private static Image drawTopologyIcon(Display display, boolean monochromeWhite) {
        Color link = monochromeWhite ? new Color(180, 180, 186) : new Color(113, 113, 122);
        Color center = monochromeWhite ? Color.WHITE : new Color(17, 17, 19);
        Color node = monochromeWhite ? new Color(228, 228, 231) : new Color(63, 63, 70);
        return renderRgba(display, 16, g -> {
            g.setColor(link);
            g.setStroke(new BasicStroke(1.2f));
            g.drawLine(8, 8, 3, 3);
            g.drawLine(8, 8, 13, 3);
            g.drawLine(8, 8, 3, 13);
            g.drawLine(8, 8, 13, 13);

            g.setColor(node);
            g.fillOval(1, 1, 4, 4);
            g.fillOval(11, 1, 4, 4);
            g.fillOval(1, 11, 4, 4);
            g.fillOval(11, 11, 4, 4);

            g.setColor(center);
            g.fillOval(5, 5, 6, 6);
        });
    }

    private static Image drawPortsIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.3f));
            g.drawRoundRect(2, 3, 12, 10, 2, 2);
            g.drawLine(5, 3, 5, 7);
            g.drawLine(8, 3, 8, 7);
            g.drawLine(11, 3, 11, 7);
        });
    }

    private static Image drawColumnsIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.2f));
            g.drawRect(2, 3, 12, 10);
            g.drawLine(6, 3, 6, 13);
            g.drawLine(10, 3, 10, 13);
            g.drawLine(2, 6, 14, 6);
        });
    }

    private static Image drawGearIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.8f));
            g.drawOval(4, 4, 8, 8);
            g.drawLine(8, 1, 8, 3);
            g.drawLine(8, 13, 8, 15);
            g.drawLine(1, 8, 3, 8);
            g.drawLine(13, 8, 15, 8);
        });
    }

    private static Image drawExportIcon(Display display, Color c) {
        return renderRgba(display, 16, g -> {
            g.setColor(c);
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawPolyline(new int[]{3, 3, 13, 13}, new int[]{10, 14, 14, 10}, 4);
            g.drawLine(8, 2, 8, 10);
            g.drawPolyline(new int[]{5, 8, 11}, new int[]{7, 10, 7}, 3);
        });
    }

    public void dispose() {
        for (Image img : managedImages) {
            if (img != null && !img.isDisposed()) {
                img.dispose();
            }
        }
        managedImages.clear();
    }
}

