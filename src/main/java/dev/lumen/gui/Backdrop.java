package dev.lumen.gui;

import net.minecraft.client.gui.DrawContext;

/**
 * Animated procedural backgrounds for the GUI (no image files needed). Each one is a handful of rectangles
 * and gradients, drawn only while the GUI is open.
 */
final class Backdrop {
    static final String[] NAMES = {"None", "Aurora", "Stars", "Grid", "Night drive"};

    private static final int STARS = 90;
    private static final float[] STAR_X = new float[STARS];
    private static final float[] STAR_Y = new float[STARS];
    private static final float[] STAR_P = new float[STARS];
    private static final int BUILDINGS = 28;
    private static final float[] BUILD_W = new float[BUILDINGS];
    private static final float[] BUILD_H = new float[BUILDINGS];

    static {
        java.util.Random r = new java.util.Random(7);
        for (int i = 0; i < STARS; i++) {
            STAR_X[i] = r.nextFloat();
            STAR_Y[i] = r.nextFloat();
            STAR_P[i] = r.nextFloat() * 6.28f;
        }
        for (int i = 0; i < BUILDINGS; i++) {
            BUILD_W[i] = 0.025f + r.nextFloat() * 0.035f;
            BUILD_H[i] = 0.05f + r.nextFloat() * 0.20f;
        }
    }

    private Backdrop() {}

    static void render(DrawContext c, int w, int h, int style, float alpha) {
        if (style <= 0 || alpha <= 0.01f) return;
        double t = (System.nanoTime() % 1_000_000_000_000L) / 1.0e9;
        switch (style) {
            case 1 -> aurora(c, w, h, t, alpha);
            case 2 -> stars(c, w, h, t, alpha);
            case 3 -> grid(c, w, h, t, alpha);
            default -> nightDrive(c, w, h, t, alpha);
        }
    }

    private static void aurora(DrawContext c, int w, int h, double t, float a) {
        int strips = 36;
        int sw = w / strips + 1;
        for (int i = 0; i < strips; i++) {
            double phase = i * 0.33 + t * 0.55;
            int top = (int) (h * (0.10 + 0.10 * Math.sin(phase * 0.7)));
            int height = (int) (h * (0.34 + 0.16 * Math.sin(phase)));
            int color = Draw.alpha(Theme.accentAt(i / (float) strips), a);
            int clear = Draw.alpha(color, 0f);
            int mid = top + height / 2;
            int x = i * w / strips;
            c.fillGradient(x, top, x + sw, mid, clear, Draw.alpha(color, a * 0.45f));
            c.fillGradient(x, mid, x + sw, top + height, Draw.alpha(color, a * 0.45f), clear);
        }
    }

    private static void stars(DrawContext c, int w, int h, double t, float a) {
        for (int i = 0; i < STARS; i++) {
            float twinkle = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * (0.6 + (i % 5) * 0.25) + STAR_P[i]));
            int x = (int) (((STAR_X[i] + t * 0.004 * (1 + i % 3)) % 1.0) * w);
            int y = (int) (STAR_Y[i] * h);
            int size = i % 7 == 0 ? 2 : 1;
            int color = Draw.alpha(i % 4 == 0 ? Theme.accentAt(STAR_X[i]) : 0xFFFFFFFF, a * twinkle);
            c.fill(x, y, x + size, y + size, color);
        }
    }

    private static void grid(DrawContext c, int w, int h, double t, float a) {
        int horizon = (int) (h * 0.55);
        int accent = Theme.accent();
        c.fillGradient(0, horizon - h / 8, w, horizon, Draw.alpha(accent, 0f), Draw.alpha(accent, a * 0.25f));
        double scroll = (t * 0.35) % 1.0;
        for (int i = 0; i < 14; i++) {
            double f = (i + scroll) / 14.0;
            int y = horizon + (int) (f * f * (h - horizon));
            c.fill(0, y, w, y + 1, Draw.alpha(accent, a * (0.15f + 0.45f * (float) f)));
        }
        for (int i = -12; i <= 12; i++) {
            int x = w / 2 + i * (w / 14);
            c.fill(x, horizon, x + 1, h, Draw.alpha(accent, a * 0.12f));
        }
    }

    private static void nightDrive(DrawContext c, int w, int h, double t, float a) {
        int horizon = (int) (h * 0.62);
        int accent = Theme.accent();
        int second = Theme.accentAt(1f);
        c.fillGradient(0, 0, w, horizon, Draw.alpha(0xFF05060F, a * 0.6f), Draw.alpha(second, a * 0.35f));
        c.fillGradient(0, horizon - h / 10, w, horizon, Draw.alpha(accent, 0f), Draw.alpha(accent, a * 0.30f));

        // skyline
        int x = 0;
        for (int i = 0; i < BUILDINGS && x < w; i++) {
            int bw = Math.max(6, (int) (BUILD_W[i] * w));
            int bh = (int) (BUILD_H[i] * h);
            c.fill(x, horizon - bh, x + bw, horizon, Draw.alpha(0xFF080A14, a * 0.9f));
            for (int wy = horizon - bh + 4; wy < horizon - 3; wy += 6) {
                if (((wy + x) / 6) % 3 != 0) c.fill(x + 2, wy, x + 3, wy + 2, Draw.alpha(0xFFFFE9A8, a * 0.55f));
            }
            x += bw + 1;
        }

        // road
        c.fill(0, horizon, w, h, Draw.alpha(0xFF0B0C14, a * 0.92f));
        int lanes = 3;
        int roadH = h - horizon;
        double dash = (t * 90) % 40;
        for (int lane = 1; lane < lanes; lane++) {
            int y = horizon + lane * roadH / lanes;
            for (double dx = -40 + dash; dx < w; dx += 40) {
                c.fill((int) dx, y, (int) dx + 18, y + 1, Draw.alpha(0xFFB8BCCB, a * 0.35f));
            }
        }

        // cars: bodies with lights, driving left and right
        for (int i = 0; i < 9; i++) {
            int lane = i % lanes;
            boolean toRight = lane % 2 == 0;
            double speed = 40 + (i * 13) % 55;
            double pos = ((i * 137 + t * speed * (toRight ? 1 : -1)) % (w + 80) + (w + 80)) % (w + 80) - 40;
            int y = horizon + lane * roadH / lanes + roadH / (lanes * 2) - 3;
            int cx = (int) pos;
            c.fill(cx, y, cx + 16, y + 6, Draw.alpha(0xFF161826, a));
            c.fill(cx + 3, y - 3, cx + 12, y, Draw.alpha(0xFF1E2133, a));
            int light = toRight ? 0xFFFFF4C2 : 0xFFFF3B4D;
            c.fill(toRight ? cx + 14 : cx, y + 1, toRight ? cx + 16 : cx + 2, y + 4, Draw.alpha(light, a));
            c.fillGradient(toRight ? cx + 16 : cx - 14, y + 1, toRight ? cx + 30 : cx, y + 4,
                    Draw.alpha(light, toRight ? a * 0.35f : 0f), Draw.alpha(light, toRight ? 0f : a * 0.35f));
        }
    }
}
