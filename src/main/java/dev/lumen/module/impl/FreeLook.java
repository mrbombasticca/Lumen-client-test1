package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Projection;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/**
 * Hold the key and the mouse turns the camera, not your character, so you can look around while you keep
 * walking and aiming. The camera floats behind you and is never blocked by walls.
 * CameraMixin places the camera each frame; EntityMixin sends the mouse movement here.
 */
public final class FreeLook extends Module {
    private static FreeLook active;

    public static FreeLook current() {
        return active;
    }

    private final NumberSetting distance = add(new NumberSetting("Distance",
            "How far behind you the camera floats, in blocks.", 4.0, 1.5, 12, 0.5));

    private double x, y, z;
    private float yaw, pitch;

    public FreeLook() {
        super("Free Look", "Hold the key to look around freely; the camera passes through walls", Category.MOVEMENT);
    }

    @Override
    protected int defaultKey() {
        return GLFW.GLFW_KEY_LEFT_ALT;
    }

    @Override
    public boolean holdToEnable() {
        return true;
    }

    @Override
    protected boolean onEnable() {
        ClientPlayerEntity p = mc.player;
        if (p == null) return false;
        yaw = p.getYaw();
        pitch = p.getPitch();
        active = this;
        return true;
    }

    @Override
    protected void onDisable() {
        if (active == this) active = null;
    }

    @Override
    public void onWorldLeave() {
        setEnabled(false);
    }

    public void rotate(double cursorDeltaX, double cursorDeltaY) {
        yaw += (float) (cursorDeltaX * 0.15);
        pitch = MathHelper.clamp(pitch + (float) (cursorDeltaY * 0.15), -90f, 90f);
    }

    /** Called once per frame by the camera hook: puts the camera behind the player along the free-look direction. */
    public void place(Entity focused) {
        Vec3d pos = focused.getLerpedPos(Projection.partial());
        double eyeY = pos.y + (focused.getEyeY() - focused.getY());
        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);
        double fx = -Math.sin(yr) * Math.cos(pr);
        double fy = -Math.sin(pr);
        double fz = Math.cos(yr) * Math.cos(pr);
        double d = distance.value();
        x = pos.x - fx * d;
        y = eyeY - fy * d;
        z = pos.z - fz * d;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }
}
