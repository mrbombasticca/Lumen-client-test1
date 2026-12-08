package dev.lumen.module.impl;

import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.NumberSetting;

import java.util.Locale;

/**
 * Shows a small stats card (balance, shards, kills, deaths, playtime) on YOUR screen only, with the numbers
 * you choose. It is purely a display; nothing is sent to any server and nobody else sees it.
 */
public final class FakeStats extends Module {
    private static FakeStats instance;

    private final NumberSetting money = add(new NumberSetting("Money (millions)",
            "Balance shown. 1600 shows as 1.6B.", 1600, 0, 99990, 10));
    private final NumberSetting shards = add(new NumberSetting("Shards",
            "Shards shown. 1800 shows as 1.8K.", 1800, 0, 99900, 100));
    private final NumberSetting kills = add(new NumberSetting("Kills", "Kills shown.", 52, 0, 9999, 1));
    private final NumberSetting deaths = add(new NumberSetting("Deaths", "Deaths shown.", 172, 0, 9999, 1));
    private final NumberSetting playtime = add(new NumberSetting("Playtime (hours)", "Playtime shown.", 120, 0, 9999, 1));
    private final BoolSetting showPlaytime = add(new BoolSetting("Show playtime", "Add a playtime line to the card.", true));

    public FakeStats() {
        super("Fake Stats", "Shows a custom stats card on your screen (display only)", Category.MISC);
        instance = this;
    }

    public static FakeStats current() {
        FakeStats f = instance;
        return f != null && f.isEnabled() ? f : null;
    }

    public String moneyText() {
        double m = money.value();
        if (m >= 1000) return trim(m / 1000.0) + "B";
        return (int) m + "M";
    }

    public String shardsText() {
        double s = shards.value();
        return s >= 1000 ? trim(s / 1000.0) + "K" : Integer.toString((int) s);
    }

    public String killsText() {
        return Integer.toString(kills.intValue());
    }

    public String deathsText() {
        return Integer.toString(deaths.intValue());
    }

    public String playtimeText() {
        return playtime.intValue() + "h";
    }

    public boolean showPlaytime() {
        return showPlaytime.get();
    }

    private static String trim(double v) {
        String s = String.format(Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }
}
