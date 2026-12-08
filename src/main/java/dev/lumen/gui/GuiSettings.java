package dev.lumen.gui;

import com.google.gson.JsonObject;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ColorSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.setting.Setting;

import java.util.ArrayList;
import java.util.List;

/**
 * Every customisable option of the GUI, the HUD and the client itself. They are ordinary
 * settings, so the Theme / Client / HUD tabs draw them with the same widgets as module settings
 * and they are saved with the main config.
 */
public final class GuiSettings {
    private GuiSettings() {}

    public static final class Section {
        public final String title;
        public final List<Setting> settings;

        Section(String title, List<Setting> settings) {
            this.title = title;
            this.settings = settings;
        }
    }

    // ---- Theme: colours ------------------------------------------------------------------------
    public static final ColorSetting ACCENT = new ColorSetting("Accent",
            "Main colour of the GUI and HUD. Pick a swatch, Rainbow, or Custom for your own RGB.", 0);
    public static final BoolSetting GRADIENT = new BoolSetting("Gradient",
            "Blend the accent into the secondary colour down lists, panels and the HUD.", true);
    public static final ColorSetting SECONDARY = new ColorSetting("Secondary",
            "The colour the accent fades into when Gradient is on.", 11);
    public static final NumberSetting RAINBOW_SPEED = new NumberSetting("Rainbow speed",
            "How fast Rainbow colours cycle.", 0.5, 0.1, 3.0, 0.1);

    // ---- Theme: layout -------------------------------------------------------------------------
    public static final NumberSetting PANEL_OPACITY = new NumberSetting("Panel opacity",
            "How solid the panels are, in percent.", 85, 20, 100, 1);
    public static final NumberSetting CORNER_RADIUS = new NumberSetting("Corner radius",
            "Roundness of panels and rows, in pixels.", 4, 0, 8, 1);
    public static final NumberSetting PANEL_WIDTH = new NumberSetting("Panel width",
            "Width of the module panels, in pixels.", 100, 90, 170, 2);
    public static final NumberSetting ROW_HEIGHT = new NumberSetting("Row height",
            "Height of each module row, in pixels.", 14, 12, 24, 1);
    public static final NumberSetting BG_DIM = new NumberSetting("Background dim",
            "How much the game is darkened behind the GUI, in percent.", 35, 0, 80, 5);

    // ---- Theme: effects ------------------------------------------------------------------------
    public static final ModeSetting ENABLED_STYLE = new ModeSetting("Enabled style",
            "How enabled modules look: filled row, side bar or coloured text.", 0,
            "Fill", "Bar", "Text");
    public static final BoolSetting TEXT_SHADOW = new BoolSetting("Text shadow",
            "Draw a shadow behind GUI and HUD text.", false);
    public static final BoolSetting HEADER_LINE = new BoolSetting("Header line",
            "Accent-coloured line under each panel header.", true);
    public static final BoolSetting COUNT_CHIP = new BoolSetting("Enabled count",
            "Show how many modules are on in each panel header.", true);
    public static final NumberSetting ANIM_SPEED = new NumberSetting("Animation speed",
            "Speed of GUI animations.", 1.0, 0.5, 2.5, 0.1);
    public static final BoolSetting ANIMATE_OPEN = new BoolSetting("Open animation",
            "Fade and slide the GUI in and out.", true);

    // ---- Client --------------------------------------------------------------------------------
    public static final BoolSetting CLICK_SOUNDS = new BoolSetting("Click sounds",
            "Play a click when you press GUI buttons.", true);
    public static final BoolSetting TOOLTIPS = new BoolSetting("Tooltips",
            "Show a description when you hover a module or setting.", true);
    public static final BoolSetting SHOW_BINDS = new BoolSetting("Show binds",
            "Show each module's key next to its name.", true);
    public static final BoolSetting TOGGLE_MESSAGES = new BoolSetting("Toggle messages",
            "Show a popup when a module is turned on or off.", true);

    // ---- HUD: elements -------------------------------------------------------------------------
    public static final BoolSetting WATERMARK = new BoolSetting("Watermark",
            "Show the client name.", true);
    public static final BoolSetting MODULE_LIST = new BoolSetting("Module list",
            "List the enabled modules on screen.", true);
    public static final ModeSetting LIST_SORT = new ModeSetting("List sort",
            "Order of the module list.", 0, "Length", "A-Z");
    public static final BoolSetting FPS = new BoolSetting("FPS",
            "Show your frame rate.", false);
    public static final BoolSetting PING = new BoolSetting("Ping",
            "Show your latency to the server.", false);
    public static final BoolSetting SPEED = new BoolSetting("Speed",
            "Show how fast you are moving, in blocks per second.", false);
    public static final BoolSetting COORDS = new BoolSetting("Coordinates",
            "Show your position and the direction you face.", false);
    public static final BoolSetting NETHER_COORDS = new BoolSetting("Nether coords",
            "Also show the matching Nether / Overworld coordinates.", false);
    public static final BoolSetting TOTEMS = new BoolSetting("Totem count",
            "Show how many Totems of Undying you carry.", false);
    public static final BoolSetting CLOCK = new BoolSetting("Clock",
            "Show the real time.", false);
    public static final BoolSetting RADAR = new BoolSetting("Radar panel",
            "Show the Block Radar map on screen while that module is on.", true);
    public static final BoolSetting STATS_CARD = new BoolSetting("Stats card",
            "Show the Fake Stats card while that module is on.", true);
    public static final BoolSetting TARGET_CARD = new BoolSetting("Target card",
            "Show the Target Info card while that module is on.", true);
    public static final BoolSetting STAFF_LIST = new BoolSetting("Staff list",
            "Show online staff while Staff Watch is on.", true);
    public static final BoolSetting STASH_LIST = new BoolSetting("Stash list",
            "Show found stashes while Stash Finder is on.", true);
    public static final BoolSetting CLOCK_24H = new BoolSetting("24-hour clock",
            "Use 24-hour time instead of AM/PM.", true);

    // ---- HUD: style ----------------------------------------------------------------------------
    public static final NumberSetting HUD_SCALE = new NumberSetting("HUD scale",
            "Size of the on-screen overlay.", 1.0, 0.75, 2.0, 0.05);
    public static final ModeSetting HUD_BACKGROUND = new ModeSetting("Background",
            "Backing behind HUD elements.", 0, "Dark", "Glass", "None");
    public static final BoolSetting HUD_FOLLOW_ACCENT = new BoolSetting("Follow accent",
            "Use the GUI accent colour for the HUD. Off lets you pick a separate HUD colour.", true);
    public static final ColorSetting HUD_COLOR = new ColorSetting("HUD colour",
            "HUD colour when Follow accent is off.", 7);
    public static final BoolSetting HUD_EDGE = new BoolSetting("Edge bar",
            "Coloured bar on the outer edge of each HUD element.", true);
    public static final NumberSetting HUD_ROUNDING = new NumberSetting("Rounding",
            "Corner roundness of HUD elements.", 3, 0, 6, 1);

    // ---- Background -----------------------------------------------------------------------------
    public static final ModeSetting BACKDROP = new ModeSetting("Backdrop",
            "Animated background behind the GUI.", 1, "None", "Aurora", "Stars", "Grid", "Night drive");
    public static final NumberSetting BACKDROP_OPACITY = new NumberSetting("Backdrop strength",
            "How strong the background effect is, in percent.", 80, 10, 100, 5);

    // ---- pages ---------------------------------------------------------------------------------
    public static final List<Section> THEME = List.of(
            new Section("Colors", List.of(ACCENT, GRADIENT, SECONDARY, RAINBOW_SPEED)),
            new Section("Layout", List.of(PANEL_OPACITY, CORNER_RADIUS, PANEL_WIDTH, ROW_HEIGHT)),
            new Section("Effects", List.of(ENABLED_STYLE, TEXT_SHADOW, HEADER_LINE, COUNT_CHIP, ANIM_SPEED, ANIMATE_OPEN)));
    public static final List<Section> CLIENT = List.of(
            new Section("General", List.of(CLICK_SOUNDS, TOOLTIPS, SHOW_BINDS, TOGGLE_MESSAGES)));
    public static final List<Section> HUD = List.of(
            new Section("Elements", List.of(WATERMARK, MODULE_LIST, LIST_SORT, FPS, PING, SPEED, COORDS,
                    NETHER_COORDS, TOTEMS, CLOCK, CLOCK_24H, RADAR, STATS_CARD, TARGET_CARD, STAFF_LIST, STASH_LIST)),
            new Section("Style", List.of(HUD_SCALE, HUD_BACKGROUND, HUD_FOLLOW_ACCENT, HUD_COLOR, HUD_EDGE, HUD_ROUNDING)));

    public static final List<Section> BACKGROUND = List.of(
            new Section("Backdrop", List.of(BACKDROP, BACKDROP_OPACITY, BG_DIM)));

    private static final List<Section> ALL = new ArrayList<>();

    static {
        ALL.addAll(THEME);
        ALL.addAll(CLIENT);
        ALL.addAll(HUD);
        ALL.addAll(BACKGROUND);
    }

    public static JsonObject toJson() {
        JsonObject o = new JsonObject();
        for (Section sec : ALL) {
            for (Setting s : sec.settings) {
                o.add(sec.title + "/" + s.name, s.toJson());
            }
        }
        return o;
    }

    public static void fromJson(JsonObject o) {
        for (Section sec : ALL) {
            for (Setting s : sec.settings) {
                String key = sec.title + "/" + s.name;
                if (!o.has(key)) continue;
                try {
                    s.fromJson(o.get(key));
                } catch (RuntimeException ignored) {
                    // keep the default for a damaged value
                }
            }
        }
    }
}
