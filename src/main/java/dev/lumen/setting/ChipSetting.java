package dev.lumen.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.ArrayList;
import java.util.List;

/** A set of named on/off chips with colours, e.g. which blocks or which kinds of mob to show. */
public final class ChipSetting extends Setting {
    private static final class Entry {
        final String label;
        final int color;
        boolean on;

        Entry(String label, int color, boolean on) {
            this.label = label;
            this.color = color;
            this.on = on;
        }
    }

    private final List<Entry> entries = new ArrayList<>();
    private int version;

    public ChipSetting(String name, String description) {
        super(name, description);
    }

    public ChipSetting add(String label, int color, boolean defaultOn) {
        entries.add(new Entry(label, color, defaultOn));
        version++;
        return this;
    }

    public int size() {
        return entries.size();
    }

    public String label(int i) {
        return entries.get(i).label;
    }

    public int color(int i) {
        return entries.get(i).color;
    }

    public boolean on(int i) {
        return entries.get(i).on;
    }

    public void toggle(int i) {
        Entry e = entries.get(i);
        e.on = !e.on;
        version++;
    }

    public void setAll(boolean value) {
        for (Entry e : entries) {
            e.on = value;
        }
        version++;
    }

    /** Increases whenever a chip changes, so caches can tell when to rebuild. */
    public int version() {
        return version;
    }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        for (Entry e : entries) {
            o.addProperty(e.label, e.on);
        }
        return o;
    }

    @Override
    public void fromJson(JsonElement json) {
        JsonObject o = json.getAsJsonObject();
        for (Entry e : entries) {
            if (o.has(e.label)) e.on = o.get(e.label).getAsBoolean();
        }
        version++;
    }
}
