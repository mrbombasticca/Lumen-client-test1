package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.InvUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.client.option.KeyBinding;

import java.util.Set;

/**
 * Eats food from your hotbar when hunger drops to the chosen level, then switches back to the
 * item you were holding. Food must be in the hotbar (nothing is moved around in your inventory).
 */
public final class AutoEat extends Module {
    private static final Set<Item> AVOID = Set.of(
            Items.ROTTEN_FLESH, Items.SPIDER_EYE, Items.POISONOUS_POTATO,
            Items.PUFFERFISH, Items.CHORUS_FRUIT, Items.SUSPICIOUS_STEW);

    private final NumberSetting threshold = add(new NumberSetting("Eat below",
            "Start eating at or below this hunger level (20 = full).", 14, 1, 19, 1));
    private final BoolSetting golden = add(new BoolSetting("Golden apples",
            "Allow eating golden apples when hungry.", false));

    private boolean eating;
    private int previousSlot = -1;

    public AutoEat() {
        super("Auto Eat", "Eats hotbar food when you get hungry", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        stop();
    }

    @Override
    public void onWorldLeave() {
        eating = false;
        previousSlot = -1;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.interactionManager == null) return;

        if (mc.currentScreen != null) {
            if (eating) stop();
            return;
        }
        if (eating) {
            if (!p.isUsingItem()) stop(); // finished (or interrupted); re-evaluate next tick
            return;
        }
        if (p.isUsingItem()) return;      // the player is busy with something else (bow, shield, ...)

        if (p.getHungerManager().getFoodLevel() > threshold.intValue()) return;
        int slot = InvUtil.findHotbar(this::isFood);
        if (slot < 0) return;

        if (previousSlot < 0) previousSlot = p.getInventory().getSelectedSlot();
        InvUtil.equip(slot);
        // Start eating directly (so we never open a chest or press a button you are looking at)...
        ActionResult result = mc.interactionManager.interactItem(p, Hand.MAIN_HAND);
        if (result.isAccepted() && p.isUsingItem()) {
            eating = true;
            mc.options.useKey.setPressed(true); // ...and hold use, otherwise vanilla cancels the meal
        } else {
            restoreSlot(p);
        }
    }

    private void stop() {
        if (eating) {
            KeyBinding.updatePressedStates();
            eating = false;
        }
        if (mc.player != null) restoreSlot(mc.player);
    }

    private void restoreSlot(ClientPlayerEntity p) {
        if (previousSlot >= 0) {
            p.getInventory().setSelectedSlot(previousSlot);
            previousSlot = -1;
        }
    }

    private boolean isFood(ItemStack stack) {
        if (!stack.contains(DataComponentTypes.FOOD)) return false;
        Item item = stack.getItem();
        if (AVOID.contains(item)) return false;
        return golden.get() || (item != Items.GOLDEN_APPLE && item != Items.ENCHANTED_GOLDEN_APPLE);
    }
}
