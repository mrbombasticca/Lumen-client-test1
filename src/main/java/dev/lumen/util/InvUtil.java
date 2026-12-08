package dev.lumen.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

import java.util.function.Predicate;

public final class InvUtil {
    private InvUtil() {}

    /** Inventory index (0-8 hotbar, 9-35 main) of the first matching stack, hotbar first. -1 if none. */
    public static int find(Predicate<ItemStack> filter) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null) return -1;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isEmpty() && filter.test(s)) return i;
        }
        return -1;
    }

    /** Hotbar-only variant of {@link #find}. */
    public static int findHotbar(Predicate<ItemStack> filter) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p == null) return -1;
        PlayerInventory inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (!s.isEmpty() && filter.test(s)) return i;
        }
        return -1;
    }

    /**
     * Makes the stack at {@code index} the held item.
     *
     * @return true if it is held right now; false if it had to be swapped in from the main
     *         inventory, in which case it is usable on the next tick.
     */
    public static boolean equip(int index) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.interactionManager == null) return false;
        PlayerInventory inv = p.getInventory();
        if (index < 9) {
            if (inv.getSelectedSlot() != index) inv.setSelectedSlot(index);
            return true;
        }
        mc.interactionManager.clickSlot(p.playerScreenHandler.syncId, index, inv.getSelectedSlot(), SlotActionType.SWAP, p);
        return false;
    }
}
