package dev.lumen.gui;

import net.minecraft.client.gui.DrawContext;
import org.joml.Matrix3x2fStack;

/** A short loading animation played once, the first time you are in a world after starting the game. */
final class Splash {
    private static final float DURATION = 3.2f;
    private static final String[] STEPS = {"Loading modules", "Reading config", "Hooking events", "Building overlay", "Ready"};
    private static final String[] LETTERS = {"L", "U", "M", "E", "N"};

    private static long startNs;
    private static boolean done;

    private Splash() {}

    static void render(DrawContext c, int sw, int sh) {
        if (done) return;
        long now = System.nanoTime();
        if (startNs == 0L) startNs = now;
        float t = (now - startNs) / 1.0e9f;
        if (t >= DURATION) {
            done = true;
            return;
        }
        float fadeIn = Math.min(1f, t / 0.35f);
        float fadeOut = t > DURATION - 0.5f ? (DURATION - t) / 0.5f : 1f;
        float a = Math.max(0f, Math.min(1f, Math.min(fadeIn, fadeOut)));
        float progress = Math.min(1f, t / (DURATION - 0.6f));
        float eased = 1f - (1f - progress) * (1f - progress);

        c.fill(0, 0, sw, sh, Draw.alpha(0xFF05060C, a * 0.88f));
        Backdrop.render(c, sw, sh, 1, a * 0.8f);

        // logo, three times bigger than normal text
        Matrix3x2fStack m = c.getMatrices();
        float scale = 3f;
        int logoW = 0;
        for (String l : LETTERS) logoW += Draw.width(l) + 2;
        m.pushMatrix();
        m.translate(sw / 2f - logoW * scale / 2f, sh / 2f - 36f);
        m.scale(scale, scale);
        int lx = 0;
        for (int i = 0; i < LETTERS.length; i++) {
            Draw.bold(c, LETTERS[i], lx, 0, Draw.alpha(Theme.accentAt(i / 4f), a));
            lx += Draw.width(LETTERS[i]) + 2;
        }
        m.popMatrix();

        String sub = "C L I E N T";
        Draw.small(c, sub, (sw - Draw.smallWidth(sub)) / 2, sh / 2 - 6, Draw.alpha(Theme.TEXT_DIM, a));

        int barW = 150;
        int bx = (sw - barW) / 2;
        int by = sh / 2 + 10;
        Draw.rrect(c, bx, by, barW, 4, 2, Draw.alpha(0xFF2A2D3B, a));
        int fill = Math.max(3, (int) (barW * eased));
        for (int x = 0; x < fill; x++) {
            c.fill(bx + x, by, bx + x + 1, by + 4, Draw.alpha(Theme.accentAt(x / (float) barW), a));
        }

        String step = STEPS[Math.min(STEPS.length - 1, (int) (progress * STEPS.length))];
        Draw.small(c, step + "...", (sw - Draw.smallWidth(step + "...")) / 2, by + 10, Draw.alpha(Theme.TEXT_DIM, a));
    }
}
