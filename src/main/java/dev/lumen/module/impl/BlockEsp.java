package dev.lumen.module.impl;

import dev.lumen.gui.EspDraw;
import dev.lumen.gui.Hud;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.BlockScanner;
import dev.lumen.util.BlockTargets;
import dev.lumen.util.Projection;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;

import java.util.List;

/**
 * Boxes around the blocks you choose (ores, chests, spawners, ...) through walls. A background-friendly
 * scanner checks a few thousand positions per tick, so the game never stalls.
 */
public final class BlockEsp extends Module {
    private static final int MAX_TRACERS = 12;

    private final ChipSetting targets = add(BlockTargets.createChips("Blocks",
            "Which blocks to highlight.", "Diamond", "Debris", "Emerald", "Spawners"));
    private final NumberSetting range = add(new NumberSetting("Range",
            "How far to look, in blocks. Bigger takes longer to scan.", 28, 8, 48, 2));
    private final NumberSetting speed = add(new NumberSetting("Scan speed",
            "Positions checked per tick. Higher finds things sooner but costs more.", 8000, 2000, 30000, 1000));
    private final NumberSetting refresh = add(new NumberSetting("Refresh",
            "Seconds to rest between sweeps.", 1, 0, 20, 1));
    private final ModeSetting style = add(new ModeSetting("Style",
            "Look of the boxes.", 2, "Box", "Corners", "Filled"));
    private final ModeSetting colors = add(new ModeSetting("Colors",
            "Block = a colour per block type. Accent = your GUI accent colour.", 0, "Block", "Accent"));
    private final BoolSetting labels = add(new BoolSetting("Labels", "Show the block type and distance.", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", "Draw lines from the bottom of the screen.", false));
    private final NumberSetting maxBoxes = add(new NumberSetting("Max boxes",
            "Upper limit of boxes drawn per frame (nearest first).", 80, 10, 200, 10));

    private final BlockScanner scanner = new BlockScanner(targets);
    private final int[] rect = new int[4];

    public BlockEsp() {
        super("Block ESP", "Highlights chosen blocks through walls", Category.BASE);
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

    @Override
    public void onOverlay(DrawContext c) {
        List<BlockScanner.Found> list = scanner.results();
        if (list.isEmpty() || !Projection.begin(mc)) return;

        double rangeSq = (range.value() + 2) * (range.value() + 2);
        int style = this.style.index();
        boolean byBlock = colors.index() == 0;
        int budget = maxBoxes.intValue();
        int tracersLeft = tracers.get() ? MAX_TRACERS : 0;
        int sw = Projection.screenW();
        int sh = Projection.screenH();

        for (int i = 0; i < list.size() && budget > 0; i++) {
            BlockScanner.Found f = list.get(i);
            double dx = f.x + 0.5 - Projection.camX();
            double dy = f.y + 0.5 - Projection.camY();
            double dz = f.z + 0.5 - Projection.camZ();
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > rangeSq) continue;
            if (!Projection.projectBox(f.x, f.y, f.z, f.x + 1, f.y + 1, f.z + 1, rect)) continue;
            budget--;

            int color = byBlock ? targets.color(f.index) : Hud.accent(Math.min(1f, (float) (d2 / rangeSq)));
            EspDraw.box(c, rect[0], rect[1], rect[2], rect[3], color, style);
            int midX = (rect[0] + rect[2]) / 2;
            if (labels.get()) {
                EspDraw.label(c, targets.label(f.index) + " " + (int) Math.sqrt(d2) + "m", midX, rect[1] - 11, color);
            }
            if (tracersLeft > 0) {
                tracersLeft--;
                EspDraw.tracer(c, sw / 2, sh, midX, (rect[1] + rect[3]) / 2, color);
            }
        }
    }
}
