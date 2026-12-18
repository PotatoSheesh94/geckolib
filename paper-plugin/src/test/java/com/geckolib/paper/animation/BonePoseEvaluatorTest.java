package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import com.google.gson.JsonParser;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BonePoseEvaluatorTest {
    private final BonePoseEvaluator evaluator = new BonePoseEvaluator();

    @Test
    void evaluatesChildBoneRelativeToParentPivot() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("root", null, new GeometryAsset.Vector3(0, 0, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of()),
                new GeometryAsset.Bone("arm", "root", new GeometryAsset.Vector3(0, 4, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of());

        Map<String, BonePose> poses = evaluator.evaluate(geometry, clip, 0);

        assertEquals(new Vector3(0, 4, 0), poses.get("arm").worldPosition());
    }

    @Test
    void transformsLocatorOffsetThroughWorldBonePose() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("root", null, new GeometryAsset.Vector3(0, 0, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.BoneChannels channels = new AnimationAsset.BoneChannels(
                JsonParser.parseString("[1,0,0]"),
                JsonParser.parseString("[0,90,0]"),
                JsonParser.parseString("[1,1,1]"));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of("root", channels));

        BonePose pose = evaluator.evaluate(geometry, clip, 0).get("root");
        Vector3 locator = pose.transformPoint(new Vector3(1, 0, 0));

        assertEquals(1, locator.x(), 0.000001);
        assertEquals(0, locator.y(), 0.000001);
        assertEquals(-1, locator.z(), 0.000001);
        Quaternion locatorRotation = pose.transformRotation(new Vector3(0, 90, 0));
        Vector3 locatorForward = locatorRotation.rotate(new Vector3(1, 0, 0));
        assertEquals(-1, locatorForward.x(), 0.000001);
    }

    @Test
    void appliesAnimatedPositionAndRotationOnServer() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("root", null, new GeometryAsset.Vector3(0, 0, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.BoneChannels channels = new AnimationAsset.BoneChannels(
                JsonParser.parseString("[0,2,0]"),
                JsonParser.parseString("[0,90,0]"),
                JsonParser.parseString("[1,1,1]"));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of("root", channels));

        BonePose pose = evaluator.evaluate(geometry, clip, 0).get("root");

        assertEquals(new Vector3(0, 2, 0), pose.worldPosition());
        Vector3 rotated = pose.worldRotation().rotate(new Vector3(1, 0, 0));
        assertEquals(0, rotated.x(), 0.000001);
        assertEquals(-1, rotated.z(), 0.000001);
    }

    @Test
    void rejectsCyclicBoneHierarchyInsteadOfOverflowingStack() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("root", "child", new GeometryAsset.Vector3(0, 0, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of()),
                new GeometryAsset.Bone("child", "root", new GeometryAsset.Vector3(0, 1, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> evaluator.evaluate(geometry, clip, 0));
    }

    @Test
    void rejectsDuplicateBoneNames() {
        GeometryAsset.Bone duplicate = new GeometryAsset.Bone("root", null,
                new GeometryAsset.Vector3(0, 0, 0), new GeometryAsset.Vector3(0, 0, 0),
                false, List.of());
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0,
                List.of(duplicate, duplicate));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> evaluator.evaluate(geometry, clip, 0));
    }

    @Test
    void rejectsMissingParentBone() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("arm", "missing", new GeometryAsset.Vector3(0, 1, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of());

        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> evaluator.evaluate(geometry, clip, 0));
    }
}
