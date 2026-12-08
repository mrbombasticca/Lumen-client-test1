package dev.lumen.module.impl;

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
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Set;

/**
 * Gently turns your aim toward the best target inside a cone in front of you. Each tick it closes only a
 * fraction of the gap (and never more than the max speed), so it feels like a nudge, not a snap.
 * Rotation is applied at the end of the tick so the game's own smoothing blends it with your mouse movement.
 */
public final class AimAssist extends Module {
    private static final int PLAYERS = 0;
    private static final int HOSTILE = 1;
    private static final int NEUTRAL = 2;
    private static final int ANIMALS = 3;
    /** Mobs that only fight back when provoked. */
    private static final Set<EntityType<?>> NEUTRAL_TYPES = Set.of(
            EntityType.ENDERMAN, EntityType.ZOMBIFIED_PIGLIN, EntityType.WOLF, EntityType.BEE,
            EntityType.POLAR_BEAR, EntityType.IRON_GOLEM, EntityType.LLAMA, EntityType.TRADER_LLAMA,
            EntityType.PANDA, EntityType.DOLPHIN, EntityType.GOAT);

    private static final double[] AIM_HEIGHT = {0.92, 0.65, 0.15};

    private final NumberSetting range = add(new NumberSetting("Range",
            "How far away a target can be, in blocks.", 4.5, 2, 8, 0.5));
    private final NumberSetting fov = add(new NumberSetting("FOV",
            "Only targets within this angle of where you are looking.", 60, 10, 180, 5));
    private final NumberSetting maxSpeed = add(new NumberSetting("Max speed",
            "Largest turn per tick, in degrees.", 8, 1, 40, 1));
    private final NumberSetting strength = add(new NumberSetting("Strength",
            "How much of the gap is closed each tick. Lower is smoother.", 0.35, 0.05, 1.0, 0.05));
    private final ModeSetting aimPoint = add(new ModeSetting("Aim point",
            "Where on the target to aim.", 1, "Head", "Chest", "Feet"));
    private final ChipSetting targets = add(new ChipSetting("Targets", "Who the aim assist works on.")
            .add("Players", 0xFFFF4D5E, true)
            .add("Hostile", 0xFFFF7A3D, true)
            .add("Neutral", 0xFFFFD93D, false)
            .add("Animals", 0xFF6EE06E, false));
    private final BoolSetting onlyAttacking = add(new BoolSetting("Only while attacking",
            "Assist only while you hold the attack button.", true));
    private final BoolSetting needSight = add(new BoolSetting("Line of sight",
            "Ignore targets you cannot see (behind blocks).", true));
    private final BoolSetting ignoreFriends = add(new BoolSetting("Ignore friends",
            "Never aim at players on your friends list.", true));
    private final BoolSetting showFov = add(new BoolSetting("Show FOV circle",
            "Draw a circle on screen showing the assist cone.", false));

    public AimAssist() {
        super("Aim Assist", "Nudges your aim toward nearby targets", Category.COMBAT);
    }

    private static int kind(Entity e) {
        if (e instanceof PlayerEntity) return PLAYERS;
        if (!(e instanceof LivingEntity)) return -1;
        if (NEUTRAL_TYPES.contains(e.getType())) return NEUTRAL;
        switch (e.getType().getSpawnGroup().name()) {
            case "MONSTER":
                return HOSTILE;
            case "CREATURE":
                return ANIMALS;
            default:
                return -1;
        }
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null || mc.currentScreen != null) return;
        if (onlyAttacking.get() && !mc.options.attackKey.isPressed()) return;

        Vec3d eye = p.getEyePos();
        double factor = AIM_HEIGHT[aimPoint.index()];
        double rangeSq = range.value() * range.value();
        double halfFov = fov.value() * 0.5;

        float bestYaw = 0f;
        float bestPitch = 0f;
        double bestAngle = Double.MAX_VALUE;
        boolean found = false;

        for (Entity e : w.getEntities()) {
            if (e == p || !(e instanceof LivingEntity target) || !target.isAlive() || target.isSpectator()) continue;
            int k = kind(e);
            if (k < 0 || !targets.on(k)) continue;
            if (ignoreFriends.get() && e instanceof PlayerEntity other && Friends.isFriend(other.getName().getString())) {
                continue;
            }

            double dx = target.getX() - eye.x;
            double dy = target.getY() + target.getHeight() * factor - eye.y;
            double dz = target.getZ() - eye.z;
            if (dx * dx + dy * dy + dz * dz > rangeSq) continue;

            float yawT = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
            float pitchT = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
            float dYaw = MathHelper.wrapDegrees(yawT - p.getYaw());
            float dPitch = pitchT - p.getPitch();
            double angle = Math.hypot(dYaw, dPitch);
            if (angle > halfFov || angle >= bestAngle) continue;
            if (needSight.get() && !p.canSee(target)) continue;

            bestAngle = angle;
            bestYaw = dYaw;
            bestPitch = dPitch;
            found = true;
        }
        if (!found) return;

        float k = strength.floatValue();
        float max = maxSpeed.floatValue();
        float stepYaw = MathHelper.clamp(bestYaw * k, -max, max);
        float stepPitch = MathHelper.clamp(bestPitch * k, -max, max);
        p.setYaw(p.getYaw() + stepYaw);
        p.setPitch(MathHelper.clamp(p.getPitch() + stepPitch, -90f, 90f));
    }

    @Override
    public void onOverlay(DrawContext c) {
        if (!showFov.get()) return;
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();
        float camFov = Projection.fov > 0f ? Projection.fov : mc.options.getFov().getValue();
        double radius = Math.tan(Math.toRadians(fov.value() * 0.5)) / Math.tan(Math.toRadians(camFov * 0.5)) * sh * 0.5;
        if (radius < 4 || radius > sh) return;

        int color = (0xA0 << 24) | (Hud.accent(0f) & 0xFFFFFF);
        int points = 72;
        for (int i = 0; i < points; i++) {
            double a = i * (Math.PI * 2.0 / points);
            int x = sw / 2 + (int) Math.round(Math.cos(a) * radius);
            int y = sh / 2 + (int) Math.round(Math.sin(a) * radius);
            c.fill(x, y, x + 2, y + 1, color);
        }
    }
}
