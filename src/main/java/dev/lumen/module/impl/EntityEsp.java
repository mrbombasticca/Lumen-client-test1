package dev.lumen.module.impl;

import dev.lumen.gui.EspDraw;
import dev.lumen.gui.Hud;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.util.Friends;
import dev.lumen.util.Projection;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.passive.MerchantEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Draws a box (with name, health and distance) around the kinds of entity you pick, through walls.
 * It is a 2D overlay computed from the camera, so it costs nothing while the module is off and only
 * touches entities within range while on.
 */
public final class EntityEsp extends Module {
    private static final int PLAYERS = 0;
    private static final int HOSTILE = 1;
    private static final int NEUTRAL = 2;
    private static final int ANIMALS = 3;
    private static final int VILLAGERS = 4;
    private static final int WATER = 5;
    private static final int AMBIENT = 6;
    private static final int ITEMS = 7;
    private static final int CRYSTALS = 8;
    private static final int FRIEND_COLOR = 0xFF2ECC71;
    private static final int MAX_TRACERS = 16;

    /** Mobs that only fight back when provoked. */
    private static final Set<EntityType<?>> NEUTRAL_TYPES = Set.of(
            EntityType.ENDERMAN, EntityType.ZOMBIFIED_PIGLIN, EntityType.WOLF, EntityType.BEE,
            EntityType.POLAR_BEAR, EntityType.IRON_GOLEM, EntityType.LLAMA, EntityType.TRADER_LLAMA,
            EntityType.PANDA, EntityType.DOLPHIN, EntityType.GOAT);

    private static final Map<EntityType<?>, String> NAMES = new HashMap<>();

    private final ChipSetting targets = add(new ChipSetting("Targets", "Which entities get a box.")
            .add("Players", 0xFFFF4D5E, true)
            .add("Hostile", 0xFFFF7A3D, true)
            .add("Neutral", 0xFFFFD93D, false)
            .add("Animals", 0xFF6EE06E, false)
            .add("Villagers", 0xFFB07CFF, false)
            .add("Water", 0xFF38BDF8, false)
            .add("Ambient", 0xFF9CA3AF, false)
            .add("Items", 0xFF22D3EE, false)
            .add("Crystals", 0xFFFF4DB8, true));
    private final NumberSetting range = add(new NumberSetting("Range",
            "How far away entities are shown, in blocks.", 64, 8, 128, 4));
    private final ModeSetting style = add(new ModeSetting("Style",
            "Look of the boxes.", 1, "Box", "Corners", "Filled"));
    private final ModeSetting colors = add(new ModeSetting("Colors",
            "Category = a colour per kind of entity. Accent = your GUI accent colour.", 0, "Category", "Accent"));
    private final BoolSetting names = add(new BoolSetting("Names", "Show the entity's name.", true));
    private final BoolSetting health = add(new BoolSetting("Health", "Show a health bar.", true));
    private final BoolSetting distance = add(new BoolSetting("Distance", "Show the distance in blocks.", true));
    private final BoolSetting tracers = add(new BoolSetting("Tracers", "Draw lines from the bottom of the screen.", false));
    private final BoolSetting friends = add(new BoolSetting("Friends green",
            "Show players on your friends list in green.", true));
    private final NumberSetting maxTargets = add(new NumberSetting("Max boxes",
            "Upper limit of boxes drawn per frame.", 60, 10, 150, 5));

    private final int[] rect = new int[4];

    public EntityEsp() {
        super("Entity ESP", "Boxes around players, mobs and animals through walls", Category.RENDER);
    }

    private static int category(Entity e) {
        if (e instanceof PlayerEntity) return PLAYERS;
        if (e instanceof ItemEntity) return ITEMS;
        if (e instanceof EndCrystalEntity) return CRYSTALS;
        if (e instanceof MerchantEntity) return VILLAGERS;
        if (!(e instanceof LivingEntity)) return -1;
        if (NEUTRAL_TYPES.contains(e.getType())) return NEUTRAL;
        switch (e.getType().getSpawnGroup().name()) {
            case "MONSTER":
                return HOSTILE;
            case "CREATURE":
                return ANIMALS;
            case "AMBIENT":
                return AMBIENT;
            case "WATER_CREATURE":
            case "WATER_AMBIENT":
            case "UNDERGROUND_WATER_CREATURE":
            case "AXOLOTLS":
                return WATER;
            default:
                return -1;
        }
    }

    @Override
    public void onOverlay(DrawContext c) {
        ClientPlayerEntity player = mc.player;
        ClientWorld world = mc.world;
        if (player == null || world == null || !Projection.begin(mc)) return;

        float partial = Projection.partial();
        double rangeSq = range.value() * range.value();
        int style = this.style.index();
        boolean byCategory = colors.index() == 0;
        int budget = maxTargets.intValue();
        int tracersLeft = tracers.get() ? MAX_TRACERS : 0;
        int sw = Projection.screenW();
        int sh = Projection.screenH();

        for (Entity e : world.getEntities()) {
            if (budget <= 0) break;
            if (e == player && !Freecam.isActive()) continue;
            int cat = category(e);
            if (cat < 0 || !targets.on(cat)) continue;

            Vec3d pos = e.getLerpedPos(partial);
            double dx = pos.x - Projection.camX();
            double dy = pos.y - Projection.camY();
            double dz = pos.z - Projection.camZ();
            double d2 = dx * dx + dy * dy + dz * dz;
            if (d2 > rangeSq) continue;

            double half = e.getWidth() * 0.5;
            if (!Projection.projectBox(pos.x - half, pos.y, pos.z - half,
                    pos.x + half, pos.y + e.getHeight(), pos.z + half, rect)) {
                continue;
            }
            budget--;

            boolean friend = friends.get() && e instanceof PlayerEntity pl && Friends.isFriend(pl.getName().getString());
            int color = friend ? FRIEND_COLOR
                    : (byCategory ? targets.color(cat) : Hud.accent(Math.min(1f, (float) (d2 / rangeSq))));
            EspDraw.box(c, rect[0], rect[1], rect[2], rect[3], color, style);

            int midX = (rect[0] + rect[2]) / 2;
            if (health.get() && e instanceof LivingEntity living && cat != ITEMS) {
                EspDraw.healthBar(c, rect[0] - 5, rect[1], rect[3], living.getHealth() / Math.max(1f, living.getMaxHealth()));
            }
            if (names.get() || distance.get()) {
                String text;
                if (names.get()) {
                    String n = e instanceof PlayerEntity pl ? pl.getName().getString()
                            : NAMES.computeIfAbsent(e.getType(), t -> t.getName().getString());
                    text = distance.get() ? n + " " + (int) Math.sqrt(d2) + "m" : n;
                } else {
                    text = (int) Math.sqrt(d2) + "m";
                }
                EspDraw.label(c, text, midX, rect[1] - 11, color);
            }
            if (tracersLeft > 0) {
                tracersLeft--;
                EspDraw.tracer(c, sw / 2, sh, midX, rect[3], color);
            }
        }
    }
}
