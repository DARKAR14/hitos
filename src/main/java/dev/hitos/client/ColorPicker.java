package dev.hitos.client;

import net.minecraft.client.gui.GuiGraphics;

/** Selector HSV: muestra, cuadro de saturación y brillo, y barra de tono. */
final class ColorPicker {
    private static final int PREVIEW = 44;
    private static final int SQUARE_H = 46;
    private static final int BAR_Y = SQUARE_H + 4;
    private static final int BAR_H = 7;

    private int x;
    private int y;
    private int width;
    private float hue;
    private float saturation;
    private float value;
    /** 0 nada, 1 cuadro, 2 barra. */
    private int dragging;

    ColorPicker(int color) {
        set(color);
    }

    void place(int x, int y, int width) {
        this.x = x;
        this.y = y;
        this.width = width;
    }

    int color() {
        return hsv(hue, saturation, value);
    }

    void set(int rgb) {
        float r = (rgb >> 16 & 255) / 255f;
        float g = (rgb >> 8 & 255) / 255f;
        float b = (rgb & 255) / 255f;
        float max = Math.max(r, Math.max(g, b));
        float range = max - Math.min(r, Math.min(g, b));
        value = max;
        saturation = max == 0 ? 0 : range / max;
        if (range == 0) return; // en grises se conserva el tono anterior
        float h = max == r ? (g - b) / range : max == g ? (b - r) / range + 2 : (r - g) / range + 4;
        hue = (h / 6 + 1) % 1;
    }

    private static int hsv(float h, float s, float v) {
        float sector = (h % 1) * 6;
        int i = (int) sector;
        float f = sector - i;
        float p = v * (1 - s);
        float q = v * (1 - s * f);
        float t = v * (1 - s * (1 - f));
        float r = switch (i) { case 0, 5 -> v; case 1 -> q; case 4 -> t; default -> p; };
        float g = switch (i) { case 1, 2 -> v; case 0 -> t; case 3 -> q; default -> p; };
        float b = switch (i) { case 3, 4 -> v; case 2 -> t; case 5 -> q; default -> p; };
        return 0xFF000000 | Math.round(r * 255) << 16 | Math.round(g * 255) << 8 | Math.round(b * 255);
    }

    void render(GuiGraphics g) {
        g.fill(x, y, x + PREVIEW, y + SQUARE_H, color());

        int left = x + PREVIEW;
        int squareWidth = width - PREVIEW;
        for (int i = 0; i < squareWidth; i++) {
            int top = hsv(hue, i / (float) (squareWidth - 1), 1);
            g.fillGradient(left + i, y, left + i + 1, y + SQUARE_H, top, 0xFF000000);
        }
        int cx = left + Math.round(saturation * (squareWidth - 1));
        int cy = y + Math.round((1 - value) * (SQUARE_H - 1));
        g.renderOutline(cx - 3, cy - 3, 7, 7, 0xFF000000);
        g.renderOutline(cx - 2, cy - 2, 5, 5, 0xFFFFFFFF);

        for (int i = 0; i < width; i++) {
            g.fill(x + i, y + BAR_Y, x + i + 1, y + BAR_Y + BAR_H, hsv(i / (float) width, 1, 1));
        }
        int hx = x + Math.round(hue * (width - 1));
        g.fill(hx - 3, y + BAR_Y - 2, hx + 4, y + BAR_Y + BAR_H + 2, 0xFFFFFFFF);
        g.fill(hx - 2, y + BAR_Y - 1, hx + 3, y + BAR_Y + BAR_H + 1, hsv(hue, 1, 1));
    }

    /** true si el clic cayó en el cuadro o en la barra. */
    boolean press(double mx, double my) {
        dragging = 0;
        if (mx >= x + PREVIEW && mx < x + width && my >= y && my < y + SQUARE_H) dragging = 1;
        else if (mx >= x && mx < x + width && my >= y + BAR_Y - 2 && my < y + BAR_Y + BAR_H + 2) dragging = 2;
        return drag(mx, my);
    }

    boolean drag(double mx, double my) {
        if (dragging == 1) {
            saturation = clamp((mx - x - PREVIEW) / (width - PREVIEW - 1));
            value = 1 - clamp((my - y) / (SQUARE_H - 1));
        } else if (dragging == 2) {
            hue = clamp((mx - x) / (width - 1));
        }
        return dragging != 0;
    }

    void release() {
        dragging = 0;
    }

    private static float clamp(double v) {
        return (float) Math.max(0, Math.min(1, v));
    }
}
