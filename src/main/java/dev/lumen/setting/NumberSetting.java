package dev.lumen.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Locale;

public final class NumberSetting extends Setting {
    private final double min;
    private final double max;
    private final double step;
    private double value;

    public NumberSetting(String name, String description, double defaultValue, double min, double max, double step) {
        super(name, description);
        this.min = min;
        this.max = max;
        this.step = step;
        set(defaultValue);
    }

    public double value() {
        return value;
    }

    public int intValue() {
        return (int) Math.round(value);
    }

    public float floatValue() {
        return (float) value;
    }

    public void set(double v) {
        v = Math.max(min, Math.min(max, v));
        if (step > 0) {
            v = Math.round((v - min) / step) * step + min;
        }
        v = Math.round(v * 10_000d) / 10_000d;
        value = Math.max(min, Math.min(max, v));
    }

    /** Position of the value between min and max, 0..1. */
    public double fraction() {
        return (value - min) / (max - min);
    }

    public void setFraction(double f) {
        set(min + Math.max(0d, Math.min(1d, f)) * (max - min));
    }

    public String display() {
        if (step >= 1 && step == Math.rint(step)) {
            return Integer.toString((int) Math.round(value));
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(value);
    }

    @Override
    public void fromJson(JsonElement json) {
        set(json.getAsDouble());
    }
}
