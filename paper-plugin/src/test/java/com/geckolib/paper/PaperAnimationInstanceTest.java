package com.geckolib.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.geckolib.paper.animation.AnimationPlayback;
import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseEvaluator;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PaperAnimationInstanceTest {
    @Test
    void dispatchesEveryEventWhenPlaybackAdvancesAcrossMultipleLoopsPerTick() {
        List<AnimationAsset.AnimationEvent> events = List.of(
                new AnimationAsset.AnimationEvent(0.0, AnimationAsset.EventType.CUSTOM_INSTRUCTION, "start", null),
                new AnimationAsset.AnimationEvent(0.25, AnimationAsset.EventType.SOUND, "test:shot", null),
                new AnimationAsset.AnimationEvent(0.75, AnimationAsset.EventType.PARTICLE, "test:smoke", null));
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:loop", 1.0, AnimationAsset.LoopMode.LOOP, Map.of(), events);
        AnimationPlayback playback = new AnimationPlayback(clip);
        playback.setSpeed(50.0);
        List<AnimationAsset.AnimationEvent> received = new ArrayList<>();
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                playback, geometry, new BonePoseEvaluator(), poses -> { }, received::add, () -> { });

        instance.tick();
        assertEquals(8, received.size());
        assertEquals(0.0, playback.currentTime(), 0.000001);

        instance.tick();
        assertEquals(16, received.size());
    }
}
