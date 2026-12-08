package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Hand;

import java.util.concurrent.ThreadLocalRandom;

/**
 * After you have been idle for the chosen time, does one small harmless action
 * (hop, turn a little or swing). Any input from you resets the timer.
 */
public final class AntiAfk extends Module {
    private static final int GRACE_TICKS = 10;

    private final NumberSetting interval = add(new NumberSetting("Interval",
            "Seconds of inactivity before an action is made.", 30, 5, 120, 1));
    private final ModeSetting action = add(new ModeSetting("Action",
            "What to do. Random picks one of the others each time.", 3,
            "Jump", "Rotate", "Swing", "Random"));

    private int idleTicks;
    private int grace;
    private boolean jumpHeld;
    private boolean seen;
    private double lastX, lastY, lastZ;
    private float lastYaw, lastPitch;

    public AntiAfk() {
        super("Anti AFK", "Small actions so you are not kicked for idling", Category.MISC);
    }

    @Override
    protected boolean onEnable() {
        idleTicks = 0;
        grace = 0;
        seen = false;
        return true;
    }

    @Override
    protected void onDisable() {
        releaseJump();
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null) return;

        if (jumpHeld) releaseJump();
        if (grace > 0) {
            grace--;
            snapshot(p);
            return;
        }
        if (!seen || playerIsActive(p)) {
            idleTicks = 0;
            seen = true;
            snapshot(p);
            return;
        }
        if (++idleTicks < interval.intValue() * 20) return;

        idleTicks = 0;
        grace = GRACE_TICKS;
        perform(p);
        snapshot(p);
    }

    private void perform(ClientPlayerEntity p) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int mode = action.index();
        if (mode == 3) mode = rng.nextInt(3);
        switch (mode) {
            case 0 -> {
                mc.options.jumpKey.setPressed(true);
                jumpHeld = true;
            }
            case 1 -> p.setYaw(p.getYaw() + (rng.nextBoolean() ? 1 : -1) * (3f + rng.nextFloat() * 7f));
            default -> p.swingHand(Hand.MAIN_HAND);
        }
    }

    private void releaseJump() {
        if (jumpHeld) {
            KeyBinding.updatePressedStates();
            jumpHeld = false;
        }
    }

    private boolean playerIsActive(ClientPlayerEntity p) {
        GameOptions o = mc.options;
        if (o.forwardKey.isPressed() || o.backKey.isPressed() || o.leftKey.isPressed() || o.rightKey.isPressed()
                || o.jumpKey.isPressed() || o.sneakKey.isPressed() || o.attackKey.isPressed() || o.useKey.isPressed()) {
            return true;
        }
        return Math.abs(p.getX() - lastX) > 1.0E-3 || Math.abs(p.getY() - lastY) > 1.0E-3
                || Math.abs(p.getZ() - lastZ) > 1.0E-3
                || Math.abs(p.getYaw() - lastYaw) > 0.01f || Math.abs(p.getPitch() - lastPitch) > 0.01f;
    }

    private void snapshot(ClientPlayerEntity p) {
        lastX = p.getX();
        lastY = p.getY();
        lastZ = p.getZ();
        lastYaw = p.getYaw();
        lastPitch = p.getPitch();
    }
}
