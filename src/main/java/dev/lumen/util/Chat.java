package dev.lumen.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public final class Chat {
    private Chat() {}

    private static MutableText prefix() {
        return Text.literal("[Lumen] ").formatted(Formatting.LIGHT_PURPLE);
    }

    /** Short, non-intrusive message above the hotbar. */
    public static void status(String message) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) {
            p.sendMessage(prefix().append(Text.literal(message).formatted(Formatting.GRAY)), true);
        }
    }

    /** Persistent chat message for problems the user should notice. */
    public static void warn(String message) {
        ClientPlayerEntity p = MinecraftClient.getInstance().player;
        if (p != null) {
            p.sendMessage(prefix().append(Text.literal(message).formatted(Formatting.RED)), false);
        }
    }
}
