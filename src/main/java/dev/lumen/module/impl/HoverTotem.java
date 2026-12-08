package dev.lumen.module.impl;

import dev.lumen.mixin.HandledScreenAccessor;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.gui.screen.ingame.CreativeInventoryScreen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;

/** Moves a Totem of Undying to the offhand as soon as the cursor hovers over it in a container. */
public final class HoverTotem extends Module {
    /** Button id the server interprets as "swap with offhand" for SWAP clicks. */
    private static final int OFFHAND_BUTTON = 40;

    private final NumberSetting delay = add(new NumberSetting("Delay",
            "Ticks to wait between swaps (0 = as fast as possible).", 1, 0, 10, 1));

    private int cooldown;

    public HoverTotem() {
        super("Hover Totem", "Hover a totem in your inventory to equip it in the offhand", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        cooldown = 0;
    }

    @Override
    public void onTick() {
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        // Cheap early-outs first: nearly every tick no container is open.
        if (!(mc.currentScreen instanceof HandledScreen<?> screen) || screen instanceof CreativeInventoryScreen) return;

        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null) return;

        Slot hovered = ((HandledScreenAccessor) screen).lumen$getFocusedSlot();
        if (hovered == null || hovered.inventory != player.getInventory()) return; // empty / not the player's own slot
        if (!hovered.hasStack() || !hovered.getStack().isOf(Items.TOTEM_OF_UNDYING)) return;
        if (player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) return;         // already equipped

        ScreenHandler handler = screen.getScreenHandler();
        if (!handler.getCursorStack().isEmpty()) return;                           // don't fight a held stack

        mc.interactionManager.clickSlot(handler.syncId, hovered.id, OFFHAND_BUTTON, SlotActionType.SWAP, player);
        cooldown = delay.intValue();
    }
}
