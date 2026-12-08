package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.option.SimpleOption;
import org.lwjgl.glfw.GLFW;

/**
 * Optical zoom. GameRendererMixin passes the world field of view through {@link #apply}; the zoom level is
 * eased per rendered frame, so it is smooth at any frame rate. If that hook is not running (a game update
 * changed it), the module notices and changes the FOV option while the key is held instead.
 */
public final class Zoom extends Module {
    private static Zoom instance;
    private static volatile boolean mixinRan;

    private final NumberSetting factor = add(new NumberSetting("Zoom",
            "How much the view is magnified.", 4, 1.5, 12, 0.5));
    private final BoolSetting smooth = add(new BoolSetting("Smooth",
            "Animate zooming in and out.", true));

    private float current = 1f;
    private long lastNs;
    private int originalFov = -1;

    public Zoom() {
        super("Zoom", "Hold the bind key (C by default) to zoom in", Category.RENDER);
        instance = this;
    }

    /** Called by the mixin every frame; proves the hook is alive. */
    public static void noteMixin() {
        mixinRan = true;
    }

    @Override
    protected int defaultKey() {
        return GLFW.GLFW_KEY_C;
    }

    @Override
    public boolean holdToEnable() {
        return true;
    }

    /** True while zoomed or still easing back, so the mixin can skip all work otherwise. */
    public static boolean active() {
        Zoom z = instance;
        return z != null && (z.isEnabled() || z.current > 1f);
    }

    public static float apply(float fov) {
        Zoom z = instance;
        return z == null ? fov : z.compute(fov);
    }

    @Override
    public void onTick() {
        if (mixinRan) {
            restoreFov();
            return;
        }
        // Fallback: the render hook is not running, so zoom by lowering the FOV option (limited to 30 degrees).
        SimpleOption<Integer> option = mc.options.getFov();
        if (originalFov < 0) originalFov = option.getValue();
        int target = Math.max(30, Math.round(originalFov / factor.floatValue()));
        if (option.getValue() != target) option.setValue(target);
    }

    @Override
    protected void onDisable() {
        restoreFov();
    }

    private void restoreFov() {
        if (originalFov >= 0) {
            mc.options.getFov().setValue(originalFov);
            originalFov = -1;
        }
    }

    private float compute(float fov) {
        long now = System.nanoTime();
        float dt = lastNs == 0L ? 0f : Math.min((now - lastNs) / 1.0e9f, 0.1f);
        lastNs = now;

        float target = isEnabled() ? factor.floatValue() : 1f;
        if (smooth.get()) {
            current += (target - current) * (1f - (float) Math.exp(-14f * dt));
            if (Math.abs(target - current) < 0.005f) current = target;
        } else {
            current = target;
        }
        if (current <= 1.001f) {
            current = 1f;
            lastNs = 0L;
            return fov;
        }
        // Magnify by the factor (not just divide the angle), so 4x really looks 4x closer.
        double half = Math.toRadians(fov) * 0.5;
        return (float) Math.toDegrees(2.0 * Math.atan(Math.tan(half) / current));
    }
}
