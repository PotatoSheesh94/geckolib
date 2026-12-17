package com.geckolib.paper.animation;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Blends two server-evaluated poses for controller transitions.
 * Both pose maps must describe the same geometry. Missing bones are carried
 * through unchanged so callers can safely blend sparse pose maps.
 */
public final class BonePoseBlender {
    private BonePoseBlender() {}

    public static Map<String, BonePose> blend(Map<String, BonePose> from,
                                               Map<String, BonePose> to,
                                               double alpha) {
        if (!Double.isFinite(alpha)) {
            throw new IllegalArgumentException("Blend alpha must be finite");
        }
        double amount = Math.max(0, Math.min(1, alpha));
        Map<String, BonePose> result = new LinkedHashMap<>();
        for (Map.Entry<String, BonePose> entry : from.entrySet()) {
            String name = entry.getKey();
            BonePose source = Objects.requireNonNull(entry.getValue(), "Source pose cannot be null");
            BonePose target = to.get(name);
            result.put(name, target == null ? source : blend(source, target, amount));
        }
        for (Map.Entry<String, BonePose> entry : to.entrySet()) {
            result.putIfAbsent(entry.getKey(),
                    Objects.requireNonNull(entry.getValue(), "Target pose cannot be null"));
        }
        return Map.copyOf(result);
    }

    private static BonePose blend(BonePose from, BonePose to, double alpha) {
        return new BonePose(
                Vector3.lerp(from.localPosition(), to.localPosition(), alpha),
                Vector3.lerp(from.localRotationDegrees(), to.localRotationDegrees(), alpha),
                Vector3.lerp(from.localScale(), to.localScale(), alpha),
                Vector3.lerp(from.worldPosition(), to.worldPosition(), alpha),
                slerp(from.worldRotation(), to.worldRotation(), alpha),
                Vector3.lerp(from.worldScale(), to.worldScale(), alpha));
    }

    /** Shortest-path spherical interpolation between normalized rotations. */
    static Quaternion slerp(Quaternion first, Quaternion second, double alpha) {
        Quaternion a = first.normalized();
        Quaternion b = second.normalized();
        double dot = a.x() * b.x() + a.y() * b.y() + a.z() * b.z() + a.w() * b.w();
        if (dot < 0) {
            b = new Quaternion(-b.x(), -b.y(), -b.z(), -b.w());
            dot = -dot;
        }
        if (dot > 0.9995) {
            return new Quaternion(
                    a.x() + alpha * (b.x() - a.x()),
                    a.y() + alpha * (b.y() - a.y()),
                    a.z() + alpha * (b.z() - a.z()),
                    a.w() + alpha * (b.w() - a.w())).normalized();
        }
        double theta = Math.acos(Math.max(-1, Math.min(1, dot)));
        double sinTheta = Math.sin(theta);
        double firstWeight = Math.sin((1 - alpha) * theta) / sinTheta;
        double secondWeight = Math.sin(alpha * theta) / sinTheta;
        return new Quaternion(
                firstWeight * a.x() + secondWeight * b.x(),
                firstWeight * a.y() + secondWeight * b.y(),
                firstWeight * a.z() + secondWeight * b.z(),
                firstWeight * a.w() + secondWeight * b.w()).normalized();
    }
}
