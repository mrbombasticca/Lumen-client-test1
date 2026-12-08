package dev.lumen.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

public final class ModeSetting extends Setting {
    private final String[] options;
    private int index;

    public ModeSetting(String name, String description, int defaultIndex, String... options) {
        super(name, description);
        this.options = options;
        this.index = Math.max(0, Math.min(options.length - 1, defaultIndex));
    }

    public String get() {
        return options[index];
    }

    public int index() {
        return index;
    }

    public void set(int i) {
        index = Math.floorMod(i, options.length);
    }

    public void cycle(int direction) {
        set(index + direction);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(options[index]);
    }

    @Override
    public void fromJson(JsonElement json) {
        String s = json.getAsString();
        for (int i = 0; i < options.length; i++) {
            if (options[i].equals(s)) {
                index = i;
                return;
            }
        }
    }
}
