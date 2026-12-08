package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Chat;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;

/**
 * Detached camera. Three small pieces cooperate:
 * <ul>
 *   <li>CameraMixin overrides the render camera each frame with this module's position/rotation,</li>
 *   <li>EntityMixin sends mouse look to this module instead of the player,</li>
 *   <li>the player's input handler is swapped for one that reports no movement, so the real
 *       player stays put (and keeps its rotation) while you fly around.</li>
 * </ul>
 * Movement is integrated per rendered frame, so it is smooth at any frame rate.
 */
public final class Freecam extends Module {
    private static Freecam active;

    /** The running instance, or null when Freecam is off. Cheap enough to call from hot paths. */
    public static Freecam current() {
        return active;
    }

    public static boolean isActive() {
        return active != null;
    }

    private final NumberSetting speed = add(new NumberSetting("Speed",
            "Camera speed in blocks per second.", 12, 1, 100, 0.5));
    private final NumberSetting boost = add(new NumberSetting("Sprint boost",
            "Speed multiplier while holding the sprint key.", 2.5, 1, 6, 0.25));

    private double x, y, z;
    private float yaw, pitch;
    private long lastNs;
    private Input savedInput;
    private FreecamInput ownInput;

    public Freecam() {
        super("Freecam", "Fly a detached camera while your character stays put", Category.RENDER);
    }

    /** Camera state is tied to the current world and player, so it is never restored on launch. */
    @Override
    public boolean persistsEnabled() {
        return false;
    }

    // ---- lifecycle ----------------------------------------------------------------------------

    @Override
    protected boolean onEnable() {
        ClientPlayerEntity p = mc.player;
        if (p == null) return false;

        Vec3d eye = p.getEyePos();
        x = eye.x;
        y = eye.y;
        z = eye.z;
        yaw = p.getYaw();
        pitch = p.getPitch();
        lastNs = 0L;

        savedInput = p.input;
        ownInput = new FreecamInput(mc.options);
        p.input = ownInput;
        active = this;
        Chat.status("Freecam on. WASD, Space/Shift to fly, sprint to go faster.");
        return true;
    }

    @Override
    protected void onDisable() {
        if (active == this) active = null;
        ClientPlayerEntity p = mc.player;
        if (p != null && p.input == ownInput && savedInput != null) {
            p.input = savedInput;
        }
        savedInput = null;
        ownInput = null;
    }

    @Override
    public void onWorldLeave() {
        setEnabled(false);
    }

    @Override
    public void onTick() {
        // A respawn or dimension change creates a new player object: our input swap is gone, stop cleanly.
        ClientPlayerEntity p = mc.player;
        if (p == null || p.input != ownInput) {
            Chat.warn("Freecam was turned off because the player changed.");
            setEnabled(false);
        }
    }

    // ---- called by the mixins -----------------------------------------------------------------

    /** Advances the camera by the time since the last rendered frame. Called once per frame. */
    public void step() {
        long now = System.nanoTime();
        double dt = lastNs == 0L ? 0.0 : Math.min((now - lastNs) / 1.0e9, 0.1);
        lastNs = now;
        if (dt <= 0.0) return;

        GameOptions o = mc.options;
        float forward = (o.forwardKey.isPressed() ? 1f : 0f) - (o.backKey.isPressed() ? 1f : 0f);
        float strafe = (o.leftKey.isPressed() ? 1f : 0f) - (o.rightKey.isPressed() ? 1f : 0f);
        float vertical = (o.jumpKey.isPressed() ? 1f : 0f) - (o.sneakKey.isPressed() ? 1f : 0f);

        double yawRad = yaw * MathHelper.RADIANS_PER_DEGREE;
        double sin = MathHelper.sin((float) yawRad);
        double cos = MathHelper.cos((float) yawRad);
        double dx = -sin * forward + cos * strafe;
        double dz = cos * forward + sin * strafe;
        double len = Math.sqrt(dx * dx + dz * dz);
        if (len > 1.0E-4) {
            dx /= len;
            dz /= len;
        }

        double perSecond = speed.value() * (o.sprintKey.isPressed() ? boost.value() : 1.0);
        double d = perSecond * dt;
        x += dx * d;
        y += vertical * d;
        z += dz * d;
    }

    /** Same sensitivity curve as vanilla look: 0.15 degrees per mouse unit. */
    public void rotate(double cursorDeltaX, double cursorDeltaY) {
        yaw += (float) (cursorDeltaX * 0.15);
        pitch = MathHelper.clamp(pitch + (float) (cursorDeltaY * 0.15), -90f, 90f);
    }

    public double x() { return x; }
    public double y() { return y; }
    public double z() { return z; }
    public float yaw() { return yaw; }
    public float pitch() { return pitch; }

    /** Keyboard input that reports "no keys pressed" so the real player does not move. */
    private static final class FreecamInput extends KeyboardInput {
        FreecamInput(GameOptions options) {
            super(options);
        }

        @Override
        public void tick() {
            super.tick();
            this.playerInput = new PlayerInput(false, false, false, false, false, false, false);
            this.movementVector = Vec2f.ZERO;
        }
    }
}
