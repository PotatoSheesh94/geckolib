package com.geckolib.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseBlender;
import com.geckolib.paper.animation.Quaternion;
import com.geckolib.paper.animation.Vector3;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PaperAnimationControllerTransitionTest {
    @Test
    void transitionBlendAdvancesAtServerTickRateAndCompletesAtTargetPose() {
        BonePose from = pose(0);
        BonePose to = pose(10);

        Map<String, BonePose> firstTick = BonePoseBlender.blend(Map.of("root", from), Map.of("root", to), 1.0 / 3.0);
        Map<String, BonePose> secondTick = BonePoseBlender.blend(Map.of("root", from), Map.of("root", to), 2.0 / 3.0);
        Map<String, BonePose> finalTick = BonePoseBlender.blend(Map.of("root", from), Map.of("root", to), 1);

        assertEquals(10.0 / 3.0, firstTick.get("root").worldPosition().x(), 0.000001);
        assertEquals(20.0 / 3.0, secondTick.get("root").worldPosition().x(), 0.000001);
        assertEquals(10, finalTick.get("root").worldPosition().x(), 0.000001);
        assertTrue(finalTick.containsKey("root"));
    }

    private static BonePose pose(double x) {
        Vector3 position = new Vector3(x, 0, 0);
        return new BonePose(position, Vector3.zero(), Vector3.one(), position,
                Quaternion.identity(), Vector3.one());
    }
}
