package dev.lumen.gui;

import dev.lumen.util.Projection;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** 2D drawing used by the ESP modules: boxes, labels, health bars and tracer lines. */
public final class EspDraw {
    public static final int STYLE_BOX = 0;
    public static final int STYLE_CORNERS = 1;
    public static final int STYLE_FILLED = 2;

    private static ItemStack head;

    private EspDraw() {}

    private static void border(DrawContext c, int x1, int y1, int x2, int y2, int color) {
        c.fill(x1, y1, x2, y1 + 1, color);
        c.fill(x1, y2 - 1, x2, y2, color);
        c.fill(x1, y1, x1 + 1, y2, color);
        c.fill(x2 - 1, y1, x2, y2, color);
    }

    public static void box(DrawContext c, int x1, int y1, int x2, int y2, int color, int style) {
        if (x2 <= x1) x2 = x1 + 1;
        if (y2 <= y1) y2 = y1 + 1;
        if (style == STYLE_CORNERS) {
            int len = Math.max(3, Math.min(x2 - x1, y2 - y1) / 4);
            c.fill(x1, y1, x1 + len, y1 + 2, color);
            c.fill(x1, y1, x1 + 2, y1 + len, color);
            c.fill(x2 - len, y1, x2, y1 + 2, color);
            c.fill(x2 - 2, y1, x2, y1 + len, color);
            c.fill(x1, y2 - 2, x1 + len, y2, color);
            c.fill(x1, y2 - len, x1 + 2, y2, color);
            c.fill(x2 - len, y2 - 2, x2, y2, color);
            c.fill(x2 - 2, y2 - len, x2, y2, color);
            return;
        }
        if (style == STYLE_FILLED) {
            c.fill(x1, y1, x2, y2, Draw.alpha(color, 0.16f));
        }
        border(c, x1 - 1, y1 - 1, x2 + 1, y2 + 1, 0xB0000000);
        border(c, x1, y1, x2, y2, color);
    }

    /** Small centred caption with a dark backing. */
    public static void label(DrawContext c, String text, int centerX, int y, int color) {
        int w = Draw.smallWidth(text) + 6;
        Draw.rrect(c, centerX - w / 2, y, w, 9, 3, 0xA0000000);
        Draw.small(c, text, centerX - w / 2 + 3, y + 1, color);
    }

    public static void healthBar(DrawContext c, int x, int y1, int y2, float fraction) {
        float f = Math.max(0f, Math.min(1f, fraction));
        c.fill(x - 1, y1 - 1, x + 3, y2 + 1, 0xB0000000);
        int fill = (int) ((y2 - y1) * f);
        c.fill(x, y2 - fill, x + 2, y2, Draw.mix(0xFFFF4D5E, 0xFF2ECC71, f));
    }

    /** A line made of small squares. Kept short and cheap; callers limit how many they draw. */
    public static void tracer(DrawContext c, int x0, int y0, int x1, int y1, int color) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int steps = Math.min(600, Math.max(Math.abs(dx), Math.abs(dy)) / 2);
        if (steps < 1) return;
        int sw = Projection.screenW();
        int sh = Projection.screenH();
        for (int i = 0; i <= steps; i++) {
            int x = x0 + dx * i / steps;
            int y = y0 + dy * i / steps;
            if (x < 0 || y < 0 || x >= sw || y >= sh) continue;
            c.fill(x, y, x + 2, y + 2, color);
        }
    }

    /** A pulsing red banner at the top centre of the screen, with a player-head icon. */
    public static void warning(DrawContext c, String title, String text) {
        int sw = Projection.screenW() > 0 ? Projection.screenW() : c.getScaledWindowWidth();
        float pulse = 0.65f + 0.35f * (float) Math.sin(System.nanoTime() / 1.8e8);
        int w = Math.max(Draw.width(text), Draw.width(title)) + 46;
        int x = (sw - w) / 2;
        int y = 10;
        Draw.rrect(c, x, y, w, 30, 5, Draw.alpha(0xE0160A0E, 1f));
        Draw.rrect(c, x, y, w, 30, 5, Draw.alpha(0x55FF3B4D, pulse));
        c.fill(x + 2, y + 4, x + 4, y + 26, Draw.alpha(0xFFFF3B4D, pulse));
        if (head == null) head = new ItemStack(Items.PLAYER_HEAD);
        c.drawItem(head, x + 9, y + 7);
        Draw.bold(c, title, x + 32, y + 5, Draw.alpha(0xFFFF5566, 1f));
        Draw.text(c, text, x + 32, y + 17, 0xFFF4F5FA);
    }
}
