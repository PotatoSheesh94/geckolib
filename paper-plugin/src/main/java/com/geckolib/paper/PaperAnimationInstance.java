package com.geckolib.paper;

import com.geckolib.paper.animation.AnimationPlayback;
import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseEvaluator;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import com.geckolib.paper.asset.AnimationAsset.AnimationEvent;
import java.util.Map;
import java.util.function.Consumer;
import org.bukkit.scheduler.BukkitTask;

/** One server-ticked animation instance bound to a geometry and pose consumer. */
public final class PaperAnimationInstance {
    private static final double TICK_SECONDS = 1.0 / 20.0;

    private final AnimationPlayback playback;
    private final GeometryAsset geometry;
    private final BonePoseEvaluator evaluator;
    private final Consumer<Map<String, BonePose>> poseConsumer;
    private final Consumer<AnimationEvent> eventConsumer;
    private boolean hasTicked;
    private double previousElapsedSeconds;
    private final Runnable onStop;
    private final Runnable mainThreadGuard;
    private BukkitTask task;
    private boolean stopped;

    PaperAnimationInstance(AnimationPlayback playback, GeometryAsset geometry,
                           BonePoseEvaluator evaluator,
                           Consumer<Map<String, BonePose>> poseConsumer,
                           Consumer<AnimationEvent> eventConsumer, Runnable onStop) {
        this(playback, geometry, evaluator, poseConsumer, eventConsumer, onStop, () -> { });
    }

    PaperAnimationInstance(AnimationPlayback playback, GeometryAsset geometry,
                           BonePoseEvaluator evaluator,
                           Consumer<Map<String, BonePose>> poseConsumer,
                           Consumer<AnimationEvent> eventConsumer, Runnable onStop,
                           Runnable mainThreadGuard) {
        this.playback = playback;
        this.geometry = geometry;
        this.evaluator = evaluator;
        this.poseConsumer = poseConsumer;
        this.eventConsumer = eventConsumer;
        this.onStop = onStop;
        this.mainThreadGuard = mainThreadGuard;
    }

    void attach(BukkitTask task) {
        this.task = task;
    }

    void tick() {
        if (this.stopped) return;
        try {
            boolean advancing = this.playback.isPlaying();
            double time = this.playback.advance(TICK_SECONDS);
            if (!advancing) return;
            dispatchEvents(time);
            if (this.stopped || (!this.playback.isPlaying() && !this.playback.isFinished())) return;
            this.poseConsumer.accept(this.evaluator.evaluate(this.geometry, this.playback.clip(), time));
            if (this.playback.isFinished()) stop();
        } catch (RuntimeException | Error exception) {
            stop();
            throw exception;
        }
    }

    private void dispatchEvents(double currentTime) {
        double elapsed = this.playback.totalElapsedSeconds();
        double length = this.playback.clip().lengthSeconds();
        if (this.playback.clip().loopMode() == AnimationAsset.LoopMode.LOOP && length > 0) {
            long firstCycle = (long) Math.floor(this.previousElapsedSeconds / length);
            long lastCycle = (long) Math.floor(elapsed / length);
            for (long cycle = firstCycle; cycle <= lastCycle && !this.stopped; cycle++) {
                for (AnimationEvent event : this.playback.clip().events()) {
                    double eventTime = cycle * length + event.time();
                    boolean crossed = this.hasTicked
                            ? eventTime > this.previousElapsedSeconds && eventTime <= elapsed
                            : eventTime >= 0 && eventTime <= elapsed;
                    if (crossed) {
                        this.eventConsumer.accept(event);
                        if (this.stopped) return;
                    }
                }
            }
        } else {
            for (AnimationEvent event : this.playback.clip().events()) {
                boolean crossed = this.hasTicked
                        ? event.time() > this.previousElapsedSeconds && event.time() <= elapsed
                        : event.time() <= currentTime;
                if (crossed) {
                    this.eventConsumer.accept(event);
                    if (this.stopped) return;
                }
            }
        }
        this.previousElapsedSeconds = elapsed;
        this.hasTicked = true;
    }

    public AnimationPlayback playback() {
        return this.playback;
    }

    public void pause() {
        this.mainThreadGuard.run();
        this.playback.pause();
    }

    public void resume() {
        this.mainThreadGuard.run();
        this.playback.resume();
    }

    public void restart() {
        this.mainThreadGuard.run();
        if (this.stopped) throw new IllegalStateException("Animation instance has stopped");
        this.playback.restart();
        this.previousElapsedSeconds = 0;
        this.hasTicked = false;
    }

    public void stop() {
        this.mainThreadGuard.run();
        if (this.stopped) return;
        this.stopped = true;
        if (this.task != null) this.task.cancel();
        this.onStop.run();
    }

    public boolean isStopped() {
        return this.stopped;
    }
}
