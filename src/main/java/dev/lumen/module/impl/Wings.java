package dev.lumen.module.impl;

import dev.lumen.gui.Hud;
import dev.lumen.module.Category;
import dev.lumen.module.Module;
import dev.lumen.setting.BoolSetting;
import dev.lumen.setting.ColorSetting;
import dev.lumen.setting.NumberSetting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;

/**
 * Angel wings made of particles on your back. Only you see them (it is all client side), and only when you
 * can see yourself: third person, Freecam or Free Look.
 */
public final class Wings extends Module {
    private static final int FEATHERS = 7;

    private final ColorSetting color = add(new ColorSetting("Color", "Wing colour.", 8));
    private final NumberSetting size = add(new NumberSetting("Size", "Wing size.", 1.0, 0.5, 2.0, 0.1));
    private final NumberSetting flap = add(new NumberSetting("Flap speed", "How fast the wings flap.", 1.0, 0.2, 3.0, 0.1));
    private final NumberSetting density = add(new NumberSetting("Density", "Particles per feather.", 3, 1, 5, 1));
    private final BoolSetting sparkles = add(new BoolSetting("Sparkles", "Add a few white sparkles.", true));
    private final BoolSetting firstPerson = add(new BoolSetting("In first person",
            "Also spawn them in first person (you cannot see them there).", false));

    private int tick;

    public Wings() {
        super("Wings", "Angel wings made of particles (only you see them)", Category.RENDER);
    }

    @Override
    public void onTick() {
        ClientPlayerEntity p = mc.player;
        if (p == null || mc.world == null || ++tick % 2 != 0) return;
        boolean visible = !mc.options.getPerspective().isFirstPerson() || Freecam.isActive() || FreeLook.current() != null;
        if (!visible && !firstPerson.get()) return;

        double yaw = Math.toRadians(p.getYaw());
        double sin = Math.sin(yaw);
        double cos = Math.cos(yaw);
        double rightX = -cos;
        double rightZ = -sin;
        double backX = sin;
        double backZ = -cos;
        double time = System.nanoTime() / 1.0e9 * flap.value() * 2.2;
        double sweep = 0.30 * Math.sin(time);
        double scale = size.value();
        int pts = density.intValue();
        int rgb = Hud.colorOf(color, 0f) & 0xFFFFFF;
        DustParticleEffect dust = new DustParticleEffect(rgb, 0.7f);

        double baseY = p.isSneaking() ? 1.1 : 1.35;
        for (int side = -1; side <= 1; side += 2) {
            for (int k = 0; k < FEATHERS; k++) {
                double theta = Math.toRadians(82 - k * 11.5);
                double len = scale * (0.75 + 0.7 * Math.sin(Math.PI * (k + 0.6) / (FEATHERS + 0.4)));
                for (int j = 1; j <= pts; j++) {
                    double t = j / (double) pts;
                    double lateral = side * (0.16 + Math.cos(theta) * len * t);
                    double up = Math.sin(theta) * len * t * 0.85;
                    double back = 0.20 + 0.30 * t + Math.abs(lateral) * sweep;
                    double x = p.getX() + rightX * lateral + backX * back;
                    double z = p.getZ() + rightZ * lateral + backZ * back;
                    mc.particleManager.addParticle(dust, x, p.getY() + baseY + up, z, 0, 0, 0);
                }
            }
        }
        if (sparkles.get() && tick % 6 == 0) {
            double a = Math.random() * Math.PI * 2;
            double r = 0.4 + Math.random() * 0.9 * scale;
            mc.particleManager.addParticle(ParticleTypes.END_ROD,
                    p.getX() + Math.cos(a) * r, p.getY() + 1.2 + Math.random() * 1.0, p.getZ() + Math.sin(a) * r,
                    0, 0.01, 0);
        }
    }
}
