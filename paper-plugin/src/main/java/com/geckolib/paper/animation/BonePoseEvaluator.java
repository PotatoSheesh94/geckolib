package com.geckolib.paper.animation;

import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Evaluates an animation clip into server-authoritative local and world bone poses. */
public final class BonePoseEvaluator {
    private final KeyframeSampler sampler = new KeyframeSampler();

    public Map<String, BonePose> evaluate(GeometryAsset geometry, AnimationAsset.Clip clip, double timeSeconds) {
        if (geometry == null) throw new IllegalArgumentException("Geometry is required");
        if (clip == null) throw new IllegalArgumentException("Animation clip is required");
        if (!Double.isFinite(timeSeconds) || timeSeconds < 0) {
            throw new IllegalArgumentException("Animation time must be finite and non-negative");
        }
        Map<String, GeometryAsset.Bone> bones = new LinkedHashMap<>();
        for (GeometryAsset.Bone bone : geometry.bones()) {
            if (bones.putIfAbsent(bone.name(), bone) != null) {
                throw new IllegalArgumentException("Duplicate geometry bone name: " + bone.name());
            }
        }
        Map<String, BonePose> poses = new LinkedHashMap<>();
        Set<String> evaluating = new LinkedHashSet<>();
        for (GeometryAsset.Bone bone : geometry.bones()) {
            evaluateBone(bone, bones, clip, timeSeconds, poses, evaluating);
        }
        return Map.copyOf(poses);
    }

    private BonePose evaluateBone(GeometryAsset.Bone bone, Map<String, GeometryAsset.Bone> bones,
                                  AnimationAsset.Clip clip, double timeSeconds,
                                  Map<String, BonePose> poses, Set<String> evaluating) {
        BonePose existing = poses.get(bone.name());
        if (existing != null) return existing;
        if (!evaluating.add(bone.name())) {
            throw new IllegalArgumentException("Cyclic geometry bone hierarchy involving: " + bone.name());
        }

        AnimationAsset.BoneChannels channels = clip.bones().get(bone.name());
        Vector3 position = channels == null ? Vector3.zero()
                : sampler.sample(channels.position(), timeSeconds, Vector3.zero());
        Vector3 animatedRotation = channels == null ? Vector3.zero()
                : sampler.sample(channels.rotation(), timeSeconds, Vector3.zero());
        Vector3 scale = channels == null ? Vector3.one()
                : sampler.sample(channels.scale(), timeSeconds, Vector3.one());
        Vector3 rotation = add(fromGeometry(bone.rotation()), animatedRotation);

        BonePose parentPose = null;
        GeometryAsset.Bone parentBone = null;
        if (bone.parent() != null) {
            parentBone = bones.get(bone.parent());
            if (parentBone == null) {
                throw new IllegalArgumentException("Missing parent bone '" + bone.parent()
                        + "' referenced by '" + bone.name() + "'");
            }
            parentPose = evaluateBone(parentBone, bones, clip, timeSeconds, poses, evaluating);
        }

        Vector3 bonePivot = fromGeometry(bone.pivot());
        Vector3 pivotOffset = parentBone == null ? bonePivot
                : subtract(bonePivot, fromGeometry(parentBone.pivot()));
        Vector3 localPosition = add(pivotOffset, position);
        Quaternion localRotation = Quaternion.fromEulerDegrees(rotation);
        Vector3 worldPosition;
        Quaternion worldRotation;
        Vector3 worldScale;
        if (parentPose == null) {
            worldPosition = localPosition;
            worldRotation = localRotation;
            worldScale = scale;
        } else {
            Vector3 scaledOffset = multiply(localPosition, parentPose.worldScale());
            worldPosition = add(parentPose.worldPosition(), parentPose.worldRotation().rotate(scaledOffset));
            worldRotation = parentPose.worldRotation().multiply(localRotation).normalized();
            worldScale = multiply(parentPose.worldScale(), scale);
        }

        BonePose pose = new BonePose(localPosition, rotation, scale, worldPosition, worldRotation, worldScale);
        poses.put(bone.name(), pose);
        evaluating.remove(bone.name());
        return pose;
    }

    private static Vector3 fromGeometry(GeometryAsset.Vector3 value) {
        return new Vector3(value.x(), value.y(), value.z());
    }

    private static Vector3 add(Vector3 a, Vector3 b) {
        return new Vector3(a.x() + b.x(), a.y() + b.y(), a.z() + b.z());
    }

    private static Vector3 subtract(Vector3 a, Vector3 b) {
        return new Vector3(a.x() - b.x(), a.y() - b.y(), a.z() - b.z());
    }

    private static Vector3 multiply(Vector3 a, Vector3 b) {
        return new Vector3(a.x() * b.x(), a.y() * b.y(), a.z() * b.z());
    }
}
