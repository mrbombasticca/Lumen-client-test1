package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Velocity-based flight. Reads the movement keys directly and sets the player's velocity at the
 * start of each tick, so setting changes apply immediately and no abilities state needs restoring.
 */
public final class Flight extends Module {
    private static final double TICKS_PER_SECOND = 20.0;

    private final NumberSetting speed = add(new NumberSetting("Speed",
            "Horizontal speed in blocks per second.", 10, 1, 40, 0.5));
    private final NumberSetting verticalSpeed = add(new NumberSetting("Vertical speed",
            "Ascend (jump) and descend (sneak) speed in blocks per second.", 6, 1, 30, 0.5));
    private final BoolSetting smooth = add(new BoolSetting("Smooth acceleration",
            "Ease into and out of movement instead of starting instantly.", true));
    private final NumberSetting acceleration = add(new NumberSetting("Acceleration",
            "Higher is snappier. Only used with smooth acceleration.", 0.3, 0.05, 1.0, 0.05));

    // Own velocity state so vanilla drag/friction never leaks into the smoothing.
    private double vx, vy, vz;

    public Flight() {
        super("Flight", "Configurable free flight", Category.MOVEMENT);
    }

    @Override
    protected boolean onEnable() {
        ClientPlayerEntity p = mc.player;
        if (p != null) {
            Vec3d v = p.getVelocity();
            vx = v.x;
            vy = v.y;
            vz = v.z;
        } else {
            vx = vy = vz = 0;
        }
        return true;
    }

    @Override
    public void onPreTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || p.hasVehicle() || p.isSpectator()) return;

        GameOptions o = mc.options;
        // While Freecam owns the keys the player must hover in place, not fly away.
        boolean keysFree = !Freecam.isActive();
        float forward = keysFree ? (o.forwardKey.isPressed() ? 1f : 0f) - (o.backKey.isPressed() ? 1f : 0f) : 0f;
        float strafe = keysFree ? (o.leftKey.isPressed() ? 1f : 0f) - (o.rightKey.isPressed() ? 1f : 0f) : 0f;
        float vertical = keysFree ? (o.jumpKey.isPressed() ? 1f : 0f) - (o.sneakKey.isPressed() ? 1f : 0f) : 0f;

        double yaw = p.getYaw() * MathHelper.RADIANS_PER_DEGREE;
        double sin = MathHelper.sin((float) yaw);
        double cos = MathHelper.cos((float) yaw);

        double dx = -sin * forward + cos * strafe;
        double dz = cos * forward + sin * strafe;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 1.0E-4) {
            dx /= len;
            dz /= len;
        }

        double h = speed.value() / TICKS_PER_SECOND;
        double v = verticalSpeed.value() / TICKS_PER_SECOND;
        double tx = dx * h;
        double ty = vertical * v;
        double tz = dz * h;

        double a = smooth.get() ? acceleration.value() : 1.0;
        vx += (tx - vx) * a;
        vy += (ty - vy) * a;
        vz += (tz - vz) * a;
        // Snap tiny residuals to zero so the player doesn't creep.
        if (Math.abs(vx) < 1.0E-4) vx = 0;
        if (Math.abs(vy) < 1.0E-4) vy = 0;
        if (Math.abs(vz) < 1.0E-4) vz = 0;

        p.setVelocity(vx, vy, vz);
    }
}
