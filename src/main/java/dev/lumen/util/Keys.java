package dev.lumen.util;

import net.minecraft.client.option.KeyBinding;
import net.minecraft.util.Identifier;

/** The key bind category shown as "Lumen" in Options > Controls. */
public final class Keys {
    public static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of("lumen", "main"));

    private Keys() {}
}
