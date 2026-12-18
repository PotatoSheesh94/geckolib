package com.geckolib.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    void publicLifecycleMethodsRequireTheConfiguredMainThreadGuard() {
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:thread_guard", 1.0, AnimationAsset.LoopMode.ONCE, Map.of());
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                new AnimationPlayback(clip), geometry, new BonePoseEvaluator(), poses -> { },
                event -> { }, () -> { },
                () -> { throw new IllegalStateException("not on the Paper main thread"); });

        assertThrows(IllegalStateException.class, instance::pause);
        assertThrows(IllegalStateException.class, instance::resume);
        assertThrows(IllegalStateException.class, instance::restart);
        assertThrows(IllegalStateException.class, instance::stop);
        assertTrue(!instance.isStopped());
    }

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
        assertEquals(List.of("start", "test:shot", "test:smoke", "start",
                        "test:shot", "test:smoke", "start", "test:shot"),
                received.stream().map(AnimationAsset.AnimationEvent::value).toList());
        assertEquals(0.5, playback.currentTime(), 0.000001);
        assertEquals(2.5, playback.totalElapsedSeconds(), 0.000001);

        instance.tick();
        assertEquals(16, received.size());
        assertEquals(List.of("test:smoke", "start", "test:shot", "test:smoke",
                        "start", "test:shot", "test:smoke", "start"),
                received.subList(8, 16).stream().map(AnimationAsset.AnimationEvent::value).toList());
    }

    @Test
    void doesNotDispatchTimelineEventsUntilPausedPlaybackResumes() {
        List<AnimationAsset.AnimationEvent> events = List.of(
                new AnimationAsset.AnimationEvent(0.0, AnimationAsset.EventType.CUSTOM_INSTRUCTION, "start", null),
                new AnimationAsset.AnimationEvent(0.05, AnimationAsset.EventType.SOUND, "test:resume", null));
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:paused", 1.0, AnimationAsset.LoopMode.ONCE, Map.of(), events);
        AnimationPlayback playback = new AnimationPlayback(clip);
        List<AnimationAsset.AnimationEvent> received = new ArrayList<>();
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                playback, geometry, new BonePoseEvaluator(), poses -> { }, received::add, () -> { });

        instance.pause();
        instance.tick();
        assertEquals(List.of(), received);
        assertEquals(0.0, playback.totalElapsedSeconds(), 0.000001);

        instance.resume();
        instance.tick();
        assertEquals(List.of("start", "test:resume"),
                received.stream().map(AnimationAsset.AnimationEvent::value).toList());
        assertEquals(0.05, playback.totalElapsedSeconds(), 0.000001);
    }

    @Test
    void pausedPlaybackDoesNotPublishPosesUntilResumed() {
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:paused_pose", 1.0, AnimationAsset.LoopMode.ONCE, Map.of());
        AnimationPlayback playback = new AnimationPlayback(clip);
        int[] poseUpdates = {0};
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                playback, geometry, new BonePoseEvaluator(), poses -> poseUpdates[0]++,
                event -> { }, () -> { });

        instance.pause();
        instance.tick();
        assertEquals(0, poseUpdates[0]);
        assertEquals(0.0, playback.totalElapsedSeconds(), 0.000001);

        instance.resume();
        instance.tick();
        assertEquals(1, poseUpdates[0]);
        assertEquals(0.05, playback.totalElapsedSeconds(), 0.000001);
    }

    @Test
    void stoppingFromTimelineCallbackAbortsRemainingEventsAndPoseUpdate() {
        List<AnimationAsset.AnimationEvent> events = List.of(
                new AnimationAsset.AnimationEvent(0.01, AnimationAsset.EventType.CUSTOM_INSTRUCTION, "cancel", null),
                new AnimationAsset.AnimationEvent(0.02, AnimationAsset.EventType.SOUND, "test:later", null),
                new AnimationAsset.AnimationEvent(0.03, AnimationAsset.EventType.PARTICLE, "test:also_later", null));
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:cancel", 1.0, AnimationAsset.LoopMode.ONCE, Map.of(), events);
        AnimationPlayback playback = new AnimationPlayback(clip);
        List<String> received = new ArrayList<>();
        int[] poseUpdates = {0};
        PaperAnimationInstance[] holder = new PaperAnimationInstance[1];
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        holder[0] = new PaperAnimationInstance(playback, geometry, new BonePoseEvaluator(),
                poses -> poseUpdates[0]++,
                event -> {
                    received.add(event.value());
                    holder[0].stop();
                }, () -> { });

        holder[0].tick();

        assertEquals(List.of("cancel"), received);
        assertEquals(0, poseUpdates[0]);
        assertTrue(holder[0].isStopped());
    }

    @Test
    void eventCallbackFailureStopsInstanceAndRunsCleanup() {
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:event_failure", 1.0, AnimationAsset.LoopMode.ONCE, Map.of(),
                List.of(new AnimationAsset.AnimationEvent(
                        0.0, AnimationAsset.EventType.CUSTOM_INSTRUCTION, "fail", null)));
        int[] cleanupCalls = {0};
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                new AnimationPlayback(clip), geometry, new BonePoseEvaluator(), poses -> { },
                event -> { throw new IllegalStateException("event callback failed"); },
                () -> cleanupCalls[0]++);

        assertThrows(IllegalStateException.class, instance::tick);
        assertTrue(instance.isStopped());
        assertEquals(1, cleanupCalls[0]);
    }

    @Test
    void poseCallbackFailureStopsInstanceAndRunsCleanup() {
        AnimationAsset.Clip clip = new AnimationAsset.Clip(
                "test:pose_failure", 1.0, AnimationAsset.LoopMode.ONCE, Map.of());
        int[] cleanupCalls = {0};
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 64, 0, 0, List.of());
        PaperAnimationInstance instance = new PaperAnimationInstance(
                new AnimationPlayback(clip), geometry, new BonePoseEvaluator(),
                poses -> { throw new IllegalStateException("pose callback failed"); },
                event -> { }, () -> cleanupCalls[0]++);

        assertThrows(IllegalStateException.class, instance::tick);
        assertTrue(instance.isStopped());
        assertEquals(1, cleanupCalls[0]);
    }
}
