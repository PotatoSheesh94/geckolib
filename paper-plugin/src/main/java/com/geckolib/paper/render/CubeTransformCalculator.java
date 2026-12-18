package com.geckolib.paper.render;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.Quaternion;
import com.geckolib.paper.animation.Vector3;
import com.geckolib.paper.asset.GeometryAsset;

/** Pure geometry-to-display transform calculations, independent of the Bukkit runtime. */
public final class CubeTransformCalculator {
    private static final double PIXELS_PER_BLOCK = 16.0;

    private CubeTransformCalculator() {}

    /**
     * Calculates the display transform for a centered unit-cube item model.
     * Bedrock geometry dimensions are expressed in pixels and converted to blocks.
     */
    public static CubeTransform calculate(GeometryAsset.Bone bone, GeometryAsset.Cube cube,
                                          BonePose pose) {
        if (bone == null || cube == null || pose == null) {
            throw new IllegalArgumentException("Bone, cube, and pose are required");
        }

        Vector3 bonePivot = vector(bone.pivot());
        Vector3 cubePivot = cube.pivot() == null ? bonePivot : vector(cube.pivot());
        Vector3 inflate = new Vector3(cube.inflate(), cube.inflate(), cube.inflate());
        Vector3 cubeOrigin = subtract(vector(cube.origin()), inflate);
        Vector3 cubeSize = add(vector(cube.size()), multiply(inflate, 2));
        Vector3 cubeCenter = add(cubeOrigin, multiply(cubeSize, 0.5));
        Quaternion cubeRotation = cube.rotation() == null ? Quaternion.identity()
                : Quaternion.fromEulerDegrees(vector(cube.rotation()));

        Vector3 cubeLocalOffset = add(subtract(cubePivot, bonePivot),
                cubeRotation.rotate(subtract(cubeCenter, cubePivot)));
        Vector3 scaledOffset = multiply(cubeLocalOffset, pose.worldScale());
        Vector3 worldOffset = add(pose.worldPosition(), pose.worldRotation().rotate(scaledOffset));
        Vector3 translation = multiply(worldOffset, 1.0 / PIXELS_PER_BLOCK);
        Vector3 scale = multiply(multiply(cubeSize, pose.worldScale()), 1.0 / PIXELS_PER_BLOCK);
        Quaternion rotation = pose.worldRotation().multiply(cubeRotation).normalized();

        return new CubeTransform(translation, rotation, scale);
    }

    private static Vector3 vector(GeometryAsset.Vector3 value) {
        return value == null ? Vector3.zero() : new Vector3(value.x(), value.y(), value.z());
    }

    private static Vector3 add(Vector3 a, Vector3 b) {
        return new Vector3(a.x() + b.x(), a.y() + b.y(), a.z() + b.z());
    }

    private static Vector3 subtract(Vector3 a, Vector3 b) {
        return new Vector3(a.x() - b.x(), a.y() - b.y(), a.z() - b.z());
    }

    private static Vector3 multiply(Vector3 value, double factor) {
        return new Vector3(value.x() * factor, value.y() * factor, value.z() * factor);
    }

    private static Vector3 multiply(Vector3 a, Vector3 b) {
        return new Vector3(a.x() * b.x(), a.y() * b.y(), a.z() * b.z());
    }

    /** Translation and scale are in blocks. Rotation is a normalized quaternion. */
    public record CubeTransform(Vector3 translation, Quaternion rotation, Vector3 scale) {}
}
