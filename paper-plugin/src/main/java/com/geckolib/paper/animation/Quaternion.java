package com.geckolib.paper.animation;

/** Immutable unit-quaternion rotation used by the server-side bone hierarchy. */
public record Quaternion(double x, double y, double z, double w) {
    public static Quaternion identity() {
        return new Quaternion(0, 0, 0, 1);
    }

    public static Quaternion fromEulerDegrees(Vector3 degrees) {
        double hx = Math.toRadians(degrees.x()) * 0.5;
        double hy = Math.toRadians(degrees.y()) * 0.5;
        double hz = Math.toRadians(degrees.z()) * 0.5;
        Quaternion qx = new Quaternion(Math.sin(hx), 0, 0, Math.cos(hx));
        Quaternion qy = new Quaternion(0, Math.sin(hy), 0, Math.cos(hy));
        Quaternion qz = new Quaternion(0, 0, Math.sin(hz), Math.cos(hz));
        return qz.multiply(qy).multiply(qx).normalized();
    }

    public Quaternion multiply(Quaternion other) {
        return new Quaternion(
                w * other.x + x * other.w + y * other.z - z * other.y,
                w * other.y - x * other.z + y * other.w + z * other.x,
                w * other.z + x * other.y - y * other.x + z * other.w,
                w * other.w - x * other.x - y * other.y - z * other.z);
    }

    public Quaternion normalized() {
        double length = Math.sqrt(x * x + y * y + z * z + w * w);
        if (length == 0 || !Double.isFinite(length)) return identity();
        return new Quaternion(x / length, y / length, z / length, w / length);
    }

    public Vector3 rotate(Vector3 vector) {
        Quaternion q = normalized();
        Quaternion v = new Quaternion(vector.x(), vector.y(), vector.z(), 0);
        Quaternion inverse = new Quaternion(-q.x(), -q.y(), -q.z(), q.w());
        Quaternion result = q.multiply(v).multiply(inverse);
        return new Vector3(result.x(), result.y(), result.z());
    }
}
