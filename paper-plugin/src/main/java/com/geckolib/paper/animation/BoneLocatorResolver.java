package com.geckolib.paper.animation;

import com.geckolib.paper.asset.GeometryAsset;
import java.util.Map;
import java.util.Objects;

/**
 * Resolves named Bedrock geometry locators against an evaluated server-side pose.
 *
 * <p>Returned coordinates are model-space coordinates in Bedrock geometry units.
 * Convert positions to block coordinates using the same scale and anchor used by
 * the display renderer.</p>
 */
public final class BoneLocatorResolver {
    /**
     * Resolves one named locator on a bone.
     *
     * @param geometry source geometry containing the named locator
     * @param poses complete evaluated bone pose map for the current animation tick
     * @param boneName owning bone name
     * @param locatorName locator name
     * @return model-space position and world-composed orientation
     */
    public AttachmentPose resolve(GeometryAsset geometry, Map<String, BonePose> poses,
                                  String boneName, String locatorName) {
        Objects.requireNonNull(geometry, "geometry");
        Objects.requireNonNull(poses, "poses");
        Objects.requireNonNull(boneName, "boneName");
        Objects.requireNonNull(locatorName, "locatorName");

        GeometryAsset.Bone bone = geometry.bones().stream()
                .filter(candidate -> candidate.name().equals(boneName))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown locator bone: " + boneName));
        GeometryAsset.Locator locator = bone.locators().get(locatorName);
        if (locator == null) {
            throw new IllegalArgumentException("Unknown locator '" + locatorName + "' on bone '" + boneName + "'");
        }
        BonePose pose = poses.get(boneName);
        if (pose == null) {
            throw new IllegalArgumentException("Missing evaluated pose for locator bone: " + boneName);
        }

        Vector3 offset = vector(locator.offset());
        Vector3 rotation = vector(locator.rotation());
        return new AttachmentPose(pose.transformPoint(offset), pose.transformRotation(rotation));
    }

    private static Vector3 vector(GeometryAsset.Vector3 value) {
        return value == null ? Vector3.zero() : new Vector3(value.x(), value.y(), value.z());
    }

    /** Immutable model-space attachment transform for a named locator. */
    public record AttachmentPose(Vector3 position, Quaternion rotation) {}
}
