package dev.lumen.gui;

import com.google.gson.JsonObject;
import dev.lumen.LumenClient;
import dev.lumen.module.Module;
import dev.lumen.module.impl.BlockRadar;
import dev.lumen.module.impl.FakeStats;
import dev.lumen.module.impl.StaffWatch;
import dev.lumen.module.impl.StashFinder;
import dev.lumen.module.impl.TargetInfo;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.ColorSetting;
import dev.lumen.util.BlockScanner;
import dev.lumen.setting.BoolSetting;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.joml.Matrix3x2fStack;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * The on-screen overlay. Every element can be switched on or off, dragged anywhere in the HUD tab,
 * and styled (background, colours, rounding). Text is only rebuilt when the value behind it changes,
 * and nothing is drawn when every element is off.
 */
public final class Hud {
    /** True while the HUD tab of the GUI is open; the GUI draws the elements itself then. */
    static volatile boolean editing;

    private static final List<HudElement> ELEMENTS = List.of(
            new Watermark(), new FpsElement(), new PingElement(), new SpeedElement(),
            new CoordsElement(), new TotemElement(), new ClockElement(), new RadarElement(),
            new StatsCardElement(), new TargetCardElement(), new StaffListElement(), new StashElement(),
            new ModuleListElement());

    private Hud() {}

    /** The current accent colour at position t (0..1) of a list; used by the ESP modules. */
    public static int accent(float t) {
        return Theme.accentAt(t);
    }

    /** The real colour of a colour setting; used by the particle cosmetics. */
    public static int colorOf(ColorSetting setting, float t) {
        return Theme.resolve(setting, t);
    }

    static List<HudElement> elements() {
        return ELEMENTS;
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.of("lumen", "overlay"),
                (context, tickCounter) -> render(context));
    }

    static void resetPositions() {
        for (HudElement e : ELEMENTS) {
            e.reset();
        }
    }

    static JsonObject positionsToJson() {
        JsonObject o = new JsonObject();
        for (HudElement e : ELEMENTS) {
            o.add(e.name, e.toJson());
        }
        return o;
    }

    static void positionsFromJson(JsonObject o) {
        for (HudElement e : ELEMENTS) {
            if (!o.has(e.name)) continue;
            try {
                e.fromJson(o.getAsJsonObject(e.name));
            } catch (RuntimeException ignored) {
                // keep the default position for a damaged entry
            }
        }
    }

    private static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        ClientPlayerEntity player = mc.player;
        if (editing || player == null || mc.world == null || mc.options.hudHidden) return;

        // ESP and similar overlays go first so the HUD elements sit on top of them
        LumenClient.modules().overlay(c);

        boolean any = false;
        for (HudElement e : ELEMENTS) {
            if (e.active()) {
                any = true;
                break;
            }
        }
        Theme.tick();
        if (any) {
            float scale = GuiSettings.HUD_SCALE.floatValue();
            Matrix3x2fStack m = c.getMatrices();
            m.pushMatrix();
            m.scale(scale, scale);
            int sw = (int) (mc.getWindow().getScaledWidth() / scale);
            int sh = (int) (mc.getWindow().getScaledHeight() / scale);
            for (HudElement e : ELEMENTS) {
                if (!e.active()) continue;
                e.measure(mc, player, false);
                e.draw(c, e.x(sw), e.y(sh), 1f);
            }
            m.popMatrix();
        }
        Toasts.render(c, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
        Splash.render(c, mc.getWindow().getScaledWidth(), mc.getWindow().getScaledHeight());
    }

    // ---- shared look --------------------------------------------------------------------------

    static int color(float phase) {
        return GuiSettings.HUD_FOLLOW_ACCENT.get() ? Theme.accentAt(phase) : Theme.resolve(GuiSettings.HUD_COLOR, phase);
    }

    static void text(DrawContext c, String s, int x, int y, int color, float a) {
        Draw.text(c, s, x, y, Draw.alpha(color, a));
    }

    static void background(DrawContext c, int x, int y, int w, int h, float a, boolean rightEdge) {
        int style = GuiSettings.HUD_BACKGROUND.index(); // 0 dark, 1 glass, 2 none
        int r = GuiSettings.HUD_ROUNDING.intValue();
        if (style == 0) {
            Draw.rrect(c, x, y, w, h, r, Draw.alpha(0xA0000000, a));
        } else if (style == 1) {
            Draw.rrect(c, x, y, w, h, r, Draw.alpha(0x55FFFFFF, a));
            Draw.rrect(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), Draw.alpha(0xB00A0B12, a));
        }
        if (GuiSettings.HUD_EDGE.get()) {
            int edge = Draw.alpha(color(0f), a);
            if (rightEdge) {
                c.fill(x + w - 2, y + 1, x + w, y + h - 1, edge);
            } else {
                c.fill(x, y + 1, x + 2, y + h - 1, edge);
            }
        }
    }

    private static String two(int n) {
        return n < 10 ? "0" + n : Integer.toString(n);
    }

    // ---- elements -----------------------------------------------------------------------------

    private static final class Watermark extends HudElement {
        private static final String[] LETTERS = {"L", "U", "M", "E", "N"};

        Watermark() {
            super("Watermark", GuiSettings.WATERMARK, 0, 0, 4, 4);
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            int tw = 0;
            for (String l : LETTERS) tw += Draw.width(l);
            w = tw + 14;
            h = 14;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            int tx = x + (ax == 1 ? 5 : 8);
            for (int i = 0; i < LETTERS.length; i++) {
                text(c, LETTERS[i], tx, y + 3, color(i / (float) (LETTERS.length - 1)), a);
                tx += Draw.width(LETTERS[i]);
            }
        }
    }

    /** A label and one value on a single line, like "FPS 144". */
    private abstract static class LineElement extends HudElement {
        String label = "";
        String value = "";

        LineElement(String name, BoolSetting enabled, int ax, int ay, int ox, int oy) {
            super(name, enabled, ax, ay, ox, oy);
        }

        abstract void update(MinecraftClient mc, ClientPlayerEntity p);

        int valueColor() {
            return color(0f);
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            update(mc, p);
            w = Draw.width(label) + 4 + Draw.width(value) + 12;
            h = 14;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            int tx = x + (ax == 1 ? 5 : 8);
            text(c, label, tx, y + 3, Theme.TEXT_DIM, a);
            text(c, value, tx + Draw.width(label) + 4, y + 3, valueColor(), a);
        }
    }

    private static final class FpsElement extends LineElement {
        private int last = -1;

        FpsElement() {
            super("FPS", GuiSettings.FPS, 0, 0, 4, 22);
            label = "FPS";
        }

        @Override
        void update(MinecraftClient mc, ClientPlayerEntity p) {
            int now = mc.getCurrentFps();
            if (now != last) {
                last = now;
                value = Integer.toString(now);
            }
        }
    }

    private static final class PingElement extends LineElement {
        private int last = -1;

        PingElement() {
            super("Ping", GuiSettings.PING, 0, 0, 4, 40);
            label = "Ping";
            value = "0ms";
        }

        @Override
        void update(MinecraftClient mc, ClientPlayerEntity p) {
            if (p == null) return;
            ClientPlayNetworkHandler net = mc.getNetworkHandler();
            PlayerListEntry entry = net == null ? null : net.getPlayerListEntry(p.getUuid());
            int ping = entry == null ? 0 : entry.getLatency();
            if (ping != last) {
                last = ping;
                value = ping + "ms";
            }
        }
    }

    private static final class SpeedElement extends LineElement {
        private long lastTime = Long.MIN_VALUE;
        private double lastX, lastZ, bps;
        private int lastTenths = -1;

        SpeedElement() {
            super("Speed", GuiSettings.SPEED, 0, 0, 4, 58);
            label = "Speed";
            value = "0.0 b/s";
        }

        @Override
        void update(MinecraftClient mc, ClientPlayerEntity p) {
            if (p == null || mc.world == null) return;
            long t = mc.world.getTime();
            if (lastTime == Long.MIN_VALUE) {
                lastTime = t;
                lastX = p.getX();
                lastZ = p.getZ();
            } else if (t != lastTime) {
                double dx = p.getX() - lastX;
                double dz = p.getZ() - lastZ;
                bps = Math.sqrt(dx * dx + dz * dz) / Math.max(1L, t - lastTime) * 20.0;
                lastTime = t;
                lastX = p.getX();
                lastZ = p.getZ();
            }
            int tenths = (int) Math.round(bps * 10.0);
            if (tenths != lastTenths) {
                lastTenths = tenths;
                value = (tenths / 10) + "." + (tenths % 10) + " b/s";
            }
        }
    }

    private static final class ClockElement extends LineElement {
        private int lastKey = -1;

        ClockElement() {
            super("Clock", GuiSettings.CLOCK, 1, 1, 4, 4);
            label = "Time";
        }

        @Override
        void update(MinecraftClient mc, ClientPlayerEntity p) {
            LocalTime now = LocalTime.now();
            boolean h24 = GuiSettings.CLOCK_24H.get();
            int key = now.getHour() * 60 + now.getMinute() + (h24 ? 100000 : 0);
            if (key == lastKey) return;
            lastKey = key;
            if (h24) {
                value = two(now.getHour()) + ":" + two(now.getMinute());
            } else {
                int hour = now.getHour() % 12;
                value = (hour == 0 ? 12 : hour) + ":" + two(now.getMinute()) + (now.getHour() < 12 ? " AM" : " PM");
            }
        }
    }

    private static final class TotemElement extends LineElement {
        private int count = -1;

        TotemElement() {
            super("Totems", GuiSettings.TOTEMS, 1, 1, 4, 24);
            label = "Totems";
            value = "0";
        }

        @Override
        void update(MinecraftClient mc, ClientPlayerEntity p) {
            int now = 0;
            if (p != null) {
                PlayerInventory inv = p.getInventory();
                for (int i = 0; i < 36; i++) {
                    ItemStack s = inv.getStack(i);
                    if (s.isOf(Items.TOTEM_OF_UNDYING)) now += s.getCount();
                }
                ItemStack off = p.getOffHandStack();
                if (off.isOf(Items.TOTEM_OF_UNDYING)) now += off.getCount();
            }
            if (now != count) {
                count = now;
                value = Integer.toString(now);
            }
        }

        @Override
        int valueColor() {
            return count == 0 ? 0xFFFF5566 : color(0f);
        }
    }

    private static final class CoordsElement extends HudElement {
        private final String[] labels = new String[3];
        private final String[] values = new String[3];
        private int lines = 2;
        private int lastX = Integer.MIN_VALUE, lastY, lastZ;
        private Direction lastFacing;
        private boolean lastNether, lastShowNether;

        CoordsElement() {
            super("Coordinates", GuiSettings.COORDS, 0, 0, 4, 76);
            labels[0] = "XYZ";
            values[0] = "0, 64, 0";
            labels[1] = "Facing";
            values[1] = "North";
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            if (p != null && mc.world != null) refresh(mc, p);
            int widest = 0;
            for (int i = 0; i < lines; i++) {
                widest = Math.max(widest, Draw.width(labels[i]) + 4 + Draw.width(values[i]));
            }
            w = widest + 14;
            h = lines * 11 + 5;
        }

        private void refresh(MinecraftClient mc, ClientPlayerEntity p) {
            int x = p.getBlockX();
            int y = p.getBlockY();
            int z = p.getBlockZ();
            Direction facing = p.getHorizontalFacing();
            boolean nether = mc.world.getRegistryKey() == World.NETHER;
            boolean showNether = GuiSettings.NETHER_COORDS.get();
            if (x == lastX && y == lastY && z == lastZ && facing == lastFacing
                    && nether == lastNether && showNether == lastShowNether) {
                return;
            }
            lastX = x;
            lastY = y;
            lastZ = z;
            lastFacing = facing;
            lastNether = nether;
            lastShowNether = showNether;

            values[0] = x + ", " + y + ", " + z;
            String f = facing.asString();
            values[1] = f.substring(0, 1).toUpperCase(Locale.ROOT) + f.substring(1);
            if (showNether) {
                lines = 3;
                labels[2] = nether ? "Overworld" : "Nether";
                values[2] = nether ? (x * 8) + ", " + (z * 8) : (x / 8) + ", " + (z / 8);
            } else {
                lines = 2;
            }
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            int tx = x + (ax == 1 ? 5 : 8);
            for (int i = 0; i < lines; i++) {
                int ly = y + 3 + i * 11;
                text(c, labels[i], tx, ly, Theme.TEXT_DIM, a);
                text(c, values[i], tx + Draw.width(labels[i]) + 4, ly, color(i / 2f), a);
            }
        }
    }

    /** Round top-down radar for Block Radar: turns with you, dots are the blocks it found. */
    private static final class RadarElement extends HudElement {
        private static final int DISC = 88;

        private final int[] counts = new int[64];
        private final double[] nearest = new double[64];
        private final String[] lines = new String[5];
        private final int[] lineColors = new int[5];
        private int lineCount;

        RadarElement() {
            super("Block radar", GuiSettings.RADAR, 1, 0, 4, 80);
        }

        @Override
        boolean active() {
            return enabled.get() && BlockRadar.current() != null;
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            BlockRadar radar = BlockRadar.current();
            lineCount = 0;
            if (radar == null || p == null) {
                w = 104;
                h = 16;
                return;
            }
            ChipSetting chips = radar.targets();
            int n = Math.min(chips.size(), counts.length);
            Arrays.fill(counts, 0, n, 0);
            Arrays.fill(nearest, 0, n, Double.MAX_VALUE);
            double px = p.getX();
            double py = p.getY();
            double pz = p.getZ();
            double range = radar.range();
            for (BlockScanner.Found f : radar.scanner().results()) {
                double dx = f.x + 0.5 - px;
                double dy = f.y + 0.5 - py;
                double dz = f.z + 0.5 - pz;
                double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (d > range || f.index >= n) continue;
                counts[f.index]++;
                if (d < nearest[f.index]) nearest[f.index] = d;
            }
            for (int k = 0; k < lines.length; k++) {
                int best = -1;
                double bestDist = Double.MAX_VALUE;
                for (int i = 0; i < n; i++) {
                    if (counts[i] > 0 && nearest[i] < bestDist) {
                        best = i;
                        bestDist = nearest[i];
                    }
                }
                if (best < 0) break;
                lines[k] = chips.label(best) + " x" + counts[best] + "  " + (int) bestDist + "m";
                lineColors[k] = chips.color(best);
                counts[best] = -counts[best]; // mark as listed
                lineCount++;
            }
            w = 108;
            h = 14 + DISC + 6 + lineCount * 10 + 4;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            BlockRadar radar = BlockRadar.current();
            background(c, x, y, w, h, a, ax == 1);
            if (radar == null) {
                text(c, "Block radar (off)", x + 8, y + 4, Theme.TEXT_DIM, a);
                return;
            }
            text(c, "RADAR", x + 8, y + 3, color(0f), a);

            int dx0 = x + (w - DISC) / 2;
            int dy0 = y + 14;
            int mid = DISC / 2;
            Draw.rrect(c, dx0, dy0, DISC, DISC, mid, Draw.alpha(0x66000000, a));
            Draw.rrect(c, dx0 + DISC / 4, dy0 + DISC / 4, mid, mid, mid / 2, Draw.alpha(0x14FFFFFF, a));
            c.fill(dx0 + mid, dy0 + 2, dx0 + mid + 1, dy0 + DISC - 2, Draw.alpha(0x22FFFFFF, a));
            c.fill(dx0 + 2, dy0 + mid, dx0 + DISC - 2, dy0 + mid + 1, Draw.alpha(0x22FFFFFF, a));

            ClientPlayerEntity p = MinecraftClient.getInstance().player;
            if (p != null) {
                double range = radar.range();
                double yaw = Math.toRadians(p.getYaw());
                double sin = Math.sin(yaw);
                double cos = Math.cos(yaw);
                double scale = (mid - 3) / range;
                ChipSetting chips = radar.targets();
                int drawn = 0;
                for (BlockScanner.Found f : radar.scanner().results()) {
                    if (drawn >= 400) break;
                    double dx = f.x + 0.5 - p.getX();
                    double dz = f.z + 0.5 - p.getZ();
                    if (dx * dx + dz * dz > range * range) continue;
                    double right = dx * -cos + dz * -sin;
                    double ahead = dx * -sin + dz * cos;
                    int sx = dx0 + mid + (int) (right * scale);
                    int sy = dy0 + mid - (int) (ahead * scale);
                    float level = Math.abs(f.y + 0.5 - p.getY()) > 6 ? 0.55f : 1f;
                    c.fill(sx - 1, sy - 1, sx + 2, sy + 2, Draw.alpha(chips.color(f.index), a * level));
                    drawn++;
                }
            }
            c.fill(dx0 + mid - 1, dy0 + mid - 1, dx0 + mid + 2, dy0 + mid + 2, Draw.alpha(color(0f), a));

            int ly = dy0 + DISC + 5;
            for (int i = 0; i < lineCount; i++) {
                c.fill(x + 8, ly + 2, x + 12, ly + 6, Draw.alpha(lineColors[i], a));
                text(c, lines[i], x + 16, ly, Theme.TEXT, a);
                ly += 10;
            }
        }
    }

    /** Compact stats card (name, balance, shards, kills, deaths, playtime) for the Fake Stats module. */
    private static final class StatsCardElement extends HudElement {
        StatsCardElement() {
            super("Stats card", GuiSettings.STATS_CARD, 0, 0, 4, 100);
        }

        @Override
        boolean active() {
            return enabled.get() && FakeStats.current() != null;
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            FakeStats f = FakeStats.current();
            String name = p == null ? "Player" : p.getName().getString();
            int widest = Draw.width(name);
            if (f != null) {
                widest = Math.max(widest, 12 + Draw.width(f.moneyText()));
                widest = Math.max(widest, 12 + Draw.width(f.shardsText()));
                widest = Math.max(widest, 12 + Draw.width(f.killsText()));
                widest = Math.max(widest, 12 + Draw.width(f.deathsText()));
                widest = Math.max(widest, 12 + Draw.width(f.playtimeText()));
            }
            w = widest + 14;
            int rows = f == null ? 0 : (f.showPlaytime() ? 5 : 4);
            h = 16 + rows * 12 + 3;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            FakeStats f = FakeStats.current();
            MinecraftClient mc = MinecraftClient.getInstance();
            String name = mc.player == null ? "Player" : mc.player.getName().getString();
            background(c, x, y, w, h, a, ax == 1);
            text(c, name, x + 7, y + 4, Theme.TEXT, a);
            if (f == null) return;
            int ry = y + 17;
            text(c, "$", x + 7, ry, 0xFF2ECC71, a);
            text(c, f.moneyText(), x + 19, ry, Theme.TEXT, a);
            ry += 12;
            Icons.stat(c, 0, x + 7, ry + 1, Draw.alpha(0xFFB05CFF, a));
            text(c, f.shardsText(), x + 19, ry, Theme.TEXT, a);
            ry += 12;
            Icons.stat(c, 1, x + 7, ry + 1, Draw.alpha(0xFFFF4D5E, a));
            text(c, f.killsText(), x + 19, ry, Theme.TEXT, a);
            ry += 12;
            Icons.stat(c, 2, x + 7, ry + 1, Draw.alpha(0xFFFF8A1F, a));
            text(c, f.deathsText(), x + 19, ry, Theme.TEXT, a);
            if (f.showPlaytime()) {
                ry += 12;
                Icons.stat(c, 3, x + 7, ry + 1, Draw.alpha(0xFF38BDF8, a));
                text(c, f.playtimeText(), x + 19, ry, Theme.TEXT, a);
            }
        }
    }

    /** Name, health and gear of the last player you hit. */
    private static final class TargetCardElement extends HudElement {
        private static final EquipmentSlot[] SLOTS = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
        private static final float ITEM_SCALE = 0.75f;

        private PlayerEntity target;
        private String name = "Player";

        TargetCardElement() {
            super("Target card", GuiSettings.TARGET_CARD, 0, 0, 4, 168);
        }

        @Override
        boolean active() {
            return enabled.get() && TargetInfo.current() != null && TargetInfo.current().target() != null;
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            TargetInfo module = TargetInfo.current();
            target = module == null ? null : module.target();
            name = target == null ? "Player" : target.getName().getString();
            w = Math.max(Draw.width(name) + 14, 6 * 13 + 10);
            h = 14 + 10 + 4 + 14;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            text(c, name, x + 7, y + 3, color(0f), a);

            float frac = 1f;
            String hp = "20/20";
            if (target != null) {
                float cur = target.getHealth() + target.getAbsorptionAmount();
                float max = Math.max(1f, target.getMaxHealth());
                frac = Math.max(0f, Math.min(1f, cur / max));
                hp = String.valueOf(Math.round(cur * 10f) / 10f);
            }
            int bx = x + 7;
            int by = y + 15;
            int bw = w - 14 - Draw.smallWidth(hp) - 4;
            Draw.rrect(c, bx, by, bw, 4, 2, Draw.alpha(0xFF2A2D3B, a));
            int fill = Math.max(2, (int) (bw * frac));
            Draw.rrect(c, bx, by, fill, 4, 2, Draw.alpha(Draw.mix(0xFFFF4D5E, 0xFF2ECC71, frac), a));
            Draw.small(c, hp, bx + bw + 4, by - 1, Draw.alpha(Theme.TEXT, a));

            int ix = x + 7;
            int iy = y + 22;
            for (int i = 0; i < SLOTS.length; i++) {
                int sx = ix + i * 13;
                c.fill(sx, iy, sx + 12, iy + 12, Draw.alpha(0x40FFFFFF, a * 0.5f));
                if (target == null) continue;
                net.minecraft.item.ItemStack stack = target.getEquippedStack(SLOTS[i]);
                if (stack.isEmpty()) continue;
                Matrix3x2fStack m = c.getMatrices();
                m.pushMatrix();
                m.translate((float) sx, (float) iy);
                m.scale(ITEM_SCALE, ITEM_SCALE);
                c.drawItem(stack, 0, 0);
                m.popMatrix();
            }
        }
    }

    private static final class StaffListElement extends HudElement {
        private final List<String> lines = new ArrayList<>();

        StaffListElement() {
            super("Staff list", GuiSettings.STAFF_LIST, 1, 0, 4, 200);
        }

        @Override
        boolean active() {
            return enabled.get() && StaffWatch.current() != null;
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            lines.clear();
            StaffWatch module = StaffWatch.current();
            if (module != null) lines.addAll(module.staff());
            int widest = Draw.width("STAFF (" + lines.size() + ")");
            for (String s : lines) widest = Math.max(widest, Draw.width(s));
            if (lines.isEmpty()) widest = Math.max(widest, Draw.width("No staff online"));
            w = widest + 14;
            h = 16 + Math.max(1, lines.size()) * 11 + 2;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            text(c, "STAFF (" + lines.size() + ")", x + 7, y + 3, color(0f), a);
            if (lines.isEmpty()) {
                text(c, "No staff online", x + 7, y + 16, Theme.TEXT_FAINT, a);
                return;
            }
            int ly = y + 16;
            for (String s : lines) {
                text(c, s, x + 7, ly, Theme.TEXT, a);
                ly += 11;
            }
        }
    }

    private static final class StashElement extends HudElement {
        private final String[] lines = new String[5];
        private int count;

        StashElement() {
            super("Stash list", GuiSettings.STASH_LIST, 0, 0, 4, 260);
        }

        @Override
        boolean active() {
            return enabled.get() && StashFinder.current() != null;
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            StashFinder module = StashFinder.current();
            count = 0;
            if (module != null && p != null) {
                for (StashFinder.Stash s : module.stashes()) {
                    if (count >= lines.length) break;
                    double dx = s.chunkX * 16 + 8 - p.getX();
                    double dz = s.chunkZ * 16 + 8 - p.getZ();
                    lines[count++] = (s.chunkX * 16 + 8) + ", " + (s.chunkZ * 16 + 8) + "  x" + s.count
                            + "  " + (int) Math.sqrt(dx * dx + dz * dz) + "m";
                }
            }
            int widest = Draw.width("STASHES");
            for (int i = 0; i < count; i++) widest = Math.max(widest, Draw.width(lines[i]));
            if (count == 0) widest = Math.max(widest, Draw.width("None found yet"));
            w = widest + 14;
            h = 16 + Math.max(1, count) * 11 + 2;
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            background(c, x, y, w, h, a, ax == 1);
            text(c, "STASHES", x + 7, y + 3, color(0f), a);
            if (count == 0) {
                text(c, "None found yet", x + 7, y + 16, Theme.TEXT_FAINT, a);
                return;
            }
            for (int i = 0; i < count; i++) {
                text(c, lines[i], x + 7, y + 16 + i * 11, Theme.TEXT, a);
            }
        }
    }

    private static final class ModuleListElement extends HudElement {
        private static final int LINE = 11;
        private static final String[] SAMPLE = {"Flight", "Auto Eat", "Zoom"};

        private String[] names = new String[0];
        private int[] widths = new int[0];
        private int version = -1;
        private int mode = -1;
        private boolean sampled;

        ModuleListElement() {
            super("Module list", GuiSettings.MODULE_LIST, 1, 0, 4, 4);
        }

        @Override
        void measure(MinecraftClient mc, ClientPlayerEntity p, boolean preview) {
            var manager = LumenClient.modules();
            int sortMode = GuiSettings.LIST_SORT.index();
            boolean useSample = preview && manager.enabledModules().length == 0;
            if (version != manager.activeVersion() || mode != sortMode || sampled != useSample) {
                version = manager.activeVersion();
                mode = sortMode;
                sampled = useSample;
                rebuild(mc, manager.enabledModules(), sortMode, useSample);
            }
            int widest = 0;
            for (int width : widths) widest = Math.max(widest, width);
            w = widest + 8;
            h = Math.max(1, names.length) * LINE;
        }

        private void rebuild(MinecraftClient mc, Module[] enabled, int sortMode, boolean useSample) {
            List<String> list = new ArrayList<>();
            if (useSample) {
                for (String s : SAMPLE) list.add(s);
            } else {
                for (Module m : enabled) list.add(m.name);
            }
            TextRenderer tr = mc.textRenderer;
            if (sortMode == 0) {
                list.sort(Comparator.comparingInt((String s) -> tr.getWidth(s)).reversed());
            } else {
                list.sort(Comparator.naturalOrder());
            }
            names = list.toArray(new String[0]);
            widths = new int[names.length];
            for (int i = 0; i < names.length; i++) widths[i] = tr.getWidth(names[i]);
        }

        @Override
        void draw(DrawContext c, int x, int y, float a) {
            boolean right = ax == 1;
            for (int i = 0; i < names.length; i++) {
                int lw = widths[i] + 8;
                int lx = right ? x + w - lw : x;
                int ly = y + i * LINE;
                background(c, lx, ly, lw, LINE, a, right);
                float phase = names.length <= 1 ? 0f : i / (float) (names.length - 1);
                text(c, names[i], lx + (right ? 3 : 5), ly + 2, color(phase), a);
            }
        }
    }
}
