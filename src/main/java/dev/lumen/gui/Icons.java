package dev.lumen.gui;

import dev.lumen.module.Category;
import net.minecraft.client.gui.DrawContext;

/** Tiny 7x7 pixel icons drawn with plain rectangles (no textures), so they scale cleanly and cost almost nothing. */
final class Icons {
    private static final String[] COMBAT = {"#.....#", ".#...#.", "..#.#..", "...#...", "..#.#..", ".#...#.", "#.....#"};
    private static final String[] MOVEMENT = {"..#....", "...#...", "....#..", ".#####.", "....#..", "...#...", "..#...."};
    private static final String[] PLAYER = {"..###..", "..###..", "..###..", ".#####.", "#.###.#", "..#.#..", "..#.#.."};
    private static final String[] RENDER = {".......", ".#####.", "#..#..#", "#.###.#", "#..#..#", ".#####.", "......."};
    private static final String[] BASE = {"...#...", "..###..", ".#####.", "#######", ".#...#.", ".#.#.#.", ".#####."};
    private static final String[] MISC = {"#.#.#.#", ".......", "#.#.#.#", ".......", "#.#.#.#", ".......", "#.#.#.#"};
    private static final String[] SHARD = {"...#...", "..###..", ".#####.", "#######", ".#####.", "..###..", "...#..."};
    private static final String[] SWORD = {"......#", ".....##", "....##.", "#..##..", ".###...", "..#....", ".#.#..."};
    private static final String[] SKULL = {".#####.", "#######", "##.#.##", "#######", ".#####.", ".#.#.#.", ".#####."};
    private static final String[] CLOCK = {".#####.", "#..#..#", "#..#..#", "#..##.#", "#.....#", "#.....#", ".#####."};
    private static final String[] BOX = {".......", "#######", "#######", "#######", "#######", "#######", "#######"};
    private static final String[] CAGE = {"#######", "#.#.#.#", "#.#.#.#", "#.#.#.#", "#.#.#.#", "#.#.#.#", "#######"};
    private static final String[] DIAMOND = {"...#...", "..###..", ".#####.", "#######", ".#####.", "..###..", "...#..."};

    private Icons() {}

    private static void bitmap(DrawContext c, int x, int y, String[] rows, int color) {
        for (int r = 0; r < rows.length; r++) {
            String row = rows[r];
            int start = -1;
            for (int col = 0; col <= row.length(); col++) {
                boolean on = col < row.length() && row.charAt(col) == '#';
                if (on && start < 0) start = col;
                if (!on && start >= 0) {
                    c.fill(x + start, y + r, x + col, y + r + 1, color);
                    start = -1;
                }
            }
        }
    }

    static void category(DrawContext c, Category cat, int x, int y, int color) {
        switch (cat) {
            case COMBAT -> bitmap(c, x, y, COMBAT, color);
            case MOVEMENT -> bitmap(c, x, y, MOVEMENT, color);
            case PLAYER -> bitmap(c, x, y, PLAYER, color);
            case RENDER -> bitmap(c, x, y, RENDER, color);
            case BASE -> bitmap(c, x, y, BASE, color);
            default -> bitmap(c, x, y, MISC, color);
        }
    }

    /** 0 shard, 1 sword, 2 skull, 3 clock. */
    static void stat(DrawContext c, int kind, int x, int y, int color) {
        switch (kind) {
            case 0 -> bitmap(c, x, y, SHARD, color);
            case 1 -> bitmap(c, x, y, SWORD, color);
            case 2 -> bitmap(c, x, y, SKULL, color);
            default -> bitmap(c, x, y, CLOCK, color);
        }
    }

    /** A small picture for a block / target chip, chosen from its label. */
    static void chip(DrawContext c, String label, int x, int y, int color) {
        switch (label) {
            case "Coal", "Iron", "Copper", "Gold", "Redstone", "Lapis", "Diamond", "Emerald", "Quartz", "Debris" -> {
                c.fill(x, y, x + 7, y + 7, 0xFF6B7280);
                c.fill(x + 1, y + 1, x + 3, y + 3, color);
                c.fill(x + 4, y + 2, x + 6, y + 4, color);
                c.fill(x + 2, y + 4, x + 4, y + 6, color);
                c.fill(x + 5, y + 5, x + 6, y + 6, color);
            }
            case "Chests", "E-Chests", "Shulkers", "Furnaces" -> {
                bitmap(c, x, y, BOX, color);
                c.fill(x, y + 3, x + 7, y + 4, 0x80000000);
                c.fill(x + 3, y + 3, x + 4, y + 5, 0xFFFFFFFF);
            }
            case "Spawners", "Trial" -> bitmap(c, x, y, CAGE, color);
            case "Beacons", "Portals" -> bitmap(c, x, y, DIAMOND, color);
            case "TNT" -> {
                bitmap(c, x, y, BOX, color);
                c.fill(x, y + 3, x + 7, y + 5, 0xFFFFFFFF);
            }
            case "Lava" -> {
                bitmap(c, x, y, BOX, color);
                c.fill(x + 1, y + 2, x + 3, y + 3, 0xFFFFD93D);
                c.fill(x + 4, y + 4, x + 6, y + 5, 0xFFFFD93D);
            }
            default -> Draw.rrect(c, x + 1, y + 1, 5, 5, 2, color);
        }
    }
}
