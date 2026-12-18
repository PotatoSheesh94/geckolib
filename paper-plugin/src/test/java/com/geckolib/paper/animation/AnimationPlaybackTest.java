package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.geckolib.paper.asset.AnimationAsset;
import java.util.Map;
import org.junit.jupiter.api.Test;

class AnimationPlaybackTest {
    @Test
    void rejectsNullClipWithClearArgumentError() {
        assertThrows(IllegalArgumentException.class, () -> new AnimationPlayback(null));
    }

    @Test
    void guardsEveryPublicPlaybackMutation() {
        AnimationPlayback playback = new AnimationPlayback(
                clip(AnimationAsset.LoopMode.ONCE),
                () -> { throw new IllegalStateException("not on the Paper main thread"); });

        assertThrows(IllegalStateException.class, () -> playback.setSpeed(2));
        assertThrows(IllegalStateException.class, playback::pause);
        assertThrows(IllegalStateException.class, playback::resume);
        assertThrows(IllegalStateException.class, playback::restart);
        assertThrows(IllegalStateException.class, () -> playback.advance(1));

        assertTrue(playback.isPlaying());
        assertFalse(playback.isFinished());
        assertEquals(0, playback.elapsedSeconds(), 0.000001);
        assertEquals(0, playback.totalElapsedSeconds(), 0.000001);
    }

    @Test
    void loopsWithoutLosingOverflowTime() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.LOOP));
        assertEquals(0.25, playback.advance(2.25), 0.000001);
        assertTrue(playback.isPlaying());
    }

    @Test
    void onceStopsAtTheEnd() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.ONCE));
        assertEquals(2.0, playback.advance(3), 0.000001);
        assertFalse(playback.isPlaying());
    }

    @Test
    void holdKeepsTheLastFrame() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.HOLD));
        assertEquals(2.0, playback.advance(2.5), 0.000001);
        assertEquals(2.0, playback.currentTime(), 0.000001);
        assertFalse(playback.isPlaying());
    }

    @Test
    void pauseDoesNotMarkClipAsFinishedAndResumeContinues() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.ONCE));
        assertEquals(0.5, playback.advance(0.5), 0.000001);
        playback.pause();
        assertFalse(playback.isPlaying());
        assertFalse(playback.isFinished());
        assertEquals(0.5, playback.advance(1.0), 0.000001);
        playback.resume();
        assertEquals(1.0, playback.advance(0.5), 0.000001);
        assertFalse(playback.isFinished());
    }

    @Test
    void completedClipCannotResumeUntilRestarted() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.ONCE));
        playback.advance(2.0);
        assertTrue(playback.isFinished());
        playback.resume();
        assertFalse(playback.isPlaying());
        playback.restart();
        assertTrue(playback.isPlaying());
        assertFalse(playback.isFinished());
    }

    @Test
    void rejectsPlaybackSpeedMultiplicationOverflowWithoutCorruptingClock() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.LOOP));
        playback.setSpeed(2);

        assertThrows(IllegalArgumentException.class, () -> playback.advance(Double.MAX_VALUE));
        assertEquals(0, playback.elapsedSeconds(), 0.000001);
        assertEquals(0, playback.totalElapsedSeconds(), 0.000001);
        assertTrue(playback.isPlaying());
    }

    @Test
    void rejectsAccumulatedLoopTimeOverflowWithoutCorruptingClock() {
        AnimationPlayback playback = new AnimationPlayback(clip(AnimationAsset.LoopMode.LOOP));
        playback.advance(Double.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, () -> playback.advance(Double.MAX_VALUE));
        assertEquals(Double.MAX_VALUE % 2, playback.elapsedSeconds(), 0.000001);
        assertEquals(Double.MAX_VALUE, playback.totalElapsedSeconds());
        assertTrue(playback.isPlaying());
    }

    private static AnimationAsset.Clip clip(AnimationAsset.LoopMode mode) {
        return new AnimationAsset.Clip("test", 2, mode, Map.of());
    }
}
