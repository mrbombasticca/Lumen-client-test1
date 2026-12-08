package dev.lumen.module;

import dev.lumen.gui.GuiSettings;
import dev.lumen.util.Chat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Owns all modules and forwards game events to the enabled ones only. The set of enabled modules
 * is cached in an array that is rebuilt on toggle, so dispatching never allocates. Each call is
 * isolated: an exception disables the offending module and the others carry on.
 */
public final class ModuleManager {
    private static final Module[] NONE = new Module[0];

    private final List<Module> all = new ArrayList<>();
    private final List<Module> allView = Collections.unmodifiableList(all);
    private Module[] active = NONE;
    private int activeVersion;

    public void register(Module module) {
        all.add(module);
    }

    public List<Module> all() {
        return allView;
    }

    /** Changes whenever a module is enabled or disabled; lets the HUD cache its sorted list. */
    public int activeVersion() {
        return activeVersion;
    }

    /** The currently enabled modules. Treat as read-only. */
    public Module[] enabledModules() {
        return active;
    }

    public void rebuildActive() {
        activeVersion++;
        int n = 0;
        for (Module m : all) {
            if (m.isEnabled()) n++;
        }
        if (n == 0) {
            active = NONE;
            return;
        }
        Module[] next = new Module[n];
        int i = 0;
        for (Module m : all) {
            if (m.isEnabled()) next[i++] = m;
        }
        active = next;
    }

    /**
     * Handles every module's key binding. Toggle modules flip on each press; hold modules are
     * enabled for exactly as long as the key is held. Runs only for key presses made with no screen open.
     */
    public void pollBinds() {
        MinecraftClient mc = MinecraftClient.getInstance();
        boolean inWorld = mc.player != null && mc.world != null;
        for (Module m : all) {
            if (m.holdToEnable()) {
                boolean down = inWorld && m.bind.isPressed();
                while (m.bind.wasPressed()) { /* drain */ }
                if (down != m.bindDown) {
                    m.bindDown = down;
                    m.setEnabled(down);
                }
            } else {
                while (m.bind.wasPressed()) {
                    if (!inWorld) continue;
                    m.setEnabled(!m.isEnabled());
                }
            }
        }
    }

    public void preTick() {
        Module[] a = active;
        if (a.length == 0 || !inWorld()) return;
        for (Module m : a) {
            try {
                m.onPreTick();
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void tick() {
        Module[] a = active;
        if (a.length == 0 || !inWorld()) return;
        for (Module m : a) {
            try {
                m.onTick();
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void overlay(DrawContext context) {
        Module[] a = active;
        if (a.length == 0) return;
        for (Module m : a) {
            try {
                m.onOverlay(context);
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void entityLoad(Entity entity) {
        Module[] a = active;
        if (a.length == 0 || !inWorld()) return;
        for (Module m : a) {
            try {
                m.onEntityLoad(entity);
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void attack(Entity target) {
        Module[] a = active;
        if (a.length == 0) return;
        for (Module m : a) {
            try {
                m.onAttack(target);
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void useBlock(PlayerEntity player, Hand hand, BlockHitResult hit) {
        Module[] a = active;
        if (a.length == 0) return;
        for (Module m : a) {
            try {
                m.onUseBlock(player, hand, hit);
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    public void worldLeave() {
        for (Module m : active) {
            try {
                m.onWorldLeave();
            } catch (Throwable t) {
                m.fail(t);
            }
        }
    }

    private static boolean inWorld() {
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && mc.world != null;
    }
}
