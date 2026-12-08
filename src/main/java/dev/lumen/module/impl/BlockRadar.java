package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.BlockScanner;
import dev.lumen.util.BlockTargets;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

/**
 * Scans the area around you for the chosen blocks and reports them on a round radar on your HUD:
 * a top-down map that turns with you, plus a list of what was found and how close it is.
 * (The radar panel is a HUD element, so you can move it in the HUD tab.)
 */
public final class BlockRadar extends Module {
    private static BlockRadar instance;

    private final ChipSetting targets = add(BlockTargets.createChips("Blocks",
            "Which blocks the radar looks for.", "Diamond", "Debris", "Emerald", "Spawners", "Chests"));
    private final NumberSetting range = add(new NumberSetting("Range",
            "How far the radar reaches, in blocks.", 32, 8, 64, 2));
    private final NumberSetting speed = add(new NumberSetting("Scan speed",
            "Positions checked per tick. Higher finds things sooner but costs more.", 10000, 2000, 30000, 1000));
    private final NumberSetting refresh = add(new NumberSetting("Refresh",
            "Seconds to rest between scans.", 2, 0, 20, 1));

    private final BlockScanner scanner = new BlockScanner(targets);

    public BlockRadar() {
        super("Block Radar", "Scans nearby blocks and shows them on a HUD radar", Category.BASE);
        instance = this;
    }

    /** The module while it is on, otherwise null. */
    public static BlockRadar current() {
        BlockRadar r = instance;
        return r != null && r.isEnabled() ? r : null;
    }

    public ChipSetting targets() {
        return targets;
    }

    public BlockScanner scanner() {
        return scanner;
    }

    public double range() {
        return range.value();
    }

    @Override
    protected void onDisable() {
        scanner.reset();
    }

    @Override
    public void onWorldLeave() {
        scanner.reset();
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null) return;
        scanner.tick(w, p, range.intValue(), speed.intValue(), refresh.intValue() * 20);
    }
}
