package dev.lumen.gui;

import com.google.gson.JsonObject;
import dev.lumen.setting.BoolSetting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * One draggable piece of the HUD. Its position is stored as an anchor corner plus an offset from
 * that corner, so it keeps its place when the window size or GUI scale changes.
 */
abstract class HudElement {
    final String name;
    final BoolSetting enabled;

    int ax;   // 0 = anchored to the left edge, 1 = right edge
    int ay;   // 0 = top edge, 1 = bottom edge
    int ox;   // distance from the anchored vertical edge
    int oy;   // distance from the anchored horizontal edge
    int w = 40;
    int h = 13;

    private final int defAx, defAy, defOx, defOy;

    HudElement(String name, BoolSetting enabled, int ax, int ay, int ox, int oy) {
        this.name = name;
        this.enabled = enabled;
        this.defAx = this.ax = ax;
        this.defAy = this.ay = ay;
        this.defOx = this.ox = ox;
        this.defOy = this.oy = oy;
    }

    /** Whether the element is drawn in the real HUD. The editor still shows inactive ones, faded. */
    boolean active() {
        return enabled.get();
    }

    /** Updates the text/size. {@code player} may be null; {@code preview} is true inside the HUD editor. */
    abstract void measure(MinecraftClient mc, ClientPlayerEntity player, boolean preview);

    /** {@code a} is an opacity multiplier (the editor draws switched-off elements faded). */
    abstract void draw(DrawContext c, int x, int y, float a);

    int x(int screenW) {
        return ax == 0 ? ox : screenW - w - ox;
    }

    int y(int screenH) {
        return ay == 0 ? oy : screenH - h - oy;
    }

    /** Free movement while dragging: temporarily anchors to the top-left corner. */
    void moveTo(int x, int y, int screenW, int screenH) {
        ax = 0;
        ay = 0;
        ox = Math.max(0, Math.min(x, Math.max(0, screenW - w)));
        oy = Math.max(0, Math.min(y, Math.max(0, screenH - h)));
    }

    /** After a drag: re-anchors to the nearest corner so the element hugs it on any screen size. */
    void anchorNearest(int screenW, int screenH) {
        int x = x(screenW);
        int y = y(screenH);
        ax = x + w / 2 > screenW / 2 ? 1 : 0;
        ay = y + h / 2 > screenH / 2 ? 1 : 0;
        ox = Math.max(0, ax == 0 ? x : screenW - w - x);
        oy = Math.max(0, ay == 0 ? y : screenH - h - y);
    }

    void reset() {
        ax = defAx;
        ay = defAy;
        ox = defOx;
        oy = defOy;
    }

    JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("ax", ax);
        o.addProperty("ay", ay);
        o.addProperty("ox", ox);
        o.addProperty("oy", oy);
        return o;
    }

    void fromJson(JsonObject o) {
        ax = o.get("ax").getAsInt() == 0 ? 0 : 1;
        ay = o.get("ay").getAsInt() == 0 ? 0 : 1;
        ox = Math.max(0, o.get("ox").getAsInt());
        oy = Math.max(0, o.get("oy").getAsInt());
    }
}
