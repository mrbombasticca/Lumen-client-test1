package dev.lumen.gui;

import com.google.gson.JsonObject;
import dev.lumen.module.Category;
import dev.lumen.util.Friends;

import java.util.EnumMap;

/** GUI state that survives closing the GUI and restarting the game: panel positions, GUI settings, friends. */
public final class GuiState {
    static final class Pos {
        int x;
        int y;
        boolean collapsed;
        boolean placed;
    }

    private static final EnumMap<Category, Pos> POSITIONS = new EnumMap<>(Category.class);

    static {
        for (Category c : Category.values()) {
            POSITIONS.put(c, new Pos());
        }
    }

    private GuiState() {}

    static Pos pos(Category c) {
        return POSITIONS.get(c);
    }

    static void resetLayout() {
        for (Pos p : POSITIONS.values()) {
            p.placed = false;
            p.collapsed = false;
        }
    }

    public static JsonObject toJson() {
        JsonObject root = new JsonObject();
        JsonObject panels = new JsonObject();
        for (Category c : Category.values()) {
            Pos p = POSITIONS.get(c);
            if (!p.placed) continue;
            JsonObject o = new JsonObject();
            o.addProperty("x", p.x);
            o.addProperty("y", p.y);
            o.addProperty("collapsed", p.collapsed);
            panels.add(c.name(), o);
        }
        root.add("panels", panels);
        root.add("settings", GuiSettings.toJson());
        root.add("friends", Friends.toJson());
        root.add("hud", Hud.positionsToJson());
        return root;
    }

    public static void fromJson(JsonObject root) {
        if (root.has("settings")) GuiSettings.fromJson(root.getAsJsonObject("settings"));
        if (root.has("friends")) Friends.fromJson(root.getAsJsonArray("friends"));
        if (root.has("hud")) Hud.positionsFromJson(root.getAsJsonObject("hud"));
        if (!root.has("panels")) return;
        JsonObject panels = root.getAsJsonObject("panels");
        for (Category c : Category.values()) {
            if (!panels.has(c.name())) continue;
            JsonObject o = panels.getAsJsonObject(c.name());
            Pos p = POSITIONS.get(c);
            p.x = o.get("x").getAsInt();
            p.y = o.get("y").getAsInt();
            p.collapsed = o.has("collapsed") && o.get("collapsed").getAsBoolean();
            p.placed = true;
        }
    }
}
