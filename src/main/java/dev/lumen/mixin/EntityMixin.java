package dev.lumen.mixin;

import dev.lumen.module.impl.Freecam;
import dev.lumen.module.impl.FreeLook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** While Freecam or Free Look is active, mouse movement turns the camera instead of the player. */
@Mixin(Entity.class)
public abstract class EntityMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true, require = 0)
    private void lumen$cameraLook(double cursorDeltaX, double cursorDeltaY, CallbackInfo ci) {
        if ((Object) this != MinecraftClient.getInstance().player) return;
        Freecam freecam = Freecam.current();
        if (freecam != null) {
            freecam.rotate(cursorDeltaX, cursorDeltaY);
            ci.cancel();
            return;
        }
        FreeLook look = FreeLook.current();
        if (look != null) {
            look.rotate(cursorDeltaX, cursorDeltaY);
            ci.cancel();
        }
    }
}
