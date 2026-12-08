package dev.lumen.gui;

import dev.lumen.setting.ColorSetting;

/** Colours. The accent, secondary colour, gradient and panel opacity come from the Theme tab (see GuiSettings). */
final class Theme {
    private Theme() {}

    static final int ROW_HOVER = 0x24FFFFFF;
    static final int INSET = 0x990A0B10;
    static final int BUTTON = 0xFF2A2D3B;
    static final int BUTTON_HOVER = 0xFF353950;
    static final int TOGGLE_OFF = 0xFF3A3E50;
    static final int KNOB = 0xFFF2F4FA;
    static final int TEXT = 0xFFF4F5FA;
    static final int TEXT_DIM = 0xFFC4C7D4;
    static final int TEXT_FAINT = 0xFF858AA0;
    static final int DIVIDER = 0x30FFFFFF;

    private static int accent = ColorSetting.PALETTE[0];

    /** Recomputes the main accent once per frame (it moves when Rainbow is selected). */
    static void tick() {
        accent = accentAt(0f);
    }

    static int accent() {
        return accent;
    }

    /**
     * Accent at position {@code t} (0 = start, 1 = end) of a list or panel. With Gradient on, the
     * accent blends into the secondary colour along t; with Rainbow the hue shifts along t.
     */
    static int accentAt(float t) {
        int a = resolve(GuiSettings.ACCENT, t);
        if (!GuiSettings.GRADIENT.get()) return a;
        return Draw.mix(a, resolve(GuiSettings.SECONDARY, t), t);
    }

    /** The real ARGB colour of a colour setting. {@code t} only matters for Rainbow. */
    static int resolve(ColorSetting cs, float t) {
        int i = cs.index();
        if (i < ColorSetting.PALETTE.length) return ColorSetting.PALETTE[i];
        if (i == ColorSetting.RAINBOW) return rainbow(t);
        return cs.customColor();
    }

    static int rainbow(float t) {
        float time = (System.currentTimeMillis() % 1_000_000L) / 1000f;
        float hue = (time * GuiSettings.RAINBOW_SPEED.floatValue() * 0.2f + t * 0.4f) % 1f;
        return hsv(hue, 0.62f, 1f);
    }

    static int panel() {
        int a = (int) (GuiSettings.PANEL_OPACITY.value() / 100.0 * 255.0);
        return (a << 24) | 0x14151B;
    }

    static int header() {
        int a = Math.min(255, (int) (GuiSettings.PANEL_OPACITY.value() / 100.0 * 255.0) + 25);
        return (a << 24) | 0x1D1F29;
    }

    static int scrim() {
        int a = (int) (GuiSettings.BG_DIM.value() / 100.0 * 255.0);
        return (a << 24) | 0x05060A;
    }

    private static int hsv(float h, float s, float v) {
        float c = v * s;
        float x = c * (1f - Math.abs((h * 6f) % 2f - 1f));
        float m = v - c;
        float r, g, b;
        int sector = (int) (h * 6f);
        switch (sector % 6) {
            case 0 -> { r = c; g = x; b = 0; }
            case 1 -> { r = x; g = c; b = 0; }
            case 2 -> { r = 0; g = c; b = x; }
            case 3 -> { r = 0; g = x; b = c; }
            case 4 -> { r = x; g = 0; b = c; }
            default -> { r = c; g = 0; b = x; }
        }
        return 0xFF000000 | ((int) ((r + m) * 255f) << 16) | ((int) ((g + m) * 255f) << 8) | (int) ((b + m) * 255f);
    }
}
