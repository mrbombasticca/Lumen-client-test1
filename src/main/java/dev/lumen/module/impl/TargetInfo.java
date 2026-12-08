package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.NumberSetting;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;

/**
 * Every time you hit a player, a small card shows their name, health and gear. (Servers only send other
 * players' armor and held items to your client, so the rest of their hotbar is not available.)
 */
public final class TargetInfo extends Module {
    private static TargetInfo instance;

    private final NumberSetting duration = add(new NumberSetting("Show for",
            "Seconds the card stays after your last hit.", 6, 2, 20, 1));

    private PlayerEntity target;
    private long lastHitNs;

    public TargetInfo() {
        super("Target Info", "Shows name, health and gear of the player you hit", Category.COMBAT);
        instance = this;
    }

    public static TargetInfo current() {
        TargetInfo t = instance;
        return t != null && t.isEnabled() ? t : null;
    }

    /** The player to show, or null when there is none or the card timed out. */
    public PlayerEntity target() {
        PlayerEntity t = target;
        if (t == null || t.isRemoved() || !t.isAlive()) return null;
        if (System.nanoTime() - lastHitNs > duration.intValue() * 1_000_000_000L) return null;
        return t;
    }

    @Override
    protected void onDisable() {
        target = null;
    }

    @Override
    public void onWorldLeave() {
        target = null;
    }

    @Override
    public void onAttack(Entity attacked) {
        if (attacked instanceof PlayerEntity other && other != mc.player) {
            target = other;
            lastHitNs = System.nanoTime();
        }
    }
}
