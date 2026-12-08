package dev.lumen.util;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Player names that automation (currently Auto Clicker) will never attack. Saved with the main config. */
public final class Friends {
    private static final List<String> NAMES = new ArrayList<>();
    private static final List<String> VIEW = Collections.unmodifiableList(NAMES);
    private static final Set<String> LOWER = new HashSet<>();

    private Friends() {}

    public static boolean isFriend(String name) {
        return !LOWER.isEmpty() && LOWER.contains(name.toLowerCase(Locale.ROOT));
    }

    public static boolean add(String name) {
        String n = name.trim();
        if (n.isEmpty() || !LOWER.add(n.toLowerCase(Locale.ROOT))) return false;
        NAMES.add(n);
        return true;
    }

    public static boolean remove(String name) {
        if (!LOWER.remove(name.toLowerCase(Locale.ROOT))) return false;
        NAMES.removeIf(n -> n.equalsIgnoreCase(name));
        return true;
    }

    public static List<String> names() {
        return VIEW;
    }

    public static JsonArray toJson() {
        JsonArray arr = new JsonArray();
        for (String n : NAMES) {
            arr.add(new JsonPrimitive(n));
        }
        return arr;
    }

    public static void fromJson(JsonArray arr) {
        NAMES.clear();
        LOWER.clear();
        for (JsonElement e : arr) {
            add(e.getAsString());
        }
    }
}
