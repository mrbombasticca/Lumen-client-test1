package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.GridSetting;
import dev.lumen.util.Chat;
import net.minecraft.client.gui.screen.ingame.CrafterScreen;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.c2s.play.SlotChangedStateC2SPacket;
import net.minecraft.screen.CrafterScreenHandler;

/**
 * Configures a crafter's nine slots to match the saved pattern when its GUI opens.
 * A slot ticked in the pattern is left enabled (accepts ingredients); an unticked slot is disabled.
 */
public final class AutoCrafter extends Module {
    /** The server syncs slot states a moment after the screen opens; wait before reading them. */
    private static final int SETTLE_TICKS = 3;

    private final GridSetting pattern = add(new GridSetting("Pattern",
            "Click slots to toggle. Lit slots stay enabled, dark ones get disabled."));
    private final BoolSetting reEnable = add(new BoolSetting("Re-enable slots",
            "Also enable slots that are lit in the pattern but currently disabled.", true));

    private int appliedSyncId = -1;
    private int settle;

    public AutoCrafter() {
        super("Auto Crafter", "Sets crafter slots to your saved 3x3 pattern", Category.PLAYER);
    }

    @Override
    protected void onDisable() {
        appliedSyncId = -1;
        settle = 0;
    }

    @Override
    public void onTick() {
        if (!(mc.currentScreen instanceof CrafterScreen screen)) {
            appliedSyncId = -1;
            settle = 0;
            return;
        }
        CrafterScreenHandler handler = screen.getScreenHandler();
        if (handler.syncId == appliedSyncId) return;
        if (++settle < SETTLE_TICKS) return;
        apply(handler);
        appliedSyncId = handler.syncId;
        settle = 0;
    }

    private void apply(CrafterScreenHandler handler) {
        ClientPlayNetworkHandler network = mc.getNetworkHandler();
        if (network == null) return;

        int changed = 0;
        for (int i = 0; i < GridSetting.SIZE; i++) {
            boolean wantEnabled = pattern.get(i);
            boolean isEnabled = !handler.isSlotDisabled(i);
            if (wantEnabled == isEnabled) continue;
            if (wantEnabled && !reEnable.get()) continue;
            // Never lock a slot that currently holds an item: that would break the layout.
            if (!wantEnabled && handler.getSlot(i).hasStack()) continue;
            network.sendPacket(new SlotChangedStateC2SPacket(i, handler.syncId, wantEnabled));
            changed++;
        }
    }
}
