package dev.lumen.util;

import dev.lumen.setting.ChipSetting;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The blocks Block ESP and Block Radar can look for, grouped into named chips. */
public final class BlockTargets {
    private record Def(String label, int color, Block[] blocks) {}

    private static final List<Def> DEFS = List.of(
            new Def("Coal", 0xFF8B93A5, new Block[]{Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE}),
            new Def("Iron", 0xFFE0B89A, new Block[]{Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE}),
            new Def("Copper", 0xFFE07B39, new Block[]{Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE}),
            new Def("Gold", 0xFFFFD93D, new Block[]{Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE, Blocks.NETHER_GOLD_ORE}),
            new Def("Redstone", 0xFFFF3B3B, new Block[]{Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE}),
            new Def("Lapis", 0xFF4F6BFF, new Block[]{Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE}),
            new Def("Diamond", 0xFF4DEBFF, new Block[]{Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE}),
            new Def("Emerald", 0xFF2ECC71, new Block[]{Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE}),
            new Def("Quartz", 0xFFEDEDED, new Block[]{Blocks.NETHER_QUARTZ_ORE}),
            new Def("Debris", 0xFFB5764F, new Block[]{Blocks.ANCIENT_DEBRIS}),
            new Def("Spawners", 0xFFB07CFF, new Block[]{Blocks.SPAWNER}),
            new Def("Chests", 0xFFFFA126, new Block[]{Blocks.CHEST, Blocks.TRAPPED_CHEST, Blocks.BARREL}),
            new Def("E-Chests", 0xFF2DD4BF, new Block[]{Blocks.ENDER_CHEST}),
            new Def("Shulkers", 0xFFD946EF, new Block[]{
                    Blocks.SHULKER_BOX, Blocks.WHITE_SHULKER_BOX, Blocks.ORANGE_SHULKER_BOX, Blocks.MAGENTA_SHULKER_BOX,
                    Blocks.LIGHT_BLUE_SHULKER_BOX, Blocks.YELLOW_SHULKER_BOX, Blocks.LIME_SHULKER_BOX,
                    Blocks.PINK_SHULKER_BOX, Blocks.GRAY_SHULKER_BOX, Blocks.LIGHT_GRAY_SHULKER_BOX,
                    Blocks.CYAN_SHULKER_BOX, Blocks.PURPLE_SHULKER_BOX, Blocks.BLUE_SHULKER_BOX,
                    Blocks.BROWN_SHULKER_BOX, Blocks.GREEN_SHULKER_BOX, Blocks.RED_SHULKER_BOX,
                    Blocks.BLACK_SHULKER_BOX}),
            new Def("Beacons", 0xFF38BDF8, new Block[]{Blocks.BEACON}),
            new Def("Portals", 0xFF9CA3AF, new Block[]{Blocks.END_PORTAL_FRAME, Blocks.END_PORTAL}),
            new Def("Furnaces", 0xFFC2813B, new Block[]{Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER}),
            new Def("TNT", 0xFFFF4D5E, new Block[]{Blocks.TNT}),
            new Def("Lava", 0xFFFF6A00, new Block[]{Blocks.LAVA}),
            new Def("Trial", 0xFFA3E635, new Block[]{Blocks.TRIAL_SPAWNER, Blocks.VAULT}));

    private static final Map<Block, Integer> INDEX = new HashMap<>();

    static {
        for (int i = 0; i < DEFS.size(); i++) {
            for (Block b : DEFS.get(i).blocks()) {
                INDEX.put(b, i);
            }
        }
    }

    private BlockTargets() {}

    /** Chip index of a block, or -1 if it is not one of the targets. */
    public static int indexOf(Block block) {
        Integer i = INDEX.get(block);
        return i == null ? -1 : i;
    }

    public static ChipSetting createChips(String name, String description, String... defaultOn) {
        ChipSetting chips = new ChipSetting(name, description);
        for (Def d : DEFS) {
            boolean on = false;
            for (String s : defaultOn) {
                if (s.equals(d.label())) on = true;
            }
            chips.add(d.label(), d.color(), on);
        }
        return chips;
    }
}
