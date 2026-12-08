package dev.lumen.module.impl;

import dev.lumen.gui.EspDraw;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Two things: a list of online staff (found by the rank words in the tab list) and a warning when a player
 * in spectator mode is close to you.
 */
public final class StaffWatch extends Module {
    private static final String[][] KEYWORDS = {
            {"owner", "founder"}, {"admin", "administrator"}, {"mod", "moderator"}, {"helper", "support"},
            {"dev", "developer"}, {"staff"}, {"manager", "head"}};

    private static StaffWatch instance;

    private final ChipSetting ranks = add(new ChipSetting("Ranks", "Which rank words count as staff in the tab list.")
            .add("Owner", 0xFFFF4D5E, true).add("Admin", 0xFFFF7A3D, true).add("Mod", 0xFFFFD93D, true)
            .add("Helper", 0xFF6EE06E, true).add("Dev", 0xFF38BDF8, true).add("Staff", 0xFFB07CFF, true)
            .add("Manager", 0xFFFF4DB8, true));
    private final BoolSetting warn = add(new BoolSetting("Spectator warning",
            "Warn when a spectator is near you.", true));
    private final NumberSetting warnDistance = add(new NumberSetting("Warn distance",
            "How close a spectator must be to trigger the warning, in blocks.", 24, 6, 64, 2));

    private final List<String> staff = new ArrayList<>();
    private AbstractClientPlayerEntity watcher;
    private int tick;

    public StaffWatch() {
        super("Staff Watch", "Lists online staff and warns about nearby spectators", Category.MISC);
        instance = this;
    }

    public static StaffWatch current() {
        StaffWatch s = instance;
        return s != null && s.isEnabled() ? s : null;
    }

    public List<String> staff() {
        return staff;
    }

    @Override
    protected void onDisable() {
        staff.clear();
        watcher = null;
    }

    @Override
    public void onWorldLeave() {
        staff.clear();
        watcher = null;
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        ClientWorld w = mc.world;
        if (p == null || w == null) return;
        tick++;
        if (tick % 5 == 0) findWatcher(p, w);
        if (tick % 20 == 0) refreshStaff();
    }

    private void findWatcher(ClientPlayerEntity p, ClientWorld w) {
        AbstractClientPlayerEntity best = null;
        double bestDist = warnDistance.value();
        for (AbstractClientPlayerEntity other : w.getPlayers()) {
            if (other == p || !other.isSpectator()) continue;
            double d = other.distanceTo(p);
            if (d <= bestDist) {
                best = other;
                bestDist = d;
            }
        }
        watcher = best;
    }

    private void refreshStaff() {
        staff.clear();
        ClientPlayNetworkHandler handler = mc.getNetworkHandler();
        if (handler == null) return;
        for (PlayerListEntry entry : handler.getPlayerList()) {
            Text display = entry.getDisplayName();
            if (display == null) continue;
            String shown = display.getString();
            if (isStaff(shown.toLowerCase(Locale.ROOT)) && staff.size() < 12) {
                staff.add(shown.trim());
            }
        }
    }

    private boolean isStaff(String lower) {
        String[] words = lower.split("[^a-z0-9]+");
        for (int i = 0; i < KEYWORDS.length && i < ranks.size(); i++) {
            if (!ranks.on(i)) continue;
            for (String keyword : KEYWORDS[i]) {
                for (String word : words) {
                    if (word.equals(keyword)) return true;
                }
            }
        }
        return false;
    }

    @Override
    public void onOverlay(DrawContext c) {
        AbstractClientPlayerEntity w = watcher;
        ClientPlayerEntity p = mc.player;
        if (!warn.get() || w == null || p == null || w.isRemoved()) return;
        EspDraw.warning(c, "SPECTATOR NEARBY", w.getName().getString() + " is watching you  (" + (int) w.distanceTo(p) + "m)");
    }
}
