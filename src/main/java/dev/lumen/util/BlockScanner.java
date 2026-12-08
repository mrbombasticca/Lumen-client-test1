package dev.lumen.util;

import dev.lumen.setting.ChipSetting;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Looks for the chosen blocks around the player without ever freezing the game: each tick it checks
 * only a fixed number of positions, and when a full sweep is done the finished list is swapped in
 * (nearest first). Between sweeps it rests for a while.
 */
public final class BlockScanner {
    public static final class Found {
        public final int x, y, z, index;
        public final double distSq;

        Found(int x, int y, int z, int index, double distSq) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.index = index;
            this.distSq = distSq;
        }
    }

    private static final int MAX_RESULTS = 1500;

    private final ChipSetting chips;
    private final ArrayList<Found> building = new ArrayList<>();
    private final BlockPos.Mutable cursorPos = new BlockPos.Mutable();
    private List<Found> results = List.of();
    private boolean running;
    private int wait;
    private int ox, oy, oz, radius, yMax, cx, cy, cz;

    public BlockScanner(ChipSetting chips) {
        this.chips = chips;
    }

    /** The most recent finished sweep, nearest first. Treat as read-only. */
    public List<Found> results() {
        return results;
    }

    public void reset() {
        running = false;
        wait = 0;
        building.clear();
        results = List.of();
    }

    public void tick(ClientWorld world, ClientPlayerEntity player, int range, int budget, int restartDelayTicks) {
        if (!running) {
            if (wait > 0) {
                wait--;
                return;
            }
            start(world, player, range);
        }
        BlockPos.Mutable m = cursorPos;
        for (int i = 0; i < budget; i++) {
            BlockState state = world.getBlockState(m.set(cx, cy, cz));
            if (!state.isAir()) {
                int idx = BlockTargets.indexOf(state.getBlock());
                if (idx >= 0 && chips.on(idx) && building.size() < MAX_RESULTS) {
                    double dx = cx + 0.5 - (ox + 0.5);
                    double dy = cy + 0.5 - (oy + 0.5);
                    double dz = cz + 0.5 - (oz + 0.5);
                    building.add(new Found(cx, cy, cz, idx, dx * dx + dy * dy + dz * dz));
                }
            }
            if (++cz > oz + radius) {
                cz = oz - radius;
                if (++cx > ox + radius) {
                    cx = ox - radius;
                    if (++cy > yMax) {
                        finish(restartDelayTicks);
                        return;
                    }
                }
            }
        }
    }

    private void start(ClientWorld world, ClientPlayerEntity player, int range) {
        ox = player.getBlockX();
        oy = player.getBlockY();
        oz = player.getBlockZ();
        radius = range;
        int bottom = world.getBottomY();
        int top = bottom + world.getHeight() - 1;
        cy = Math.max(bottom, oy - range);
        yMax = Math.min(top, oy + range);
        cx = ox - range;
        cz = oz - range;
        building.clear();
        running = true;
    }

    private void finish(int restartDelayTicks) {
        building.sort(Comparator.comparingDouble((Found f) -> f.distSq));
        results = new ArrayList<>(building);
        building.clear();
        running = false;
        wait = restartDelayTicks;
    }
}
