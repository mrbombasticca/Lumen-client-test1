package dev.lumen.gui;

import dev.lumen.config.ConfigStore;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.module.ModuleManager;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ChipSetting;
import dev.lumen.setting.ColorSetting;
import dev.lumen.setting.GridSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import dev.lumen.setting.Setting;
import dev.lumen.util.Friends;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import org.joml.Matrix3x2fStack;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Floating-panel GUI with a tab bar along the bottom:
 * Modules (draggable panels + live search), Client, HUD, Friends, Theme and Config.
 *
 * On the Modules tab, left-click toggles a module, right-click expands its settings and key bind,
 * right-click a panel header collapses the panel. The Client / HUD / Theme tabs show ordinary
 * settings (see GuiSettings), so everything about the look of the client is adjustable.
 *
 * Layout and hit-testing share one code path: while drawing, every clickable area is recorded in a
 * reusable list and clicks are resolved against it. Nothing runs unless the GUI is open.
 */
public final class ClickGuiScreen extends Screen {
    private static final int HEADER_H = 20;
    private static final int PAD = 6;
    private static final int PANEL_GAP = 6;

    private static final int H_BIND = 16;
    private static final int H_BOOL = 16;
    private static final int H_MODE = 16;
    private static final int H_NUM = 24;
    private static final int CELL = 16;
    private static final int CELL_GAP = 2;
    private static final int GRID = CELL * 3 + CELL_GAP * 2;
    private static final int H_GRID = 14 + GRID + 4;

    private static final int K_PANEL = 0;
    private static final int K_HEADER = 1;
    private static final int K_MODULE = 2;
    private static final int K_BIND = 3;
    private static final int K_BOOL = 4;
    private static final int K_SLIDER = 5;
    private static final int K_MODE = 6;
    private static final int K_CELL = 7;
    private static final int K_TAB = 8;
    private static final int K_ACTION = 9;
    private static final int K_SWATCH = 10;
    private static final int K_HUD = 11;
    private static final int K_CHIP = 12;
    private static final int COLOR_BASE = 40;

    private enum Tab {
        MODULES("Modules"), CLIENT("Client"), HUD("HUD"), BACKGROUND("Background"), THEME("Theme"), CONFIG("Config");

        final String label;

        Tab(String label) {
            this.label = label;
        }
    }

    private static final class Hit {
        int x, y, w, h, kind, index;
        Object target;

        boolean contains(double mx, double my) {
            return mx >= x && mx < x + w && my >= y && my < y + h;
        }
    }

    private static final class ModAnim {
        final Anim hover = new Anim(0f);
        final Anim enabled;
        final Anim expand = new Anim(0f);
        boolean open;

        ModAnim(boolean on) {
            enabled = new Anim(on ? 1f : 0f);
        }
    }

    private final ModuleManager manager;
    private final Map<Category, List<Module>> byCategory = new EnumMap<>(Category.class);
    private final Map<Module, ModAnim> modAnims = new HashMap<>();
    private final Map<Setting, Anim> anims = new HashMap<>();
    private final Map<GridSetting, Anim[]> cellAnims = new HashMap<>();
    private final Map<Module, String> bindLabels = new HashMap<>();
    private final List<Category> order = new ArrayList<>(List.of(Category.values()));
    private final List<Module> visible = new ArrayList<>();
    private final ArrayList<Hit> hits = new ArrayList<>(128);
    private int hitCount;

    private final Anim open = new Anim(0f);
    private float fade;
    private int yOff;
    private boolean closing;
    private long lastNs = System.nanoTime();

    private Tab tab = Tab.MODULES;
    private String search = "";
    private String searchLower = "";
    private String friendInput = "";
    private String profileInput = "";
    private List<String> profiles = new ArrayList<>();
    private String status = "";
    private long statusUntil;
    private String hoverText;

    private Module binding;
    private Category dragCategory;
    private int dragDx, dragDy;
    private HudElement dragHud;
    private double hudDx, hudDy;
    private NumberSetting dragSlider;
    private int sliderX0, sliderX1;

    public ClickGuiScreen(ModuleManager manager) {
        super(Text.literal("Lumen"));
        this.manager = manager;
        for (Module m : manager.all()) {
            byCategory.computeIfAbsent(m.category, k -> new ArrayList<>()).add(m);
            modAnims.put(m, new ModAnim(m.isEnabled()));
        }
        profiles = ConfigStore.listProfiles();
    }

    // ---- screen plumbing ----------------------------------------------------------------------

    @Override
    protected void init() {
        placePanels();
    }

    @Override
    public boolean shouldPause() {
        return false; // keep the world running while the GUI is open
    }

    /** ESC and Right Shift fade the GUI out instead of closing abruptly. */
    @Override
    public void close() {
        closing = true;
        dragCategory = null;
        dragSlider = null;
    }

    @Override
    public void removed() {
        Hud.editing = false;
        ConfigStore.saveAsync();
    }

    // ---- sizes from the Theme tab -------------------------------------------------------------

    private static int pw() {
        return GuiSettings.PANEL_WIDTH.intValue();
    }

    private static int rowH() {
        return GuiSettings.ROW_HEIGHT.intValue();
    }

    private static int radius() {
        return GuiSettings.CORNER_RADIUS.intValue();
    }

    /** Gives every panel a position the first time (or after a layout reset) and keeps them on screen. */
    private void placePanels() {
        int count = 0;
        for (Category c : Category.values()) {
            if (!byCategory.getOrDefault(c, List.of()).isEmpty()) count++;
        }
        int total = count * pw() + Math.max(0, count - 1) * PANEL_GAP;
        int x = Math.max(4, (width - total) / 2);
        for (Category c : Category.values()) {
            if (byCategory.getOrDefault(c, List.of()).isEmpty()) continue;
            GuiState.Pos p = GuiState.pos(c);
            if (!p.placed) {
                p.x = x;
                p.y = 34;
                p.placed = true;
            }
            x += pw() + PANEL_GAP;
            p.x = Math.max(0, Math.min(p.x, Math.max(0, width - pw())));
            p.y = Math.max(0, Math.min(p.y, Math.max(0, height - HEADER_H - 8)));
        }
    }

    // ---- helpers ------------------------------------------------------------------------------

    private int col(int argb) {
        return Draw.alpha(argb, fade);
    }

    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void hit(int x, int y, int w, int h, int kind, Object target, int index) {
        Hit hh;
        if (hitCount < hits.size()) {
            hh = hits.get(hitCount);
        } else {
            hh = new Hit();
            hits.add(hh);
        }
        hitCount++;
        hh.x = x;
        hh.y = y;
        hh.w = w;
        hh.h = h;
        hh.kind = kind;
        hh.target = target;
        hh.index = index;
    }

    private Anim anim(Setting s, float initial) {
        return anims.computeIfAbsent(s, k -> new Anim(initial));
    }

    private boolean matches(Module m) {
        return searchLower.isEmpty() || m.name.toLowerCase(Locale.ROOT).contains(searchLower);
    }

    private final Map<ChipSetting, String> chipQueries = new HashMap<>();
    private ChipSetting focusedChip;

    private String chipQuery(ChipSetting chips) {
        return chipQueries.getOrDefault(chips, "");
    }

    private boolean chipMatches(ChipSetting chips, int j) {
        String q = chipQuery(chips);
        return q.isEmpty() || chips.label(j).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT));
    }

    private int visibleChips(ChipSetting chips) {
        int n = 0;
        for (int j = 0; j < chips.size(); j++) {
            if (chipMatches(chips, j)) n++;
        }
        return n;
    }

    private int rowHeight(Setting s) {
        if (s instanceof ChipSetting chips) {
            return 14 + (chips.size() > 8 ? 14 : 0) + ((visibleChips(chips) + 1) / 2) * 15 + 3;
        }
        if (s instanceof ColorSetting cs) return COLOR_BASE + (cs.isCustom() ? rowsHeight(cs.customSliders()) : 0);
        if (s instanceof NumberSetting) return H_NUM;
        if (s instanceof GridSetting) return H_GRID;
        if (s instanceof BoolSetting) return H_BOOL;
        return H_MODE;
    }

    private int rowsHeight(List<Setting> list) {
        int h = 0;
        for (int i = 0; i < list.size(); i++) {
            h += rowHeight(list.get(i));
        }
        return h;
    }

    private int settingsHeight(Module m) {
        return H_BIND + rowsHeight(m.settings()) + 3;
    }

    private String bindLabel(Module m) {
        return bindLabels.computeIfAbsent(m,
                k -> k.bind.isUnbound() ? "None" : k.bind.getBoundKeyLocalizedText().getString());
    }

    private void setStatus(String message) {
        status = message;
        statusUntil = System.currentTimeMillis() + 4000L;
    }

    // ---- rendering ----------------------------------------------------------------------------

    @Override
    public void render(DrawContext ctx, int mx, int my, float tickDelta) {
        long now = System.nanoTime();
        float dt = Math.min((now - lastNs) / 1_000_000_000f, 0.1f) * GuiSettings.ANIM_SPEED.floatValue();
        lastNs = now;
        Theme.tick();

        boolean animate = GuiSettings.ANIMATE_OPEN.get();
        float target = closing ? 0f : 1f;
        if (animate) {
            open.to(target, dt, 16f);
        } else {
            open.v = target;
        }
        if (closing && open.v <= 0.01f) {
            client.setScreen(null);
            return;
        }
        fade = open.v;
        yOff = animate ? (int) ((1f - open.v) * 10f) : 0;
        hitCount = 0;
        hoverText = null;
        Hud.editing = tab == Tab.HUD && !closing;

        ctx.fill(0, 0, width, height, col(Theme.scrim()));
        Backdrop.render(ctx, width, height, GuiSettings.BACKDROP.index(), fade * GuiSettings.BACKDROP_OPACITY.floatValue() / 100f);

        switch (tab) {
            case MODULES -> {
                renderSearch(ctx);
                renderModulePanels(ctx, mx, my, dt);
            }
            case CLIENT -> {
                int gw = Math.max(pw(), 124);
                int x0 = Math.max(4, (width - (gw + PANEL_GAP + 180)) / 2);
                renderPage(ctx, GuiSettings.CLIENT, mx, my, dt, x0);
                renderFriends(ctx, mx, my, x0 + gw + PANEL_GAP);
            }
            case HUD -> {
                renderHudEditor(ctx, mx, my);
                renderPage(ctx, GuiSettings.HUD, mx, my, dt);
                String hint = "Drag elements to move them. Right-click an element to reset it.";
                Draw.small(ctx, hint, (width - Draw.smallWidth(hint)) / 2, height - 64, col(Theme.TEXT_DIM));
                int bw = 120;
                button(ctx, (width - bw) / 2, height - 54, bw, 16, "Reset HUD layout", mx, my, false, Hud::resetPositions);
            }
            case THEME -> {
                renderPage(ctx, GuiSettings.THEME, mx, my, dt);
                renderPresets(ctx, mx, my);
            }
            case BACKGROUND -> {
                renderPage(ctx, GuiSettings.BACKGROUND, mx, my, dt);
                String note = "Pick an animated backdrop. It only draws while this GUI is open.";
                Draw.small(ctx, note, (width - Draw.smallWidth(note)) / 2, height - 54, col(Theme.TEXT_DIM));
            }
            case CONFIG -> renderConfig(ctx, mx, my);
        }
        renderTabs(ctx, mx, my);
        renderTooltip(ctx, mx, my);
    }

    /** Panel background, header and (optionally) the accent line under the header. */
    private void drawFrame(DrawContext c, int x, int y, int w, int totalH) {
        int r = radius();
        Draw.rrect(c, x, y, w, totalH, r, col(Theme.panel()));
        Draw.rrect(c, x, y, w, HEADER_H, r, col(Theme.header()));
        if (r > 0) c.fill(x, y + HEADER_H - r - 1, x + w, y + HEADER_H, col(Theme.header()));
        if (GuiSettings.HEADER_LINE.get()) c.fill(x, y + HEADER_H - 1, x + w, y + HEADER_H, col(Theme.accent()));
    }

    private void button(DrawContext c, int x, int y, int w, int h, String label, int mx, int my,
                        boolean primary, Runnable action) {
        boolean hov = in(mx, my, x, y, w, h);
        int bg = primary ? Draw.mix(Theme.accent(), 0xFFFFFFFF, hov ? 0.18f : 0f)
                : (hov ? Theme.BUTTON_HOVER : Theme.BUTTON);
        Draw.rrect(c, x, y, w, h, 3, col(bg));
        Draw.text(c, label, x + (w - Draw.width(label)) / 2, y + (h - 8) / 2, col(Theme.TEXT));
        hit(x, y, w, h, K_ACTION, action, 0);
    }

    private void inputBox(DrawContext c, int x, int y, int w, int h, String text, String placeholder) {
        Draw.rrect(c, x, y, w, h, 3, col(Theme.INSET));
        int ty = y + (h - 8) / 2;
        if (text.isEmpty()) {
            Draw.text(c, placeholder, x + 5, ty, col(Theme.TEXT_FAINT));
        } else {
            Draw.text(c, text, x + 5, ty, col(Theme.TEXT));
            if ((System.currentTimeMillis() / 500) % 2 == 0) {
                Draw.text(c, "_", x + 5 + Draw.width(text), ty, col(Theme.accent()));
            }
        }
    }

    private void renderSearch(DrawContext c) {
        int w = 140;
        int h = 16;
        int x = width - w - 8;
        int y = 8 + yOff;
        Draw.rrect(c, x, y, w, h, 4, col(Theme.panel()));
        inputBox(c, x + 1, y + 1, w - 2, h - 2, search, "Search modules...");
    }

    // ---- Modules tab --------------------------------------------------------------------------

    private void renderModulePanels(DrawContext c, int mx, int my, float dt) {
        int accent = Theme.accent();
        int w = pw();
        int style = GuiSettings.ENABLED_STYLE.index(); // 0 fill, 1 bar, 2 text
        int rowH = rowH();
        int rr = Math.min(radius(), 5);

        for (int oi = 0; oi < order.size(); oi++) {
            Category cat = order.get(oi);
            List<Module> all = byCategory.get(cat);
            if (all == null) continue;
            visible.clear();
            for (int i = 0; i < all.size(); i++) {
                if (matches(all.get(i))) visible.add(all.get(i));
            }
            if (visible.isEmpty()) continue;

            GuiState.Pos pos = GuiState.pos(cat);
            int x = pos.x;
            int y = pos.y + yOff;

            int bodyH = 0;
            if (!pos.collapsed) {
                for (int i = 0; i < visible.size(); i++) {
                    Module m = visible.get(i);
                    bodyH += rowH + (int) (settingsHeight(m) * modAnims.get(m).expand.v);
                }
                bodyH += 4;
            }
            int totalH = HEADER_H + bodyH;

            drawFrame(c, x, y, w, totalH);
            hit(x, y, w, totalH, K_PANEL, cat, 0);
            hit(x, y, w, HEADER_H, K_HEADER, cat, 0);

            Icons.category(c, cat, x + PAD, y + 6, col(Theme.accent()));
            Draw.bold(c, cat.label, x + PAD + 11, y + 6, col(Theme.TEXT));
            int rightEdge = x + w - PAD - 2;
            Draw.triangle(c, rightEdge - 3, y + 10, 3, !pos.collapsed, col(Theme.TEXT_DIM));
            if (GuiSettings.COUNT_CHIP.get()) {
                int enabledCount = 0;
                for (int i = 0; i < all.size(); i++) {
                    if (all.get(i).isEnabled()) enabledCount++;
                }
                if (enabledCount > 0) {
                    String n = Integer.toString(enabledCount);
                    int cw = Draw.smallWidth(n) + 8;
                    int cx = rightEdge - 12 - cw;
                    Draw.rrect(c, cx, y + 5, cw, 10, 4, col(accent));
                    Draw.small(c, n, cx + 4, y + 7, col(0xFFFFFFFF));
                }
            }

            if (pos.collapsed) continue;

            int ry = y + HEADER_H + 2;
            for (int i = 0; i < visible.size(); i++) {
                Module m = visible.get(i);
                ModAnim ma = modAnims.get(m);
                int rx = x + 3;
                int rw = w - 6;
                int rh = rowH - 1;
                boolean hov = in(mx, my, rx, ry, rw, rowH);
                ma.hover.to(hov ? 1f : 0f, dt, 18f);
                ma.enabled.to(m.isEnabled() ? 1f : 0f, dt, 14f);
                ma.expand.to(ma.open ? 1f : 0f, dt, 14f);
                float en = ma.enabled.v;
                int rowAccent = Theme.accentAt(visible.size() <= 1 ? 0f : i / (float) (visible.size() - 1));

                if (ma.hover.v > 0.01f) {
                    Draw.rrect(c, rx, ry, rw, rh, rr, col(Draw.alpha(Theme.ROW_HOVER, ma.hover.v)));
                }
                if (en > 0.01f) {
                    if (style == 0) {
                        Draw.rrect(c, rx, ry, rw, rh, rr, col(Draw.alpha(rowAccent, 0.96f * en)));
                    } else if (style == 1) {
                        Draw.rrect(c, rx, ry, rw, rh, rr, col(Draw.alpha(rowAccent, 0.18f * en)));
                        c.fill(rx, ry + 2, rx + 2, ry + rh - 2, col(Draw.alpha(rowAccent, en)));
                    }
                }
                int base = Draw.mix(Theme.TEXT_DIM, Theme.TEXT, ma.hover.v);
                int nameColor = style == 0 ? Draw.mix(base, 0xFFFFFFFF, en) : Draw.mix(base, rowAccent, en);
                Draw.text(c, m.name, rx + 6, ry + (rh - 8) / 2, col(nameColor));

                if (GuiSettings.SHOW_BINDS.get() && !m.bind.isUnbound()) {
                    String b = bindLabel(m);
                    int bc = style == 0 && en > 0.5f ? 0xCCFFFFFF : Theme.TEXT_FAINT;
                    Draw.small(c, b, rx + rw - 5 - Draw.smallWidth(b), ry + (rh - 6) / 2, col(bc));
                }

                hit(rx, ry, rw, rowH, K_MODULE, m, 0);
                if (hov) hoverText = m.description + "  (Right-click: settings)";
                ry += rowH;

                float et = ma.expand.v;
                if (et > 0.001f) {
                    int full = settingsHeight(m);
                    int h = (int) (full * et);
                    c.enableScissor(x, ry, x + w, ry + h);
                    Draw.rrect(c, x + 3, ry, w - 6, full, Math.min(rr, 3), col(Theme.INSET));
                    renderModuleSettings(c, m, x, ry, w, mx, my, dt, et >= 0.999f);
                    c.disableScissor();
                    ry += h;
                }
            }
        }
    }

    private void renderModuleSettings(DrawContext c, Module m, int x, int y, int w, int mx, int my, float dt,
                                      boolean interactive) {
        int accent = Theme.accent();
        int ix = x + PAD;
        boolean capturing = binding == m;
        String label = capturing ? "Press a key..." : bindLabel(m);
        Draw.small(c, "Bind", ix, y + 5, col(Theme.TEXT_DIM));
        int pillW = Draw.smallWidth(label) + 10;
        Draw.rrect(c, x + w - PAD - pillW, y + 3, pillW, 11, 3, col(Theme.BUTTON));
        Draw.small(c, label, x + w - PAD - pillW + 5, y + 5, col(capturing ? accent : Theme.TEXT));
        if (interactive) {
            hit(x + 2, y, w - 4, H_BIND, K_BIND, m, 0);
            if (in(mx, my, x + 2, y, w - 4, H_BIND)) {
                hoverText = "Click, then press a key to bind it. Right-click clears the bind.";
            }
        }
        renderRows(c, m.settings(), x, y + H_BIND, w, mx, my, dt, interactive);
    }

    /** Draws a list of settings top to bottom and returns the height used. Shared by modules and the settings tabs. */
    private int renderRows(DrawContext c, List<Setting> list, int x, int y, int w, int mx, int my, float dt,
                           boolean interactive) {
        int accent = Theme.accent();
        int ix = x + PAD;
        int iw = w - PAD * 2;
        int sy = y;

        for (int i = 0; i < list.size(); i++) {
            Setting s = list.get(i);
            int rh = rowHeight(s);
            if (interactive && in(mx, my, x + 2, sy, w - 4, rh)) hoverText = s.description;

            switch (s) {
                case BoolSetting b -> {
                    Anim an = anim(b, b.get() ? 1f : 0f);
                    an.to(b.get() ? 1f : 0f, dt, 16f);
                    Draw.small(c, b.name, ix, sy + 5, col(Theme.TEXT));
                    drawSwitch(c, x + w - PAD - 16, sy + 4, 16, 8, an.v);
                    if (interactive) hit(x + 2, sy, w - 4, rh, K_BOOL, b, 0);
                }
                case NumberSetting n -> {
                    Anim an = anim(n, (float) n.fraction());
                    an.to((float) n.fraction(), dt, 22f);
                    String value = n.display();
                    Draw.small(c, n.name, ix, sy + 3, col(Theme.TEXT));
                    Draw.small(c, value, ix + iw - Draw.smallWidth(value), sy + 3, col(accent));
                    int ty = sy + 15;
                    Draw.rrect(c, ix, ty, iw, 3, 2, col(Theme.TOGGLE_OFF));
                    int fill = (int) (iw * an.v);
                    if (fill > 0) Draw.rrect(c, ix, ty, Math.max(fill, 3), 3, 2, col(accent));
                    Draw.rrect(c, ix + fill - 2, ty - 3, 5, 9, 2, col(Theme.KNOB));
                    if (interactive) hit(ix - 3, sy + 10, iw + 6, 12, K_SLIDER, n, 0);
                }
                case ModeSetting md -> {
                    Draw.small(c, md.name, ix, sy + 5, col(Theme.TEXT));
                    String shown = "< " + md.get() + " >";
                    int pw = Draw.smallWidth(shown) + 10;
                    Draw.rrect(c, x + w - PAD - pw, sy + 3, pw, 11, 3, col(Theme.BUTTON));
                    Draw.small(c, shown, x + w - PAD - pw + 5, sy + 5, col(accent));
                    if (interactive) hit(x + 2, sy, w - 4, rh, K_MODE, md, 0);
                }
                case ChipSetting chips -> {
                    Draw.small(c, chips.name, ix, sy + 3, col(Theme.TEXT));
                    int noneW = Draw.smallWidth("None") + 8;
                    int allW = Draw.smallWidth("All") + 8;
                    int noneX = ix + iw - noneW;
                    int allX = noneX - 3 - allW;
                    miniButton(c, allX, sy + 1, allW, 11, "All", mx, my, interactive, () -> chips.setAll(true));
                    miniButton(c, noneX, sy + 1, noneW, 11, "None", mx, my, interactive, () -> chips.setAll(false));
                    int top = sy + 14;
                    if (chips.size() > 8) {
                        boolean focused = focusedChip == chips;
                        String q = chipQuery(chips);
                        Draw.rrect(c, ix, top, iw, 12, 3, col(focused ? Theme.BUTTON_HOVER : Theme.INSET));
                        if (q.isEmpty() && !focused) {
                            Draw.small(c, "Search...", ix + 5, top + 3, col(Theme.TEXT_FAINT));
                        } else {
                            String caret = focused && (System.currentTimeMillis() / 500) % 2 == 0 ? "_" : "";
                            Draw.small(c, q + caret, ix + 5, top + 3, col(Theme.TEXT));
                        }
                        if (interactive) hit(ix, top, iw, 12, K_ACTION, (Runnable) () -> focusedChip = chips, 0);
                        top += 14;
                    }
                    int gap = 2;
                    int cw = (iw - gap) / 2;
                    int slot = 0;
                    for (int j = 0; j < chips.size(); j++) {
                        if (!chipMatches(chips, j)) continue;
                        int cx = ix + (slot % 2) * (cw + gap);
                        int cy = top + (slot / 2) * 15;
                        slot++;
                        boolean on = chips.on(j);
                        boolean hov = interactive && in(mx, my, cx, cy, cw, 13);
                        int bg = on ? Draw.alpha(chips.color(j), 0.30f) : (hov ? Theme.BUTTON_HOVER : Theme.BUTTON);
                        Draw.rrect(c, cx, cy, cw, 13, 3, col(bg));
                        Icons.chip(c, chips.label(j), cx + 3, cy + 3, col(on ? chips.color(j) : Draw.alpha(chips.color(j), 0.40f)));
                        Draw.small(c, chips.label(j), cx + 13, cy + 3, col(on ? Theme.TEXT : Theme.TEXT_FAINT));
                        if (interactive) {
                            hit(cx, cy, cw, 13, K_CHIP, chips, j);
                            if (hov) hoverText = chips.label(j);
                        }
                    }
                }
                case ColorSetting cs -> {
                    Draw.small(c, cs.name, ix, sy + 3, col(Theme.TEXT));
                    Draw.rrect(c, ix + iw - 14, sy + 3, 14, 7, 2, col(Theme.resolve(cs, 0f)));
                    int cols = 9;
                    int gap = 2;
                    int sz = Math.max(6, (iw - gap * (cols - 1)) / cols);
                    int gy = sy + 14;
                    for (int j = 0; j < ColorSetting.COUNT; j++) {
                        int cx = ix + (j % cols) * (sz + gap);
                        int cy = gy + (j / cols) * (sz + gap);
                        int swatch = j < ColorSetting.PALETTE.length ? ColorSetting.PALETTE[j]
                                : (j == ColorSetting.RAINBOW ? Theme.rainbow(0f) : cs.customColor());
                        if (cs.index() == j) Draw.rrect(c, cx - 1, cy - 1, sz + 2, sz + 2, 3, col(0xFFFFFFFF));
                        Draw.rrect(c, cx, cy, sz, sz, 2, col(swatch));
                        if (interactive) {
                            hit(cx, cy, sz, sz, K_SWATCH, cs, j);
                            if (in(mx, my, cx, cy, sz, sz)) hoverText = ColorSetting.NAMES[j];
                        }
                    }
                    if (cs.isCustom()) {
                        renderRows(c, cs.customSliders(), x, sy + COLOR_BASE, w, mx, my, dt, interactive);
                    }
                }
                case GridSetting g -> {
                    Anim[] cells = cellAnims.computeIfAbsent(g, k -> {
                        Anim[] arr = new Anim[GridSetting.SIZE];
                        for (int j = 0; j < arr.length; j++) arr[j] = new Anim(g.get(j) ? 1f : 0f);
                        return arr;
                    });
                    String count = g.enabledCount() + "/" + GridSetting.SIZE;
                    Draw.small(c, g.name, ix, sy + 3, col(Theme.TEXT));
                    Draw.small(c, count, ix + iw - Draw.smallWidth(count), sy + 3, col(accent));
                    int gx = x + (w - GRID) / 2;
                    int gy = sy + 14;
                    for (int j = 0; j < GridSetting.SIZE; j++) {
                        int cx = gx + (j % 3) * (CELL + CELL_GAP);
                        int cy = gy + (j / 3) * (CELL + CELL_GAP);
                        cells[j].to(g.get(j) ? 1f : 0f, dt, 18f);
                        float t = cells[j].v;
                        boolean hov = interactive && in(mx, my, cx, cy, CELL, CELL);
                        int border = Draw.mix(Theme.TOGGLE_OFF, accent, t);
                        int fillC = Draw.mix(Theme.BUTTON, Draw.mix(accent, 0xFF000000, 0.45f), t);
                        if (hov) fillC = Draw.mix(fillC, 0xFFFFFFFF, 0.08f);
                        Draw.rrect(c, cx, cy, CELL, CELL, 3, col(border));
                        Draw.rrect(c, cx + 1, cy + 1, CELL - 2, CELL - 2, 3, col(fillC));
                        String num = Integer.toString(j + 1);
                        Draw.small(c, num, cx + (CELL - Draw.smallWidth(num)) / 2, cy + 5,
                                col(Draw.mix(Theme.TEXT_FAINT, Theme.TEXT, t)));
                        if (interactive) hit(cx, cy, CELL, CELL, K_CELL, g, j);
                    }
                }
                default -> { }
            }
            sy += rh;
        }
        return sy - y;
    }

    private void miniButton(DrawContext c, int x, int y, int w, int h, String label, int mx, int my,
                            boolean interactive, Runnable action) {
        boolean hov = interactive && in(mx, my, x, y, w, h);
        Draw.rrect(c, x, y, w, h, 3, col(hov ? Theme.BUTTON_HOVER : Theme.BUTTON));
        Draw.small(c, label, x + (w - Draw.smallWidth(label)) / 2, y + 2, col(Theme.TEXT));
        if (interactive) hit(x, y, w, h, K_ACTION, action, 0);
    }

    private void drawSwitch(DrawContext c, int x, int y, int w, int h, float t) {
        Draw.rrect(c, x, y, w, h, h / 2, col(Draw.mix(Theme.TOGGLE_OFF, Theme.accent(), t)));
        int k = h - 4;
        int kx = x + 2 + (int) (t * (w - k - 4));
        Draw.rrect(c, kx, y + 2, k, k, k / 2, col(Theme.KNOB));
    }

    // ---- Client / HUD / Theme tabs ------------------------------------------------------------

    private void renderPage(DrawContext c, List<GuiSettings.Section> sections, int mx, int my, float dt) {
        renderPage(c, sections, mx, my, dt, -1);
    }

    private void renderPage(DrawContext c, List<GuiSettings.Section> sections, int mx, int my, float dt, int startX) {
        int w = Math.max(pw(), 124);
        int total = sections.size() * w + (sections.size() - 1) * PANEL_GAP;
        int x = startX >= 0 ? startX : Math.max(4, (width - total) / 2);
        int y = 36 + yOff;
        for (int i = 0; i < sections.size(); i++) {
            GuiSettings.Section sec = sections.get(i);
            int h = HEADER_H + rowsHeight(sec.settings) + 6;
            drawFrame(c, x, y, w, h);
            hit(x, y, w, h, K_PANEL, null, 0);
            Draw.bold(c, sec.title, x + PAD + 2, y + 6, col(Theme.TEXT));
            renderRows(c, sec.settings, x, y + HEADER_H + 3, w, mx, my, dt, true);
            x += w + PANEL_GAP;
        }
    }

    // ---- HUD tab: live editor -----------------------------------------------------------------

    private static float hudScale() {
        return GuiSettings.HUD_SCALE.floatValue();
    }

    private int hudW() {
        return (int) (width / hudScale());
    }

    private int hudH() {
        return (int) (height / hudScale());
    }

    /** Draws every HUD element where it really sits, so you can drag it to a new spot. */
    private void renderHudEditor(DrawContext c, int mx, int my) {
        ClientPlayerEntity player = client.player;
        float scale = hudScale();
        int sw = hudW();
        int sh = hudH();
        int accent = Theme.accent();

        Matrix3x2fStack m = c.getMatrices();
        m.pushMatrix();
        m.scale(scale, scale);
        for (HudElement e : Hud.elements()) {
            e.measure(client, player, true);
            int x = e.x(sw);
            int y = e.y(sh);
            boolean on = e.active();
            e.draw(c, x, y, fade * (on ? 1f : 0.35f));

            int rx = Math.round(x * scale) - 2;
            int ry = Math.round(y * scale) - 2;
            int rw = Math.round(e.w * scale) + 4;
            int rh = Math.round(e.h * scale) + 4;
            boolean hov = !closing && in(mx, my, rx, ry, rw, rh);
            int outline = e == dragHud ? accent : (hov ? Draw.alpha(accent, 0.85f) : 0x40FFFFFF);
            outline(c, x - 2, y - 2, e.w + 4, e.h + 4, col(outline));
            hit(rx, ry, rw, rh, K_HUD, e, 0);
            if (hov && hoverText == null) hoverText = e.name + ": drag to move, right-click to reset";
        }
        m.popMatrix();
    }

    private static void outline(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x, y, x + w, y + 1, color);
        c.fill(x, y + h - 1, x + w, y + h, color);
        c.fill(x, y, x + 1, y + h, color);
        c.fill(x + w - 1, y, x + w, y + h, color);
    }

    // ---- Theme tab: one-click looks -----------------------------------------------------------

    private static final String[] PRESET_NAMES = {"Neon", "Ocean", "Sunset", "Toxic", "Candy", "Mono"};
    private static final int[][] PRESET_COLORS = {{0, 11}, {7, 9}, {2, 12}, {4, 6}, {13, 8}, {14, 15}};

    private void renderPresets(DrawContext c, int mx, int my) {
        int bw = 58;
        int bh = 20;
        int gap = 4;
        int n = PRESET_NAMES.length;
        int total = n * bw + (n - 1) * gap;
        int x = (width - total) / 2;
        int y = height - 62;
        String title = "Quick themes";
        Draw.small(c, title, (width - Draw.smallWidth(title)) / 2, y - 10, col(Theme.TEXT_DIM));
        for (int i = 0; i < n; i++) {
            final int accentIdx = PRESET_COLORS[i][0];
            final int secondIdx = PRESET_COLORS[i][1];
            final boolean gradient = i != n - 1;
            int bx = x + i * (bw + gap);
            boolean hov = in(mx, my, bx, y, bw, bh);
            Draw.rrect(c, bx, y, bw, bh, 4, col(hov ? Theme.BUTTON_HOVER : Theme.BUTTON));
            int a = ColorSetting.PALETTE[accentIdx];
            int b = ColorSetting.PALETTE[secondIdx];
            int half = (bw - 8) / 2;
            Draw.rrect(c, bx + 4, y + bh - 6, bw - 8, 3, 1, col(gradient ? Draw.mix(a, b, 0.5f) : a));
            c.fill(bx + 4, y + bh - 6, bx + 4 + half, y + bh - 3, col(a));
            c.fill(bx + 4 + half, y + bh - 6, bx + bw - 4, y + bh - 3, col(gradient ? b : a));
            Draw.text(c, PRESET_NAMES[i], bx + (bw - Draw.width(PRESET_NAMES[i])) / 2, y + 3, col(Theme.TEXT));
            hit(bx, y, bw, bh, K_ACTION, (Runnable) () -> {
                GuiSettings.ACCENT.set(accentIdx);
                GuiSettings.SECONDARY.set(secondIdx);
                GuiSettings.GRADIENT.set(gradient);
            }, 0);
        }
    }

    // ---- Friends tab --------------------------------------------------------------------------

    private void renderFriends(DrawContext c, int mx, int my, int x) {
        List<String> names = Friends.names();
        int w = 180;
        int shown = Math.min(names.size(), 10);
        int h = HEADER_H + 6 + 16 + 4 + 16 + 6 + shown * 15 + (names.size() > shown ? 12 : 0) + 8;
        if (names.isEmpty()) h += 12;
        int y = 36 + yOff;

        drawFrame(c, x, y, w, h);
        hit(x, y, w, h, K_PANEL, null, 0);
        Draw.bold(c, "Friends (" + names.size() + ")", x + PAD + 2, y + 6, col(Theme.TEXT));

        int sy = y + HEADER_H + 6;
        int addW = 34;
        int inW = w - PAD * 2 - addW - 4;
        inputBox(c, x + PAD, sy, inW, 16, friendInput, "Player name...");
        button(c, x + PAD + inW + 4, sy, addW, 16, "Add", mx, my, true, this::addTypedFriend);
        sy += 20;
        button(c, x + PAD, sy, w - PAD * 2, 16, "Add the player I'm aiming at", mx, my, false, this::addAimedFriend);
        sy += 22;

        if (names.isEmpty()) {
            Draw.small(c, "No friends yet. Auto Clicker never attacks friends.", x + PAD, sy, col(Theme.TEXT_FAINT));
        }
        for (int i = 0; i < shown; i++) {
            final String name = names.get(i);
            boolean hov = in(mx, my, x + 3, sy, w - 6, 14);
            if (hov) Draw.rrect(c, x + 3, sy, w - 6, 14, 3, col(Theme.ROW_HOVER));
            Draw.text(c, name, x + PAD + 2, sy + 3, col(Theme.TEXT));
            int bx = x + w - PAD - 12;
            boolean xh = in(mx, my, bx, sy + 1, 12, 12);
            Draw.rrect(c, bx, sy + 1, 12, 12, 3, col(xh ? 0xFFB23A4A : Theme.BUTTON));
            Draw.text(c, "x", bx + 4, sy + 3, col(Theme.TEXT));
            hit(bx, sy + 1, 12, 12, K_ACTION, (Runnable) () -> {
                Friends.remove(name);
                setStatus("Removed " + name);
            }, 0);
            sy += 15;
        }
        if (names.size() > shown) {
            Draw.small(c, "+" + (names.size() - shown) + " more", x + PAD + 2, sy + 2, col(Theme.TEXT_FAINT));
        }
        renderStatus(c, x + PAD, y + h + 4);
    }

    private void addTypedFriend() {
        String name = friendInput.trim();
        if (name.isEmpty()) return;
        setStatus(Friends.add(name) ? "Added " + name : name + " is already a friend");
        friendInput = "";
    }

    private void addAimedFriend() {
        HitResult target = client.crosshairTarget;
        if (target instanceof EntityHitResult hit && hit.getEntity() instanceof PlayerEntity other) {
            String name = other.getName().getString();
            setStatus(Friends.add(name) ? "Added " + name : name + " is already a friend");
        } else {
            setStatus("You are not aiming at a player");
        }
    }

    // ---- Config tab ---------------------------------------------------------------------------

    private void renderConfig(DrawContext c, int mx, int my) {
        int w = 200;
        int shown = Math.min(profiles.size(), 8);
        int h = HEADER_H + 6 + 16 + 8 + shown * 16 + (profiles.isEmpty() ? 12 : 0) + (profiles.size() > shown ? 12 : 0) + 8;
        int x = (width - w) / 2;
        int y = 36 + yOff;

        drawFrame(c, x, y, w, h);
        hit(x, y, w, h, K_PANEL, null, 0);
        Draw.bold(c, "Profiles", x + PAD + 2, y + 6, col(Theme.TEXT));

        int sy = y + HEADER_H + 6;
        int saveW = 38;
        int inW = w - PAD * 2 - saveW - 4;
        inputBox(c, x + PAD, sy, inW, 16, profileInput, "Profile name...");
        button(c, x + PAD + inW + 4, sy, saveW, 16, "Save", mx, my, true, this::saveProfile);
        sy += 24;

        if (profiles.isEmpty()) {
            Draw.small(c, "No profiles yet. Type a name and press Save.", x + PAD, sy, col(Theme.TEXT_FAINT));
        }
        for (int i = 0; i < shown; i++) {
            final String name = profiles.get(i);
            boolean hov = in(mx, my, x + 3, sy, w - 6, 15);
            if (hov) Draw.rrect(c, x + 3, sy, w - 6, 15, 3, col(Theme.ROW_HOVER));
            Draw.text(c, name, x + PAD + 2, sy + 4, col(Theme.TEXT));
            int delW = 24;
            int loadW = 30;
            int delX = x + w - PAD - delW;
            int loadX = delX - 3 - loadW;
            button(c, loadX, sy + 1, loadW, 13, "Load", mx, my, false, () -> loadProfile(name));
            button(c, delX, sy + 1, delW, 13, "Del", mx, my, false, () -> deleteProfile(name));
            sy += 16;
        }
        if (profiles.size() > shown) {
            Draw.small(c, "+" + (profiles.size() - shown) + " more", x + PAD + 2, sy + 2, col(Theme.TEXT_FAINT));
        }
        renderStatus(c, x + PAD, y + h + 4);
        if (hoverText == null) {
            hoverText = "Profiles store module states and settings. Load applies them right away.";
        }
    }

    private void saveProfile() {
        String name = profileInput.trim();
        if (!ConfigStore.validProfileName(name)) {
            setStatus("Use letters, numbers, - or _ (max 24)");
            return;
        }
        boolean ok = ConfigStore.saveProfile(name);
        setStatus(ok ? "Saved profile " + name : "Could not save " + name);
        profiles = ConfigStore.listProfiles();
        if (ok) profileInput = "";
    }

    private void loadProfile(String name) {
        setStatus(ConfigStore.loadProfile(name, manager) ? "Loaded " + name : "Could not load " + name);
    }

    private void deleteProfile(String name) {
        setStatus(ConfigStore.deleteProfile(name) ? "Deleted " + name : "Could not delete " + name);
        profiles = ConfigStore.listProfiles();
    }

    private void renderStatus(DrawContext c, int x, int y) {
        if (System.currentTimeMillis() < statusUntil && !status.isEmpty()) {
            Draw.text(c, status, x, y, col(Theme.TEXT));
        }
    }

    // ---- bottom tabs and tooltip --------------------------------------------------------------

    private void renderTabs(DrawContext c, int mx, int my) {
        Tab[] tabs = Tab.values();
        int th = 16;
        int gap = 2;
        int[] widths = new int[tabs.length];
        int total = 0;
        for (int i = 0; i < tabs.length; i++) {
            widths[i] = Draw.width(tabs[i].label) + 18;
            total += widths[i] + (i > 0 ? gap : 0);
        }
        int x = (width - total) / 2;
        int y = height - 28 + yOff;
        Draw.rrect(c, x - 4, y - 3, total + 8, th + 6, (th + 6) / 2, col(Theme.panel()));
        for (int i = 0; i < tabs.length; i++) {
            boolean active = tabs[i] == tab;
            boolean hov = in(mx, my, x, y, widths[i], th);
            if (active) {
                Draw.rrect(c, x, y, widths[i], th, th / 2, col(Theme.accent()));
            } else if (hov) {
                Draw.rrect(c, x, y, widths[i], th, th / 2, col(Theme.ROW_HOVER));
            }
            String label = tabs[i].label;
            int tc = active ? 0xFFFFFFFF : (hov ? Theme.TEXT : Theme.TEXT_DIM);
            Draw.text(c, label, x + (widths[i] - Draw.width(label)) / 2, y + (th - 8) / 2, col(tc));
            hit(x, y, widths[i], th, K_TAB, null, i);
            x += widths[i] + gap;
        }
    }

    private void renderTooltip(DrawContext c, int mx, int my) {
        if (hoverText == null || fade < 0.9f || !GuiSettings.TOOLTIPS.get()) return;
        List<OrderedText> lines = Draw.wrap(hoverText, 170);
        int textW = Math.min(170, Draw.smallWidth(hoverText));
        int w = textW + 10;
        int h = (int) (lines.size() * 7.5f) + 8;
        int x = mx + 10;
        int y = my + 12;
        if (x + w > width - 2) x = width - w - 2;
        if (y + h > height - 2) y = my - h - 6;
        Draw.rrect(c, x, y, w, h, 3, col(0xF2161924));
        Draw.smallLines(c, lines, x + 5, y + 4, col(Theme.TEXT));
    }

    // ---- input --------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        if (closing) return true;
        double mx = click.x();
        double my = click.y();
        int button = click.button();
        focusedChip = null;
        for (int i = hitCount - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (h.contains(mx, my)) {
                handleHit(h, mx, my, button);
                return true;
            }
        }
        if (binding != null) binding = null;
        return super.mouseClicked(click, doubled);
    }

    private void handleHit(Hit h, double mx, double my, int button) {
        switch (h.kind) {
            case K_PANEL -> {
                if (h.target instanceof Category cat) bringToFront(cat);
            }
            case K_HEADER -> {
                Category cat = (Category) h.target;
                GuiState.Pos pos = GuiState.pos(cat);
                bringToFront(cat);
                if (button == 0) {
                    dragCategory = cat;
                    dragDx = (int) mx - pos.x;
                    dragDy = (int) my - (pos.y + yOff);
                } else if (button == 1) {
                    pos.collapsed = !pos.collapsed;
                    click();
                }
            }
            case K_MODULE -> {
                Module m = (Module) h.target;
                if (button == 0) {
                    m.setEnabled(!m.isEnabled());
                    click();
                } else if (button == 1) {
                    ModAnim ma = modAnims.get(m);
                    ma.open = !ma.open;
                    click();
                }
            }
            case K_BIND -> {
                Module m = (Module) h.target;
                if (button == 0) {
                    binding = binding == m ? null : m;
                    click();
                } else if (button == 1) {
                    applyBind(m, InputUtil.UNKNOWN_KEY);
                    click();
                }
            }
            case K_BOOL -> {
                if (button == 0) {
                    ((BoolSetting) h.target).toggle();
                    click();
                }
            }
            case K_SLIDER -> {
                if (button == 0) {
                    dragSlider = (NumberSetting) h.target;
                    sliderX0 = h.x + 3;
                    sliderX1 = h.x + h.w - 3;
                    updateSlider(mx);
                }
            }
            case K_MODE -> {
                if (button == 0 || button == 1) {
                    ((ModeSetting) h.target).cycle(button == 0 ? 1 : -1);
                    click();
                }
            }
            case K_CELL -> {
                if (button == 0) {
                    ((GridSetting) h.target).toggle(h.index);
                    click();
                }
            }
            case K_CHIP -> {
                if (button == 0) {
                    ((ChipSetting) h.target).toggle(h.index);
                    click();
                }
            }
            case K_SWATCH -> {
                if (button == 0) {
                    ((ColorSetting) h.target).set(h.index);
                    click();
                }
            }
            case K_HUD -> {
                HudElement e = (HudElement) h.target;
                if (button == 0) {
                    float scale = hudScale();
                    dragHud = e;
                    hudDx = mx / scale - e.x(hudW());
                    hudDy = my / scale - e.y(hudH());
                } else if (button == 1) {
                    e.reset();
                    click();
                }
            }
            case K_TAB -> {
                tab = Tab.values()[h.index];
                binding = null;
                if (tab == Tab.CONFIG) profiles = ConfigStore.listProfiles();
                click();
            }
            case K_ACTION -> {
                if (button == 0) {
                    ((Runnable) h.target).run();
                    click();
                }
            }
            default -> { }
        }
    }

    private void bringToFront(Category cat) {
        if (order.get(order.size() - 1) != cat) {
            order.remove(cat);
            order.add(cat);
        }
    }

    private void updateSlider(double mx) {
        if (dragSlider == null || sliderX1 <= sliderX0) return;
        dragSlider.setFraction((mx - sliderX0) / (double) (sliderX1 - sliderX0));
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        double mx = click.x();
        double my = click.y();
        if (click.button() == 0) {
            if (dragSlider != null) {
                updateSlider(mx);
                return true;
            }
            if (dragHud != null) {
                float scale = hudScale();
                dragHud.moveTo((int) (mx / scale - hudDx), (int) (my / scale - hudDy), hudW(), hudH());
                return true;
            }
            if (dragCategory != null) {
                GuiState.Pos pos = GuiState.pos(dragCategory);
                pos.x = Math.max(0, Math.min((int) mx - dragDx, Math.max(0, width - pw())));
                pos.y = Math.max(0, Math.min((int) my - dragDy - yOff, Math.max(0, height - HEADER_H - 8)));
                return true;
            }
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        if (dragSlider != null && dragSlider == GuiSettings.PANEL_WIDTH) placePanels(); // keep panels on screen
        if (dragHud != null) {
            dragHud.anchorNearest(hudW(), hudH());
            dragHud = null;
        }
        dragSlider = null;
        dragCategory = null;
        return super.mouseReleased(click);
    }

    // ---- keyboard: search / name fields -------------------------------------------------------

    private String activeInput() {
        if (focusedChip != null) return chipQuery(focusedChip);
        return switch (tab) {
            case MODULES -> search;
            case CLIENT -> friendInput;
            case CONFIG -> profileInput;
            default -> null;
        };
    }

    private void setActiveInput(String value) {
        if (focusedChip != null) {
            chipQueries.put(focusedChip, value);
            return;
        }
        switch (tab) {
            case MODULES -> {
                search = value;
                searchLower = value.toLowerCase(Locale.ROOT);
            }
            case CLIENT -> friendInput = value;
            case CONFIG -> profileInput = value;
            default -> { }
        }
    }

    private boolean allowedChar(char ch) {
        if (focusedChip != null) return ch >= 32 && ch != 127;
        boolean alnum = (ch >= 'a' && ch <= 'z') || (ch >= 'A' && ch <= 'Z') || (ch >= '0' && ch <= '9');
        return switch (tab) {
            case MODULES -> ch >= 32 && ch != 127;
            case CLIENT -> alnum || ch == '_';
            case CONFIG -> alnum || ch == '_' || ch == '-';
            default -> false;
        };
    }

    private int inputLimit() {
        if (focusedChip != null) return 16;
        return tab == Tab.CLIENT ? 16 : 24;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (binding != null) {
            Module m = binding;
            binding = null;
            if (key == GLFW.GLFW_KEY_ESCAPE) return true; // cancel
            if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) {
                applyBind(m, InputUtil.UNKNOWN_KEY);
            } else {
                applyBind(m, InputUtil.fromKeyCode(input));
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            close();
            return true;
        }
        String current = activeInput();
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (focusedChip != null) {
                focusedChip = null;
                return true;
            }
            if (tab == Tab.MODULES && current != null && !current.isEmpty()) {
                setActiveInput("");
            } else {
                close();
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (tab == Tab.CLIENT) addTypedFriend();
            if (tab == Tab.CONFIG) saveProfile();
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && current != null && !current.isEmpty()) {
            setActiveInput(current.substring(0, current.length() - 1));
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public boolean charTyped(CharInput input) {
        String current = activeInput();
        if (binding != null || closing || current == null) return false;
        char chr = (char) input.codepoint();
        if (allowedChar(chr) && current.length() < inputLimit()) {
            setActiveInput(current + chr);
            return true;
        }
        return false;
    }

    /** Rebinds a module's key; the change is stored with your normal key binds (options.txt). */
    private void applyBind(Module m, InputUtil.Key key) {
        m.bind.setBoundKey(key);
        KeyBinding.updateKeysByCode();
        client.options.write();
        bindLabels.remove(m);
    }

    private void click() {
        if (GuiSettings.CLICK_SOUNDS.get()) {
            // click sound removed (the sound API changed in 1.21.11)
        }
    }
}
