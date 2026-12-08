package dev.lumen.mixin;

import dev.lumen.module.impl.Zoom;
import dev.lumen.util.Projection;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Applies Zoom to the field of view and records the final field of view so the ESP overlays line up exactly
 * with what is on screen. If this hook ever stops running, Zoom notices and falls back to the FOV option.
 */
@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "getFov", at = @At("RETURN"), cancellable = true, require = 0)
    private void lumen$fov(Camera camera, float tickProgress, boolean changingFov, CallbackInfoReturnable<Float> cir) {
        Zoom.noteMixin();
        float fov = cir.getReturnValue();
        if (Zoom.active()) {
            fov = Zoom.apply(fov);
            cir.setReturnValue(fov);
        }
        if (changingFov) Projection.fov = fov;
    }
}
