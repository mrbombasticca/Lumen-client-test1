package dev.lumen.module;

import dev.lumen.LumenClient;
import dev.lumen.gui.Toasts;
import dev.lumen.setting.Setting;
import dev.lumen.util.Chat;
import dev.lumen.util.Keys;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Base class for every feature. A module only receives events while it is enabled, so a disabled
 * module costs nothing per tick. Override just the hooks you need.
 *
 * Every module owns a key binding. It is registered with Fabric, so it shows up under
 * Options > Controls > Lumen, is saved with the rest of your key binds, and can also be changed
 * from the GUI (open a module's settings and click "Bind").
 */
public abstract class Module {
    protected static final MinecraftClient mc = MinecraftClient.getInstance();

    public final String name;
    public final String description;
    public final Category category;
    public final String id;
    public final KeyBinding bind;

    /** Used by the manager to detect press/release edges for hold-to-enable modules. */
    boolean bindDown;

    private final List<Setting> settings = new ArrayList<>();
    private final List<Setting> settingsView = Collections.unmodifiableList(settings);
    private boolean enabled;

    protected Module(String name, String description, Category category) {
        this.name = name;
        this.description = description;
        this.category = category;
        this.id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        this.bind = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.lumen.toggle." + id, InputUtil.Type.KEYSYM, defaultKey(), Keys.CATEGORY));
    }

    protected final <S extends Setting> S add(S setting) {
        settings.add(setting);
        return setting;
    }

    public final List<Setting> settings() {
        return settingsView;
    }

    public final boolean isEnabled() {
        return enabled;
    }

    /** Whether the enabled state is restored on the next launch. */
    public boolean persistsEnabled() {
        return true;
    }

    /** Default key (GLFW key code). Unbound unless a module overrides this. */
    protected int defaultKey() {
        return GLFW.GLFW_KEY_UNKNOWN;
    }

    /** true = enabled only while the key is held; false = the key toggles the module. */
    public boolean holdToEnable() {
        return false;
    }

    public final void setEnabled(boolean on) {
        if (on == enabled) return;
        if (on) {
            boolean accepted;
            try {
                accepted = onEnable();
            } catch (Throwable t) {
                LumenClient.LOGGER.error("Module {} failed to enable", name, t);
                accepted = false;
            }
            if (!accepted) return;
            enabled = true;
        } else {
            enabled = false;
            try {
                onDisable();
            } catch (Throwable t) {
                LumenClient.LOGGER.error("Module {} failed to clean up", name, t);
            }
        }
        LumenClient.modules().rebuildActive();
        if (mc.player != null) Toasts.push(name, enabled);
    }

    /** Called by the manager when a hook throws: the module is shut down, everything else keeps running. */
    final void fail(Throwable t) {
        LumenClient.LOGGER.error("Module {} crashed and was disabled", name, t);
        setEnabled(false);
        Chat.warn(name + " was disabled after an error (" + t.getClass().getSimpleName() + "). See the log.");
    }

    // ---- lifecycle hooks -------------------------------------------------------------------

    /** @return false to refuse being enabled (e.g. missing prerequisites). */
    protected boolean onEnable() {
        return true;
    }

    protected void onDisable() {}

    /** Start of the client tick, before player movement is processed. */
    public void onPreTick() {}

    /** End of the client tick. */
    public void onTick() {}

    public void onEntityLoad(Entity entity) {}

    /** Draw on top of the world, before the HUD elements (used by the ESP modules). */
    public void onOverlay(DrawContext context) {}

    public void onUseBlock(PlayerEntity player, Hand hand, BlockHitResult hit) {}

    /** The local player attacked this entity. */
    public void onAttack(Entity target) {}

    /** Disconnected from a world/server. Called only while enabled. */
    public void onWorldLeave() {}
}
