package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.projectile.FishingBobberEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;

/**
 * Hold a fishing rod. When the bobber is pulled under (a bite) the rod is reeled in, and
 * optionally cast again. Bites are detected from the bobber's movement.
 */
public final class AutoFish extends Module {
    private static final int SETTLE_TICKS = 40;   // ignore the bobber right after casting
    private static final int CAST_WAIT = 20;      // wait for the bobber to appear before judging

    private final NumberSetting reelDelay = add(new NumberSetting("Reel delay",
            "Ticks to wait after a bite before reeling in.", 2, 0, 20, 1));
    private final NumberSetting recastDelay = add(new NumberSetting("Recast delay",
            "Ticks to wait after reeling in before casting again.", 20, 5, 100, 1));
    private final BoolSetting autoCast = add(new BoolSetting("Auto cast",
            "Cast again automatically (and cast when you enable it).", true));

    private int cooldown;
    private boolean reelPending;

    public AutoFish() {
        super("Auto Fish", "Reels in fish and recasts for you", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        cooldown = 0;
        reelPending = false;
    }

    @Override
    public void onWorldLeave() {
        cooldown = 0;
        reelPending = false;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.interactionManager == null || mc.currentScreen != null) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }

        Hand hand = p.getMainHandStack().isOf(Items.FISHING_ROD) ? Hand.MAIN_HAND
                : p.getOffHandStack().isOf(Items.FISHING_ROD) ? Hand.OFF_HAND : null;
        if (hand == null) {
            reelPending = false;
            return;
        }

        FishingBobberEntity bobber = p.fishHook;
        if (bobber == null) {
            reelPending = false;
            if (autoCast.get()) {
                use(p, hand);
                cooldown = CAST_WAIT;
            }
            return;
        }

        if (reelPending) {
            reelPending = false;
            use(p, hand);
            cooldown = recastDelay.intValue();
            return;
        }
        if (isBite(bobber)) {
            reelPending = true;
            cooldown = reelDelay.intValue();
        }
    }

    /** A bite yanks a settled bobber downwards in the water. */
    private static boolean isBite(FishingBobberEntity bobber) {
        if (bobber.age < SETTLE_TICKS || !bobber.isTouchingWater()) return false;
        Vec3d v = bobber.getVelocity();
        return v.y < -0.06 && v.x * v.x + v.z * v.z < 0.01;
    }

    private void use(ClientPlayerEntity p, Hand hand) {
        mc.interactionManager.interactItem(p, hand);
        p.swingHand(hand);
    }
}
