package dev.lumen.module.impl;

import dev.lumen.gui.EspDraw;
import dev.lumen.gui.Hud;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Projection;
import net.minecraft.block.entity.BarrelBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Looks through the chunks you have loaded for chunks with lots of storage (chests, barrels, shulker boxes) and
 * lists the biggest ones, with a label in the world. Only already-loaded data is read, so it sends nothing.
 */
public final class StashFinder extends Module {
    public static final class Stash {
        public final int chunkX, chunkZ, count;

        Stash(int chunkX, int chunkZ, int count) {
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.count = count;
        }
    }

    private static StashFinder instance;

    private final NumberSetting radius = add(new NumberSetting("Chunk radius",
            "How many chunks around you to check.", 8, 2, 16, 1));
    private final NumberSetting minimum = add(new NumberSetting("Minimum containers",
            "Only report chunks with at least this many containers.", 6, 2, 40, 1));
    private final BoolSetting labels = add(new BoolSetting("Labels", "Show labels in the world.", true));

    private List<Stash> stashes = List.of();
    private int tick;
    private final double[] tmp = new double[3];

    public StashFinder() {
        super("Stash Finder", "Finds chunks packed with chests, barrels and shulkers", Category.BASE);
        instance = this;
    }

    public static StashFinder current() {
        StashFinder s = instance;
        return s != null && s.isEnabled() ? s : null;
    }

    public List<Stash> stashes() {
        return stashes;
    }

    @Override
    protected void onDisable() {
        stashes = List.of();
    }

    @Override
    public void onWorldLeave() {
        stashes = List.of();
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null || ++tick % 20 != 0) return;

        ChunkPos here = p.getChunkPos();
        int r = radius.intValue();
        int min = minimum.intValue();
        List<Stash> found = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                WorldChunk chunk = w.getChunkManager().getWorldChunk(here.x + dx, here.z + dz);
                if (chunk == null) continue;
                int n = 0;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof ChestBlockEntity || be instanceof BarrelBlockEntity || be instanceof ShulkerBoxBlockEntity) n++;
                }
                if (n >= min) found.add(new Stash(here.x + dx, here.z + dz, n));
            }
        }
        found.sort(Comparator.comparingInt((Stash s) -> s.count).reversed());
        stashes = found;
    }

    @Override
    public void onOverlay(DrawContext c) {
        if (!labels.get() || stashes.isEmpty() || !Projection.begin(mc)) return;
        int shown = 0;
        for (Stash s : stashes) {
            if (shown >= 10) break;
            double x = s.chunkX * 16 + 8;
            double z = s.chunkZ * 16 + 8;
            if (!Projection.project(x, Projection.camY(), z, tmp)) continue;
            double dx = x - Projection.camX();
            double dz = z - Projection.camZ();
            int dist = (int) Math.sqrt(dx * dx + dz * dz);
            EspDraw.label(c, "Stash x" + s.count + "  " + dist + "m", (int) tmp[0], (int) tmp[1], Hud.accent(0f));
            shown++;
        }
    }
}
