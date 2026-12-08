package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

/**
 * Maximum brightness via a client-side, endless Night Vision effect (no icon, no particles).
 * If you already have a real Night Vision effect it is left alone.
 */
public final class Fullbright extends Module {
    private boolean applied;

    public Fullbright() {
        super("Fullbright", "Maximum brightness everywhere", Category.RENDER);
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null) return;
        if (!p.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
            p.addStatusEffect(new StatusEffectInstance(
                    StatusEffects.NIGHT_VISION, StatusEffectInstance.INFINITE, 0, true, false, false));
            applied = true;
        }
    }

    @Override
    protected void onDisable() {
        ClientPlayerEntity p = mc.player;
        if (applied && p != null) {
            p.removeStatusEffect(StatusEffects.NIGHT_VISION);
        }
        applied = false;
    }

    @Override
    public void onWorldLeave() {
        applied = false;
    }
}
