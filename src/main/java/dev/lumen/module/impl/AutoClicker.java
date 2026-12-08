package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Friends;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;

/**
 * Clicks for you at a steady rate while you hold the mouse button. Left click attacks whatever you aim at
 * (and swings at the air when there is nothing); mining blocks is left to vanilla. Right click uses the held
 * item or the block you aim at.
 */
public final class AutoClicker extends Module {
    private final ModeSetting button = add(new ModeSetting("Button",
            "Which mouse button to click.", 0, "Left", "Right"));
    private final NumberSetting cps = add(new NumberSetting("Clicks per second",
            "How fast to click (the game ticks 20 times a second, so 20 is the maximum).", 8, 1, 20, 1));
    private final BoolSetting holdRequired = add(new BoolSetting("Only while held",
            "Click only while you hold the mouse button. Off = click constantly.", true));
    private final BoolSetting respectCooldown = add(new BoolSetting("Respect cooldown",
            "Left click waits for the full attack cooldown (best damage).", false));
    private final BoolSetting swingAir = add(new BoolSetting("Swing at air",
            "Left click swings your arm even when nothing is in front of you.", true));

    private double budget;

    public AutoClicker() {
        super("Auto Clicker", "Clicks at a steady rate while you hold the button", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        budget = 0;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.interactionManager == null || mc.currentScreen != null) return;

        boolean right = button.index() == 1;
        KeyBinding key = right ? mc.options.useKey : mc.options.attackKey;
        if (holdRequired.get() && !key.isPressed()) {
            budget = 0;
            return;
        }
        if (right && p.isUsingItem()) return; // don't interrupt eating, drawing a bow, blocking...

        budget = Math.min(budget + cps.value() / 20.0, 1.5);
        if (budget < 1.0) return;

        if (right) {
            budget -= 1.0;
            clickRight(p);
        } else if (clickLeft(p)) {
            budget -= 1.0;
        }
    }

    /** @return false if the click is being held back (cooldown), so it is kept for the next tick. */
    private boolean clickLeft(ClientPlayerEntity p) {
        HitResult target = mc.crosshairTarget;
        if (target instanceof EntityHitResult hit && target.getType() == HitResult.Type.ENTITY) {
            if (hit.getEntity() instanceof PlayerEntity other && Friends.isFriend(other.getName().getString())) {
                budget = 0;
                return false; // friends are never attacked
            }
            if (respectCooldown.get() && p.getAttackCooldownProgress(0.5f) < 1f) {
                return false;
            }
            mc.interactionManager.attackEntity(p, hit.getEntity());
            p.swingHand(Hand.MAIN_HAND);
            return true;
        }
        if (target == null || target.getType() == HitResult.Type.MISS) {
            if (swingAir.get()) p.swingHand(Hand.MAIN_HAND);
            return true;
        }
        budget = 0; // aiming at a block: vanilla mining handles it
        return false;
    }

    private void clickRight(ClientPlayerEntity p) {
        HitResult target = mc.crosshairTarget;
        if (target instanceof BlockHitResult hit && target.getType() == HitResult.Type.BLOCK) {
            ActionResult result = mc.interactionManager.interactBlock(p, Hand.MAIN_HAND, hit);
            if (result.isAccepted()) p.swingHand(Hand.MAIN_HAND);
        } else {
            mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
        }
    }
}
