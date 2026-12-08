package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Chat;
import dev.lumen.util.InvUtil;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;

/**
 * Plant -> (bone meal | wait) -> chop -> repeat, on a single spot.
 *
 * The spot is the soil block you are looking at when you enable the module. Only single-sapling
 * species are offered (dark oak and pale oak need a 2x2 of saplings). Only logs of the same wood
 * type as the trunk base, connected to it and within a small box around the spot, are ever broken.
 */
public final class TreeFarmer extends Module {
    private enum State { PLANT, GROW, CHOP }

    private static final int MAX_BONE_MEAL = 24;      // per sapling, before giving up
    private static final int MAX_FAILED_PLACES = 10;
    private static final int BLOCKED_TIMEOUT = 200;   // ticks the spot may stay obstructed
    private static final int SCAN_RADIUS = 6;         // horizontal box around the trunk
    private static final int MAX_HEIGHT = 32;
    private static final int MAX_LOGS = 160;

    private final BoolSetting useBoneMeal = add(new BoolSetting("Use bone meal",
            "Apply bone meal until the tree grows. Off = wait for natural growth.", true));
    private final NumberSetting delay = add(new NumberSetting("Action delay",
            "Ticks between planting / bone meal actions.", 4, 1, 40, 1));
    private final ModeSetting sapling = add(new ModeSetting("Sapling",
            "Which sapling to plant. Any = first supported one found.", 0,
            "Any", "Oak", "Spruce", "Birch", "Jungle", "Acacia", "Cherry"));
    private final BoolSetting autoAxe = add(new BoolSetting("Auto axe",
            "Switch to an axe from your hotbar while chopping.", true));

    private BlockPos soil;
    private BlockPos base;          // block above the soil: where the sapling / trunk sits
    private State state = State.PLANT;
    private int cooldown;
    private int boneMealUsed;
    private int blockedTicks;
    private int failedPlaces;
    private boolean lightWarned;
    private boolean collected;
    private final ArrayList<BlockPos> logs = new ArrayList<>();

    public TreeFarmer() {
        super("Tree Farmer", "Plants, grows and chops a tree on the soil you look at", Category.PLAYER);
    }

    /** The farming spot is tied to a world position, so it is never restored on launch. */
    @Override
    public boolean persistsEnabled() {
        return false;
    }

    // ---- lifecycle ----------------------------------------------------------------------------

    @Override
    protected boolean onEnable() {
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;
        if (player == null || world == null) return false;

        HitResult hit = player.raycast(player.getBlockInteractionRange(), 0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            Chat.warn("Tree Farmer: look at the soil block you want to plant on, then enable.");
            return false;
        }
        BlockPos target = ((BlockHitResult) hit).getBlockPos();
        // Looking at an existing sapling or trunk base? Use the block below it.
        BlockState targeted = world.getBlockState(target);
        if (targeted.isIn(BlockTags.SAPLINGS) || targeted.isIn(BlockTags.LOGS)) {
            target = target.down();
        }
        if (!isValidSoil(world, target)) {
            Chat.warn("Tree Farmer: that block can't hold a sapling (needs dirt, grass, podzol, moss, mud or farmland).");
            return false;
        }

        soil = target.toImmutable();
        base = soil.up();
        BlockState above = world.getBlockState(base);
        state = above.isIn(BlockTags.SAPLINGS) ? State.GROW : above.isIn(BlockTags.LOGS) ? State.CHOP : State.PLANT;
        cooldown = 0;
        boneMealUsed = 0;
        blockedTicks = 0;
        failedPlaces = 0;
        lightWarned = false;
        collected = false;
        logs.clear();
        Chat.status("Tree Farmer anchored at " + soil.getX() + ", " + soil.getY() + ", " + soil.getZ());
        return true;
    }

    @Override
    protected void onDisable() {
        if (state == State.CHOP && mc.interactionManager != null) {
            mc.interactionManager.cancelBlockBreaking();
        }
        logs.clear();
        soil = null;
        base = null;
    }

    @Override
    public void onWorldLeave() {
        setEnabled(false);
    }

    private void fail(String reason) {
        Chat.warn("Tree Farmer stopped: " + reason);
        setEnabled(false);
    }

    // ---- main loop ----------------------------------------------------------------------------

    @Override
    public void onTick() {
        if (mc.currentScreen != null) return; // never act while a GUI is open
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;
        if (player == null || world == null || mc.interactionManager == null || base == null) return;

        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (!canReach(player, base)) {
            fail("the planting spot is out of reach. Move closer and enable again.");
            return;
        }

        switch (state) {
            case PLANT -> plant(player, world);
            case GROW -> grow(player, world);
            case CHOP -> chop(player, world);
        }
    }

    private void plant(ClientPlayerEntity player, ClientWorld world) {
        BlockState above = world.getBlockState(base);
        if (above.isIn(BlockTags.SAPLINGS)) {
            state = State.GROW;
            boneMealUsed = 0;
            return;
        }
        if (above.isIn(BlockTags.LOGS)) {
            state = State.CHOP;
            collected = false;
            return;
        }
        if (!above.isAir() && !above.isReplaceable()) {
            if (++blockedTicks > BLOCKED_TIMEOUT) {
                fail("the space above the soil is blocked.");
            } else {
                cooldown = delay.intValue();
            }
            return;
        }
        blockedTicks = 0;
        if (!isValidSoil(world, soil)) {
            fail("the soil block is gone or no longer valid.");
            return;
        }

        int slot = InvUtil.find(this::isWantedSapling);
        if (slot < 0) {
            fail("out of saplings.");
            return;
        }
        if (!InvUtil.equip(slot)) { // had to swap from the main inventory; place next tick
            cooldown = 1;
            return;
        }

        BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(soil).add(0, 0.5, 0), Direction.UP, soil, false);
        ActionResult result = mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) {
            player.swingHand(Hand.MAIN_HAND);
            failedPlaces = 0;
        } else if (++failedPlaces >= MAX_FAILED_PLACES) {
            fail("the sapling can't be placed here.");
            return;
        }
        cooldown = delay.intValue();
    }

    private void grow(ClientPlayerEntity player, ClientWorld world) {
        BlockState current = world.getBlockState(base);
        if (!current.isIn(BlockTags.SAPLINGS)) {
            if (current.isIn(BlockTags.LOGS)) {
                state = State.CHOP;
                collected = false;
            } else {
                state = State.PLANT; // sapling vanished (eaten by something, broken, ...)
            }
            return;
        }

        if (!useBoneMeal.get()) {
            if (!lightWarned && world.getLightLevel(base) < 9) {
                lightWarned = true;
                Chat.warn("Tree Farmer: light level is below 9, the sapling may never grow naturally.");
            }
            cooldown = 10; // natural growth: poll slowly
            return;
        }

        if (boneMealUsed >= MAX_BONE_MEAL) {
            fail("bone meal isn't growing the sapling (not enough room above it?).");
            return;
        }
        int slot = InvUtil.find(s -> s.isOf(Items.BONE_MEAL));
        if (slot < 0) {
            fail("out of bone meal.");
            return;
        }
        if (!InvUtil.equip(slot)) {
            cooldown = 1;
            return;
        }

        BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(base), Direction.UP, base, false);
        ActionResult result = mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
        if (result.isAccepted()) {
            player.swingHand(Hand.MAIN_HAND);
            boneMealUsed++;
        }
        cooldown = delay.intValue();
    }

    private void chop(ClientPlayerEntity player, ClientWorld world) {
        if (!collected) {
            collectLogs(player, world);
            collected = true;
        }

        while (!logs.isEmpty()) {
            BlockPos pos = logs.get(0);
            if (!world.getBlockState(pos).isIn(BlockTags.LOGS)) { // already gone
                logs.remove(0);
                continue;
            }
            if (!canReach(player, pos)) {
                // Sorted nearest-first, so everything after this one is out of reach too.
                Chat.warn("Tree Farmer: " + logs.size() + " log(s) are out of reach and were left standing.");
                logs.clear();
                break;
            }

            if (autoAxe.get()) {
                int axe = InvUtil.findHotbar(s -> s.isIn(ItemTags.AXES));
                if (axe >= 0) InvUtil.equip(axe);
            }
            Vec3d eye = player.getEyePos();
            Vec3d center = Vec3d.ofCenter(pos);
            Direction side = Direction.getFacing(eye.x - center.x, eye.y - center.y, eye.z - center.z);
            mc.interactionManager.updateBlockBreakingProgress(pos, side);
            player.swingHand(Hand.MAIN_HAND);
            return; // keep working on this log next tick
        }

        // Nothing left to chop: start the next cycle.
        mc.interactionManager.cancelBlockBreaking();
        state = State.PLANT;
        collected = false;
        boneMealUsed = 0;
        failedPlaces = 0;
        cooldown = delay.intValue();
    }

    // ---- helpers ------------------------------------------------------------------------------

    /** Breadth-first scan of connected logs of the trunk's own wood type, nearest first. */
    private void collectLogs(ClientPlayerEntity player, ClientWorld world) {
        logs.clear();
        BlockState baseState = world.getBlockState(base);
        if (!baseState.isIn(BlockTags.LOGS)) return;
        Block species = baseState.getBlock();

        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        HashSet<BlockPos> seen = new HashSet<>();
        queue.add(base);
        seen.add(base);

        while (!queue.isEmpty() && logs.size() < MAX_LOGS) {
            BlockPos cur = queue.poll();
            if (!world.getBlockState(cur).isOf(species)) continue;
            logs.add(cur);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos n = cur.add(dx, dy, dz);
                        if (Math.abs(n.getX() - base.getX()) > SCAN_RADIUS
                                || Math.abs(n.getZ() - base.getZ()) > SCAN_RADIUS) continue;
                        int rel = n.getY() - base.getY();
                        if (rel < 0 || rel > MAX_HEIGHT) continue;
                        if (seen.add(n)) queue.add(n);
                    }
                }
            }
        }

        Vec3d eye = player.getEyePos();
        logs.sort(Comparator.comparingDouble(p -> eye.squaredDistanceTo(Vec3d.ofCenter(p))));
    }

    private static boolean isValidSoil(ClientWorld world, BlockPos pos) {
        BlockState s = world.getBlockState(pos);
        if (!(s.isIn(BlockTags.DIRT) || s.isOf(Blocks.FARMLAND))) return false;
        BlockState above = world.getBlockState(pos.up());
        return above.isAir() || above.isReplaceable() || above.isIn(BlockTags.SAPLINGS) || above.isIn(BlockTags.LOGS);
    }

    private static boolean canReach(ClientPlayerEntity player, BlockPos pos) {
        double reach = player.getBlockInteractionRange();
        return player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pos)) <= reach * reach;
    }

    private boolean isWantedSapling(ItemStack stack) {
        int mode = sapling.index();
        if (mode == 0) {
            for (int i = 1; i <= 6; i++) {
                if (stack.isOf(saplingItem(i))) return true;
            }
            return false;
        }
        return stack.isOf(saplingItem(mode));
    }

    private static Item saplingItem(int mode) {
        return switch (mode) {
            case 1 -> Items.OAK_SAPLING;
            case 2 -> Items.SPRUCE_SAPLING;
            case 3 -> Items.BIRCH_SAPLING;
            case 4 -> Items.JUNGLE_SAPLING;
            case 5 -> Items.ACACIA_SAPLING;
            default -> Items.CHERRY_SAPLING;
        };
    }
}
