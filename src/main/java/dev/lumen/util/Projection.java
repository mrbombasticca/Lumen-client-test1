package dev.lumen.util;

import dev.lumen.module.impl.Freecam;
import dev.lumen.module.impl.FreeLook;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;

/**
 * Turns world positions into screen positions, so ESP boxes can be drawn as a 2D overlay that shows
 * through walls. It rebuilds the camera from the same numbers the game uses (position, rotation and the
 * exact field of view, which GameRendererMixin records), once per frame.
 */
public final class Projection {
    /** Field of view of the last rendered frame, in degrees (written by GameRendererMixin). */
    public static volatile float fov = -1f;

    private static long tickNs = System.nanoTime();
    private static double camX, camY, camZ;
    private static double fx, fy, fz, rx, rz, ux, uy, uz;
    private static double tanHalf, aspect;
    private static int sw, sh;
    private static final double[] TMP = new double[3];

    private Projection() {}

    /** Called at the end of every client tick; lets us estimate how far between ticks the current frame is. */
    public static void markTick() {
        tickNs = System.nanoTime();
    }

    public static float partial() {
        float p = (System.nanoTime() - tickNs) / 50_000_000f;
        return p < 0f ? 0f : Math.min(p, 1f);
    }

    /** Sets up the camera for this frame. Returns false when overlays can't be placed (third person). */
    public static boolean begin(MinecraftClient mc) {
        ClientPlayerEntity p = mc.player;
        if (p == null) return false;

        float yaw;
        float pitch;
        Freecam freecam = Freecam.current();
        if (freecam != null) {
            camX = freecam.x();
            camY = freecam.y();
            camZ = freecam.z();
            yaw = freecam.yaw();
            pitch = freecam.pitch();
        } else if (FreeLook.current() != null) {
            FreeLook look = FreeLook.current();
            camX = look.x();
            camY = look.y();
            camZ = look.z();
            yaw = look.yaw();
            pitch = look.pitch();
        } else {
            if (!mc.options.getPerspective().isFirstPerson()) return false;
            Vec3d pos = p.getLerpedPos(partial());
            camX = pos.x;
            camY = pos.y + (p.getEyeY() - p.getY());
            camZ = pos.z;
            Camera camera = mc.gameRenderer.getCamera();
            yaw = camera.getYaw();
            pitch = camera.getPitch();
        }

        double yr = Math.toRadians(yaw);
        double pr = Math.toRadians(pitch);
        double sy = Math.sin(yr);
        double cyaw = Math.cos(yr);
        double sp = Math.sin(pr);
        double cp = Math.cos(pr);
        fx = -sy * cp;
        fy = -sp;
        fz = cyaw * cp;
        rx = -cyaw;
        rz = -sy;
        ux = -sy * sp;
        uy = cp;
        uz = cyaw * sp;

        float f = fov > 0f ? fov : mc.options.getFov().getValue();
        tanHalf = Math.tan(Math.toRadians(f) * 0.5);
        sw = mc.getWindow().getScaledWidth();
        sh = mc.getWindow().getScaledHeight();
        aspect = sw / (double) sh;
        return true;
    }

    public static double camX() {
        return camX;
    }

    public static double camY() {
        return camY;
    }

    public static double camZ() {
        return camZ;
    }

    public static int screenW() {
        return sw;
    }

    public static int screenH() {
        return sh;
    }

    /** out = {screenX, screenY, depth}. False when the point is behind the camera. */
    public static boolean project(double x, double y, double z, double[] out) {
        double dx = x - camX;
        double dy = y - camY;
        double dz = z - camZ;
        double depth = dx * fx + dy * fy + dz * fz;
        if (depth < 0.05) return false;
        double right = dx * rx + dz * rz;
        double up = dx * ux + dy * uy + dz * uz;
        out[0] = (right / (depth * tanHalf * aspect) + 1.0) * 0.5 * sw;
        out[1] = (1.0 - up / (depth * tanHalf)) * 0.5 * sh;
        out[2] = depth;
        return true;
    }

    /**
     * Screen rectangle around a world-space box: rect = {x1, y1, x2, y2}. False when any corner is behind
     * the camera or the whole box is off screen.
     */
    public static boolean projectBox(double x1, double y1, double z1, double x2, double y2, double z2, int[] rect) {
        double minX = Double.MAX_VALUE;
        double minY = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxY = -Double.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            double x = (i & 1) == 0 ? x1 : x2;
            double y = (i & 2) == 0 ? y1 : y2;
            double z = (i & 4) == 0 ? z1 : z2;
            if (!project(x, y, z, TMP)) return false;
            minX = Math.min(minX, TMP[0]);
            maxX = Math.max(maxX, TMP[0]);
            minY = Math.min(minY, TMP[1]);
            maxY = Math.max(maxY, TMP[1]);
        }
        if (maxX < 0 || minX > sw || maxY < 0 || minY > sh) return false;
        if (maxX - minX > sw * 3 || maxY - minY > sh * 3) return false;
        rect[0] = (int) Math.floor(minX);
        rect[1] = (int) Math.floor(minY);
        rect[2] = (int) Math.ceil(maxX);
        rect[3] = (int) Math.ceil(maxY);
        return true;
    }
}
