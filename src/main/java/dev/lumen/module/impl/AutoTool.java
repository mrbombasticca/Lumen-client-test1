package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;

/** While you mine a block, holds the hotbar tool that breaks it fastest. */
public final class AutoTool extends Module {
    private final BoolSetting restore = add(new BoolSetting("Switch back",
            "Return to the item you held once you stop mining.", true));

    private int previousSlot = -1;

    public AutoTool() {
        super("Auto Tool", "Picks the fastest hotbar tool for the block you mine", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        switchBack();
    }

    @Override
    public void onWorldLeave() {
        previousSlot = -1;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;

        HitResult target = mc.crosshairTarget;
        boolean mining = mc.currentScreen == null && mc.options.attackKey.isPressed()
                && !p.isUsingItem() && target instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK;
        if (!mining) {
            switchBack();
            return;
        }

        BlockState state = mc.world.getBlockState(((BlockHitResult) target).getBlockPos());
        if (state.isAir()) return;

        PlayerInventory inv = p.getInventory();
        int selected = inv.getSelectedSlot();
        int best = selected;
        float bestSpeed = inv.getStack(best).getMiningSpeedMultiplier(state);
        for (int i = 0; i < 9; i++) {
            ItemStack stack = inv.getStack(i);
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed + 0.01f) {
                best = i;
                bestSpeed = speed;
            }
        }
        if (best != selected) {
            if (previousSlot < 0) previousSlot = selected;
            inv.setSelectedSlot(best);
        }
    }

    private void switchBack() {
        if (previousSlot >= 0 && mc.player != null && restore.get()) {
            mc.player.getInventory().setSelectedSlot(previousSlot);
        }
        previousSlot = -1;
    }
}
