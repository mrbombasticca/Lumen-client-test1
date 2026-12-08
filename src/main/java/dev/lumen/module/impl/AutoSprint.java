package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;

/** Holds the sprint key for you whenever you walk forward. Vanilla still decides when sprinting is allowed. */
public final class AutoSprint extends Module {
    private boolean forced;

    public AutoSprint() {
        super("Auto Sprint", "Sprint automatically while moving forward", Category.MOVEMENT);
    }

    @Override
    protected void onDisable() {
        release();
    }

    @Override
    public void onPreTick() {
        GameOptions o = mc.options;
        if (mc.currentScreen == null && o.forwardKey.isPressed() && !o.sneakKey.isPressed()) {
            o.sprintKey.setPressed(true);
            forced = true;
        } else if (forced) {
            release();
        }
    }

    /** Puts the sprint key back to whatever your keyboard is actually doing. */
    private void release() {
        if (forced) {
            KeyBinding.updatePressedStates();
            forced = false;
        }
    }
}
