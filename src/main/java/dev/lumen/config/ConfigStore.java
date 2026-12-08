package dev.lumen.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.lumen.LumenClient;
import dev.lumen.gui.GuiState;
import dev.lumen.module.Module;
import dev.lumen.module.ModuleManager;
import dev.lumen.setting.Setting;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Persists everything to config/lumen.json (module states and settings, GUI layout and theme,
 * friends) and manages named profiles in config/lumen/profiles/ (module states and settings only).
 * The JSON snapshot is built on the calling thread (cheap, no I/O) and the main file is written on a
 * background thread so the game never stalls on disk.
 */
public final class ConfigStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final ExecutorService IO = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Lumen-IO");
        t.setDaemon(true);
        return t;
    });

    private ConfigStore() {}

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumen.json");
    }

    private static Path profilesDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("lumen").resolve("profiles");
    }

    // ---- main config --------------------------------------------------------------------------

    public static void load(ModuleManager manager) {
        Path file = path();
        if (!Files.exists(file)) return;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            try {
                if (root.has("gui")) GuiState.fromJson(root.getAsJsonObject("gui"));
            } catch (RuntimeException e) {
                LumenClient.LOGGER.warn("Ignoring invalid GUI section in lumen.json");
            }
            if (root.has("modules")) applyModules(root.getAsJsonObject("modules"), manager);
        } catch (IOException | RuntimeException e) {
            LumenClient.LOGGER.warn("Could not read lumen.json, using defaults", e);
        }
    }

    /** Snapshot now, write in the background. */
    public static void saveAsync() {
        JsonObject snapshot = snapshot();
        IO.execute(() -> write(path(), snapshot));
    }

    /** Used at shutdown: queued behind any pending write, waits briefly for completion. */
    public static void saveNow() {
        JsonObject snapshot = snapshot();
        try {
            IO.submit(() -> write(path(), snapshot)).get(3, TimeUnit.SECONDS);
        } catch (Exception e) {
            LumenClient.LOGGER.warn("Could not save lumen.json", e);
        }
    }

    private static JsonObject snapshot() {
        JsonObject root = new JsonObject();
        root.addProperty("version", 2);
        root.add("modules", snapshotModules());
        root.add("gui", GuiState.toJson());
        return root;
    }

    // ---- profiles -----------------------------------------------------------------------------

    public static boolean validProfileName(String name) {
        return name != null && name.matches("[A-Za-z0-9_-]{1,24}");
    }

    public static List<String> listProfiles() {
        List<String> names = new ArrayList<>();
        Path dir = profilesDir();
        if (!Files.isDirectory(dir)) return names;
        try (Stream<Path> files = Files.list(dir)) {
            files.map(p -> p.getFileName().toString())
                    .filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5))
                    .forEach(names::add);
        } catch (IOException e) {
            LumenClient.LOGGER.warn("Could not list profiles", e);
        }
        Collections.sort(names, String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    /** Saves the current module states and settings under a name. */
    public static boolean saveProfile(String name) {
        if (!validProfileName(name)) return false;
        JsonObject root = new JsonObject();
        root.addProperty("version", 2);
        root.add("modules", snapshotModules());
        try {
            Files.createDirectories(profilesDir());
        } catch (IOException e) {
            LumenClient.LOGGER.warn("Could not create the profiles folder", e);
            return false;
        }
        return write(profilesDir().resolve(name + ".json"), root);
    }

    /** Applies a saved profile to the running game. Call on the main thread. */
    public static boolean loadProfile(String name, ModuleManager manager) {
        if (!validProfileName(name)) return false;
        Path file = profilesDir().resolve(name + ".json");
        if (!Files.exists(file)) return false;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (!root.has("modules")) return false;
            applyModules(root.getAsJsonObject("modules"), manager);
            return true;
        } catch (IOException | RuntimeException e) {
            LumenClient.LOGGER.warn("Could not load profile {}", name, e);
            return false;
        }
    }

    public static boolean deleteProfile(String name) {
        if (!validProfileName(name)) return false;
        try {
            return Files.deleteIfExists(profilesDir().resolve(name + ".json"));
        } catch (IOException e) {
            LumenClient.LOGGER.warn("Could not delete profile {}", name, e);
            return false;
        }
    }

    // ---- shared helpers -----------------------------------------------------------------------

    private static JsonObject snapshotModules() {
        JsonObject modules = new JsonObject();
        for (Module m : LumenClient.modules().all()) {
            JsonObject o = new JsonObject();
            o.addProperty("enabled", m.persistsEnabled() && m.isEnabled());
            JsonObject values = new JsonObject();
            for (Setting s : m.settings()) {
                values.add(s.name, s.toJson());
            }
            o.add("settings", values);
            modules.add(m.name, o);
        }
        return modules;
    }

    private static void applyModules(JsonObject modules, ModuleManager manager) {
        for (Module m : manager.all()) {
            if (!modules.has(m.name)) continue;
            try {
                JsonObject o = modules.getAsJsonObject(m.name);
                if (o.has("settings")) {
                    JsonObject values = o.getAsJsonObject("settings");
                    for (Setting s : m.settings()) {
                        if (!values.has(s.name)) continue;
                        try {
                            s.fromJson(values.get(s.name));
                        } catch (RuntimeException e) {
                            LumenClient.LOGGER.warn("Ignoring invalid value for {}/{}", m.name, s.name);
                        }
                    }
                }
                if (m.persistsEnabled() && o.has("enabled")) {
                    m.setEnabled(o.get("enabled").getAsBoolean());
                }
            } catch (RuntimeException e) {
                LumenClient.LOGGER.warn("Ignoring invalid config section for {}", m.name);
            }
        }
    }

    private static boolean write(Path file, JsonObject root) {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Files.writeString(tmp, GSON.toJson(root), StandardCharsets.UTF_8);
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException e) {
            LumenClient.LOGGER.warn("Could not write {}", file.getFileName(), e);
            return false;
        }
    }
}
