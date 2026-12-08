package dev.lumen.module.impl;

import dev.lumen.gui.Hud;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.ColorSetting;
import dev.lumen.setting.ModeSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.DustParticleEffect;

/** A particle aura around you (halo, ring, spiral or orbs). Client side only: only you see it. */
public final class Aura extends Module {
    private final ModeSetting style = add(new ModeSetting("Style", "Shape of the aura.", 0,
            "Halo", "Ring", "Spiral", "Orbs"));
    private final ColorSetting color = add(new ColorSetting("Color", "Aura colour.", 8));
    private final NumberSetting size = add(new NumberSetting("Size", "Aura size.", 1.0, 0.5, 2.5, 0.1));
    private final NumberSetting speed = add(new NumberSetting("Speed", "How fast it moves.", 1.0, 0.2, 3.0, 0.1));
    private final NumberSetting density = add(new NumberSetting("Density", "Particles per tick.", 8, 2, 24, 1));

    private int tick;

    public Aura() {
        super("Aura", "A glowing particle aura around you (only you see it)", Category.RENDER);
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null) return;
        tick++;
        double time = System.nanoTime() / 1.0e9 * speed.value();
        int n = density.intValue();
        double s = size.value();
        int mode = style.index();
        int rgb = Hud.colorOf(color, 0f) & 0xFFFFFF;
        DustParticleEffect dust = new DustParticleEffect(rgb, 0.65f);

        for (int i = 0; i < n; i++) {
            double f = i / (double) n;
            double angle = f * Math.PI * 2 + time * 2.0;
            double x;
            double y;
            double z;
            switch (mode) {
                case 0 -> { // halo above the head
                    x = Math.cos(angle) * 0.32 * s;
                    z = Math.sin(angle) * 0.32 * s;
                    y = p.getHeight() + 0.28 + Math.sin(time * 3 + f * 6) * 0.02;
                }
                case 1 -> { // ring around the feet
                    x = Math.cos(angle) * 0.85 * s;
                    z = Math.sin(angle) * 0.85 * s;
                    y = 0.08;
                }
                case 2 -> { // spiral climbing up
                    double h = (f + time * 0.4) % 1.0;
                    x = Math.cos(angle * 1.5) * 0.7 * s;
                    z = Math.sin(angle * 1.5) * 0.7 * s;
                    y = h * (p.getHeight() + 0.3);
                }
                default -> { // a few orbs circling the body
                    double a2 = time * 2.4 + f * Math.PI * 2;
                    x = Math.cos(a2) * 0.9 * s;
                    z = Math.sin(a2) * 0.9 * s;
                    y = p.getHeight() * 0.55 + Math.sin(a2 * 2 + f * 3) * 0.35;
                }
            }
            mc.particleManager.addParticle(dust, p.getX() + x, p.getY() + y, p.getZ() + z, 0, 0, 0);
        }
    }
}
