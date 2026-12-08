package dev.lumen.gui;

/** A value that eases toward a target, independent of frame rate. */
final class Anim {
    float v;

    Anim(float initial) {
        this.v = initial;
    }

    void to(float target, float dt, float speed) {
        if (v == target) return;
        v += (target - v) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(target - v) < 0.002f) v = target;
    }
}
