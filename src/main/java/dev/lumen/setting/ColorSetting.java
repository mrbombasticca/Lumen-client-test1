package dev.lumen.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.List;

/**
 * A colour picked from a palette, or Rainbow (animated), or Custom (three RGB sliders).
 * Resolving the actual colour (including the rainbow animation) is done by the GUI's Theme.
 */
public final class ColorSetting extends Setting {
    public static final int[] PALETTE = {
            0xFFFF4DB8, 0xFFFF4D5E, 0xFFFF8A3D, 0xFFFFD93D,
            0xFFA3E635, 0xFF2ECC71, 0xFF14B8A6, 0xFF22D3EE,
            0xFF38BDF8, 0xFF2F8CFF, 0xFF6366F1, 0xFF8B5CFF,
            0xFFD946EF, 0xFFFB7185, 0xFFE5E7EB, 0xFF9CA3AF};
    public static final String[] NAMES = {
            "Pink", "Red", "Orange", "Yellow", "Lime", "Green", "Teal", "Cyan",
            "Sky", "Blue", "Indigo", "Purple", "Magenta", "Rose", "White", "Gray",
            "Rainbow", "Custom"};
    public static final int RAINBOW = PALETTE.length;
    public static final int CUSTOM = PALETTE.length + 1;
    public static final int COUNT = PALETTE.length + 2;

    private final NumberSetting red = new NumberSetting("Red", "Red part of the custom colour.", 255, 0, 255, 1);
    private final NumberSetting green = new NumberSetting("Green", "Green part of the custom colour.", 255, 0, 255, 1);
    private final NumberSetting blue = new NumberSetting("Blue", "Blue part of the custom colour.", 255, 0, 255, 1);
    private final List<Setting> customSliders = List.of(red, green, blue);
    private int index;

    public ColorSetting(String name, String description, int defaultIndex) {
        super(name, description);
        this.index = Math.floorMod(defaultIndex, COUNT);
    }

    public int index() {
        return index;
    }

    public void set(int i) {
        index = Math.floorMod(i, COUNT);
    }

    public boolean isCustom() {
        return index == CUSTOM;
    }

    public boolean isRainbow() {
        return index == RAINBOW;
    }

    /** The slider settings shown while Custom is selected. */
    public List<Setting> customSliders() {
        return customSliders;
    }

    public int customColor() {
        return 0xFF000000 | (red.intValue() << 16) | (green.intValue() << 8) | blue.intValue();
    }

    @Override
    public JsonElement toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("index", index);
        o.addProperty("r", red.intValue());
        o.addProperty("g", green.intValue());
        o.addProperty("b", blue.intValue());
        return o;
    }

    @Override
    public void fromJson(JsonElement json) {
        JsonObject o = json.getAsJsonObject();
        if (o.has("index")) set(o.get("index").getAsInt());
        if (o.has("r")) red.set(o.get("r").getAsInt());
        if (o.has("g")) green.set(o.get("g").getAsInt());
        if (o.has("b")) blue.set(o.get("b").getAsInt());
    }
}
