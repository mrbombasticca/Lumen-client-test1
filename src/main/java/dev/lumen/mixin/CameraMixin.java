package dev.lumen.mixin;

import dev.lumen.module.impl.Freecam;
import dev.lumen.module.impl.FreeLook;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After vanilla positions the camera, Freecam or Free Look (if active) override position and rotation once per frame. */
@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPos(double x, double y, double z);

    @Shadow
    private boolean thirdPerson;

    // require = 0: if a future version renames this method, the cameras simply stop working instead of crashing the game.
    @Inject(method = "update", at = @At("TAIL"), require = 0)
    private void lumen$camera(World area, Entity focusedEntity, boolean thirdPerson, boolean inverseView,
                              float tickProgress, CallbackInfo ci) {
        Freecam freecam = Freecam.current();
        if (freecam != null) {
            freecam.step();
            setRotation(freecam.yaw(), freecam.pitch());
            setPos(freecam.x(), freecam.y(), freecam.z());
            this.thirdPerson = true; // makes vanilla render the player's own model and hide the hand
            return;
        }
        FreeLook look = FreeLook.current();
        if (look != null && focusedEntity != null) {
            look.place(focusedEntity);
            setRotation(look.yaw(), look.pitch());
            setPos(look.x(), look.y(), look.z());
            this.thirdPerson = true;
        }
    }
}
