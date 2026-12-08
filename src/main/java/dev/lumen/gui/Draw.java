package dev.lumen.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2fStack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Small immediate-mode helpers. Everything here is cheap and only runs while the GUI is open. */
final class Draw {
    static final float SMALL = 0.75f;

    // Cached so the GUI does not rebuild text objects every frame.
    private static final Map<String, Text> BOLD = new HashMap<>();
    private static final Map<String, List<OrderedText>> WRAPPED = new HashMap<>();

    private Draw() {}

    private static TextRenderer tr() {
        return MinecraftClient.getInstance().textRenderer;
    }

    static int alpha(int argb, float a) {
        int al = (int) ((argb >>> 24) * MathHelper.clamp(a, 0f, 1f));
        return (al << 24) | (argb & 0xFFFFFF);
    }

    static int mix(int c1, int c2, float t) {
        t = MathHelper.clamp(t, 0f, 1f);
        int a = (int) MathHelper.lerp(t, (float) (c1 >>> 24), (float) (c2 >>> 24));
        int r = (int) MathHelper.lerp(t, (float) ((c1 >> 16) & 0xFF), (float) ((c2 >> 16) & 0xFF));
        int g = (int) MathHelper.lerp(t, (float) ((c1 >> 8) & 0xFF), (float) ((c2 >> 8) & 0xFF));
        int b = (int) MathHelper.lerp(t, (float) (c1 & 0xFF), (float) (c2 & 0xFF));
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Filled rectangle with rounded corners, built from a few horizontal strips. */
    static void rrect(DrawContext c, int x, int y, int w, int h, int r, int color) {
        if ((color >>> 24) == 0 || w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 1) {
            c.fill(x, y, x + w, y + h, color);
            return;
        }
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) (r - Math.sqrt(r * r - dy * dy) + 0.75);
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            c.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
    }

    static int width(String s) {
        return tr().getWidth(s);
    }

    static int smallWidth(String s) {
        return (int) (tr().getWidth(s) * SMALL);
    }

    static void text(DrawContext c, String s, int x, int y, int color) {
        // The font renderer treats near-zero alpha as opaque, so skip nearly invisible text.
        if ((color >>> 24) < 8) return;
        c.drawText(tr(), s, x, y, color, GuiSettings.TEXT_SHADOW.get());
    }

    static void bold(DrawContext c, String s, int x, int y, int color) {
        if ((color >>> 24) < 8) return;
        Text t = BOLD.computeIfAbsent(s, k -> Text.literal(k).formatted(Formatting.BOLD));
        c.drawText(tr(), t, x, y, color, GuiSettings.TEXT_SHADOW.get());
    }

    static void small(DrawContext c, String s, int x, int y, int color) {
        if ((color >>> 24) < 8) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate((float) x, (float) y);
        m.scale(SMALL, SMALL);
        c.drawText(tr(), s, 0, 0, color, GuiSettings.TEXT_SHADOW.get());
        m.popMatrix();
    }

    /** Small filled triangle, {@code half} pixels tall, centred on (cx, cy). */
    static void triangle(DrawContext c, int cx, int cy, int half, boolean pointsUp, int color) {
        if ((color >>> 24) == 0) return;
        for (int i = 0; i <= half; i++) {
            int hw = pointsUp ? i : half - i;
            int y = cy - half / 2 + i;
            c.fill(cx - hw, y, cx + hw + 1, y + 1, color);
        }
    }

    /** Wraps text to {@code maxWidth} pixels when drawn at small scale. Cached per (text, width). */
    static List<OrderedText> wrap(String s, int maxWidth) {
        return WRAPPED.computeIfAbsent(s + '\0' + maxWidth,
                k -> tr().wrapLines(Text.literal(s), (int) (maxWidth / SMALL)));
    }

    /** Draws pre-wrapped lines at small scale; each line is 7.5 px tall on screen. */
    static void smallLines(DrawContext c, List<OrderedText> lines, int x, int y, int color) {
        if ((color >>> 24) < 8) return;
        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.translate((float) x, (float) y);
        m.scale(SMALL, SMALL);
        int ly = 0;
        for (OrderedText line : lines) {
            c.drawText(tr(), line, 0, ly, color, false);
            ly += 10;
        }
        m.popMatrix();
    }
}
