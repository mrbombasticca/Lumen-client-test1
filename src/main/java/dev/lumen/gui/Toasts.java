package dev.lumen.gui;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;

/** Small popups that slide in at the bottom right when a module is turned on or off. */
public final class Toasts {
    private static final long LIFE_NS = 2_400_000_000L;
    private static final long FADE_IN_NS = 220_000_000L;
    private static final long FADE_OUT_NS = 400_000_000L;
    private static final int MAX = 4;

    private static final class Toast {
        final String name;
        final boolean on;
        final long start;

        Toast(String name, boolean on, long start) {
            this.name = name;
            this.on = on;
            this.start = start;
        }
    }

    private static final ArrayList<Toast> LIST = new ArrayList<>();

    private Toasts() {}

    public static void push(String name, boolean on) {
        if (!GuiSettings.TOGGLE_MESSAGES.get()) return;
        while (LIST.size() >= MAX) {
            LIST.remove(0);
        }
        LIST.add(new Toast(name, on, System.nanoTime()));
    }

    static void render(DrawContext c, int sw, int sh) {
        if (LIST.isEmpty()) return;
        long now = System.nanoTime();
        for (int i = LIST.size() - 1; i >= 0; i--) {
            if (now - LIST.get(i).start > LIFE_NS) LIST.remove(i);
        }
        int slot = 0;
        for (int i = LIST.size() - 1; i >= 0; i--) {
            Toast t = LIST.get(i);
            long age = now - t.start;
            float in = Math.min(1f, age / (float) FADE_IN_NS);
            float eased = 1f - (1f - in) * (1f - in);
            float out = age > LIFE_NS - FADE_OUT_NS ? (LIFE_NS - age) / (float) FADE_OUT_NS : 1f;
            float a = Math.max(0f, Math.min(1f, out));

            String state = t.on ? "ON" : "OFF";
            int w = Draw.width(t.name) + Draw.width(state) + 28;
            int x = sw - w - 6 + (int) ((1f - eased) * 50f);
            int y = sh - 62 - slot * 22;
            int accent = t.on ? 0xFF2ECC71 : 0xFFFF4D5E;

            Draw.rrect(c, x, y, w, 18, 4, Draw.alpha(0xE0111218, a));
            c.fill(x, y + 3, x + 2, y + 15, Draw.alpha(accent, a));
            Draw.text(c, t.name, x + 8, y + 5, Draw.alpha(Theme.TEXT, a));
            Draw.text(c, state, x + w - Draw.width(state) - 8, y + 5, Draw.alpha(accent, a));
            slot++;
        }
    }
}
