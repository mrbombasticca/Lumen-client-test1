package dev.lumen.setting;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Arrays;

/** A 3x3 grid of toggleable cells, indexed row-major (0..8). */
public final class GridSetting extends Setting {
    public static final int SIZE = 9;

    private final boolean[] cells = new boolean[SIZE];

    public GridSetting(String name, String description) {
        super(name, description);
        Arrays.fill(cells, true);
    }

    public boolean get(int i) {
        return cells[i];
    }

    public void toggle(int i) {
        cells[i] = !cells[i];
    }

    public int enabledCount() {
        int n = 0;
        for (boolean c : cells) {
            if (c) n++;
        }
        return n;
    }

    @Override
    public JsonElement toJson() {
        JsonArray arr = new JsonArray();
        for (boolean c : cells) {
            arr.add(new JsonPrimitive(c));
        }
        return arr;
    }

    @Override
    public void fromJson(JsonElement json) {
        JsonArray arr = json.getAsJsonArray();
        for (int i = 0; i < SIZE && i < arr.size(); i++) {
            cells[i] = arr.get(i).getAsBoolean();
        }
    }
}
