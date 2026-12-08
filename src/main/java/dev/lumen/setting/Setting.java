package dev.lumen.setting;

import com.google.gson.JsonElement;

/**
 * Base class for module settings. Subclasses keep their value in primitive fields so that
 * reading a setting every tick never allocates.
 */
public abstract class Setting {
    public final String name;
    public final String description;

    protected Setting(String name, String description) {
        this.name = name;
        this.description = description;
    }

    public abstract JsonElement toJson();

    /** May throw a RuntimeException on malformed input; the loader catches it per setting. */
    public abstract void fromJson(JsonElement json);
}
