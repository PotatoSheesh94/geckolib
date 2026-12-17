package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class BoneLocatorResolverTest {
    private final BonePoseEvaluator evaluator = new BonePoseEvaluator();
    private final BoneLocatorResolver resolver = new BoneLocatorResolver();

    @Test
    void resolvesNamedLocatorThroughAnimatedBonePose() {
        GeometryAsset.Bone root = new GeometryAsset.Bone("root", null,
                new GeometryAsset.Vector3(0, 0, 0), new GeometryAsset.Vector3(0, 0, 0),
                false, List.of(), Map.of("muzzle", new GeometryAsset.Locator(
                        new GeometryAsset.Vector3(1, 0, 0),
                        new GeometryAsset.Vector3(0, 90, 0))));
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(root));
        AnimationAsset.BoneChannels channels = new AnimationAsset.BoneChannels(
                null, com.google.gson.JsonParser.parseString("[0,90,0]"), null);
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.LOOP, Map.of("root", channels));

        Map<String, BonePose> poses = evaluator.evaluate(geometry, clip, 0);
        BoneLocatorResolver.AttachmentPose attachment =
                resolver.resolve(geometry, poses, "root", "muzzle");

        assertEquals(0, attachment.position().x(), 0.000001);
        assertEquals(0, attachment.position().y(), 0.000001);
        assertEquals(-1, attachment.position().z(), 0.000001);
        Vector3 forward = attachment.rotation().rotate(new Vector3(1, 0, 0));
        assertEquals(-1, forward.x(), 0.000001);
    }

    @Test
    void rejectsUnknownLocatorNames() {
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of(
                new GeometryAsset.Bone("root", null, new GeometryAsset.Vector3(0, 0, 0),
                        new GeometryAsset.Vector3(0, 0, 0), false, List.of())));
        AnimationAsset.Clip clip = new AnimationAsset.Clip("animation.test", 1,
                AnimationAsset.LoopMode.ONCE, Map.of());
        Map<String, BonePose> poses = evaluator.evaluate(geometry, clip, 0);

        assertThrows(IllegalArgumentException.class,
                () -> resolver.resolve(geometry, poses, "root", "muzzle"));
    }
}
