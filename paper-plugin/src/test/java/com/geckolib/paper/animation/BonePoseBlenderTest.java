package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import org.junit.jupiter.api.Test;

class BonePoseBlenderTest {
    @Test
    void blendsLocalAndWorldTransformsAndUsesShortestQuaternionPath() {
        BonePose from = pose(0, 0);
        BonePose to = pose(10, 180);

        BonePose blended = BonePoseBlender.blend(Map.of("root", from), Map.of("root", to), 0.5)
                .get("root");

        assertEquals(5, blended.localPosition().x(), 0.000001);
        assertEquals(5, blended.worldPosition().x(), 0.000001);
        assertEquals(1, blended.localScale().x(), 0.000001);
        assertEquals(1, blended.worldScale().x(), 0.000001);
        assertEquals(Math.sqrt(0.5), blended.worldRotation().normalized().y(), 0.000001);
        assertEquals(Math.sqrt(0.5), blended.worldRotation().normalized().w(), 0.000001);
    }

    @Test
    void clampsBlendAlphaAndPreservesBonesOnlyPresentOnOneSide() {
        BonePose source = pose(2, 0);
        BonePose target = pose(8, 90);

        Map<String, BonePose> result = BonePoseBlender.blend(
                Map.of("source", source), Map.of("target", target), 2);

        assertEquals(2, result.size());
        assertEquals(source, result.get("source"));
        assertEquals(target, result.get("target"));
        assertTrue(BonePoseBlender.blend(Map.of("root", source), Map.of("root", target), -1)
                .get("root").equals(source));
    }

    private static BonePose pose(double x, double yaw) {
        Vector3 position = new Vector3(x, 0, 0);
        Vector3 rotation = new Vector3(0, yaw, 0);
        Vector3 scale = Vector3.one();
        return new BonePose(position, rotation, scale, position,
                Quaternion.fromEulerDegrees(rotation), scale);
    }
}
