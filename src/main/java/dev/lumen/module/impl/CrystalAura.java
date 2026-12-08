package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;

/**
 * Event-driven: reacts to end crystals appearing instead of scanning the world every tick.
 * Each crystal is queued once, attacked once after the configured delay, then forgotten.
 */
public final class CrystalAura extends Module {
    private static final int EXPIRE_TICKS = 40;   // give up on crystals we can't reach in time
    private static final int PLACED_SLOTS = 8;

    private final NumberSetting delay = add(new NumberSetting("Attack delay",
            "Ticks to wait after the crystal appears before hitting it.", 1, 0, 10, 1));
    private final NumberSetting range = add(new NumberSetting("Range",
            "Maximum distance to the crystal, in blocks.", 4.5, 1, 6, 0.1));
    private final BoolSetting ownOnly = add(new BoolSetting("Only my crystals",
            "Only hit crystals you placed. Off = any crystal that appears in range.", true));

    private static final class Target {
        final EndCrystalEntity crystal;
        final int attackAt;
        final int expireAt;

        Target(EndCrystalEntity crystal, int attackAt, int expireAt) {
            this.crystal = crystal;
            this.attackAt = attackAt;
            this.expireAt = expireAt;
        }
    }

    private final ArrayList<Target> pending = new ArrayList<>(8);
    private final IntOpenHashSet attacked = new IntOpenHashSet();
    // Positions where the player just used a crystal item (packed BlockPos) and when that expires.
    private final long[] placedPos = new long[PLACED_SLOTS];
    private final int[] placedExpiry = new int[PLACED_SLOTS];
    private int placedCount;
    private int ticks;

    public CrystalAura() {
        super("Crystal Aura", "Detonates end crystals right after they are placed", Category.COMBAT);
    }

    @Override
    protected void onDisable() {
        reset();
    }

    @Override
    public void onWorldLeave() {
        reset();
    }

    private void reset() {
        pending.clear();
        attacked.clear();
        placedCount = 0;
    }

    @Override
    public void onUseBlock(PlayerEntity player, Hand hand, BlockHitResult hit) {
        if (!ownOnly.get() || !player.getStackInHand(hand).isOf(Items.END_CRYSTAL)) return;
        // The crystal entity spawns on the block above the one that was clicked.
        int slot = placedCount < PLACED_SLOTS ? placedCount++ : 0;
        placedPos[slot] = hit.getBlockPos().up().asLong();
        placedExpiry[slot] = ticks + EXPIRE_TICKS;
    }

    @Override
    public void onEntityLoad(Entity entity) {
        if (!(entity instanceof EndCrystalEntity crystal)) return;
        if (ownOnly.get() && !consumePlacement(crystal.getBlockPos().asLong())) return;
        pending.add(new Target(crystal, ticks + delay.intValue(), ticks + EXPIRE_TICKS));
    }

    private boolean consumePlacement(long packedPos) {
        for (int i = 0; i < placedCount; i++) {
            if (placedPos[i] == packedPos && placedExpiry[i] >= ticks) {
                int last = --placedCount;
                placedPos[i] = placedPos[last];
                placedExpiry[i] = placedExpiry[last];
                return true;
            }
        }
        return false;
    }

    @Override
    public void onTick() {
        ticks++;
        if (pending.isEmpty()) return;

        ClientPlayerEntity player = mc.player;
        if (player == null || mc.interactionManager == null) return;

        double maxSq = range.value() * range.value();
        for (int i = pending.size() - 1; i >= 0; i--) {
            Target t = pending.get(i);
            EndCrystalEntity crystal = t.crystal;

            if (crystal.isRemoved() || ticks > t.expireAt || attacked.contains(crystal.getId())) {
                removeAt(i);
                continue;
            }
            if (ticks < t.attackAt) continue;
            if (distanceSq(player, crystal) > maxSq) continue; // keep waiting until it is in range or expires

            mc.interactionManager.attackEntity(player, crystal);
            player.swingHand(Hand.MAIN_HAND);
            if (attacked.size() > 256) attacked.clear();
            attacked.add(crystal.getId());
            removeAt(i);
        }
    }

    /** O(1) removal; safe because the caller iterates backwards. */
    private void removeAt(int i) {
        int last = pending.size() - 1;
        pending.set(i, pending.get(last));
        pending.remove(last);
    }

    /** Squared distance from the player's eyes to the closest point of the crystal's hitbox. */
    private static double distanceSq(ClientPlayerEntity player, EndCrystalEntity crystal) {
        Vec3d eye = player.getEyePos();
        Box box = crystal.getBoundingBox();
        double dx = MathHelper.clamp(eye.x, box.minX, box.maxX) - eye.x;
        double dy = MathHelper.clamp(eye.y, box.minY, box.maxY) - eye.y;
        double dz = MathHelper.clamp(eye.z, box.minZ, box.maxZ) - eye.z;
        return dx * dx + dy * dy + dz * dz;
    }
}
