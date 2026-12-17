package com.geckolib.paper.animation;

/** Immutable three-component animation value. */
public record Vector3(double x, double y, double z) {
    public static Vector3 lerp(Vector3 from, Vector3 to, double alpha) {
        return new Vector3(
                from.x + (to.x - from.x) * alpha,
                from.y + (to.y - from.y) * alpha,
                from.z + (to.z - from.z) * alpha);
    }

    public static Vector3 zero() {
        return new Vector3(0, 0, 0);
    }

    public static Vector3 one() {
        return new Vector3(1, 1, 1);
    }
}
