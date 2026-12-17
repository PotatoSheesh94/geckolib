package com.geckolib.paper;

import com.geckolib.paper.animation.AnimationPlayback;
import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseEvaluator;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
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
    private final Runnable onStop;
    private BukkitTask task;
    private boolean stopped;

    PaperAnimationInstance(AnimationPlayback playback, GeometryAsset geometry,
                           BonePoseEvaluator evaluator,
                           Consumer<Map<String, BonePose>> poseConsumer, Runnable onStop) {
        this.playback = playback;
        this.geometry = geometry;
        this.evaluator = evaluator;
        this.poseConsumer = poseConsumer;
        this.onStop = onStop;
    }

    void attach(BukkitTask task) {
        this.task = task;
    }

    void tick() {
        if (this.stopped) return;
        double time = this.playback.advance(TICK_SECONDS);
        this.poseConsumer.accept(this.evaluator.evaluate(this.geometry, this.playback.clip(), time));
        if (!this.playback.isPlaying()) stop();
    }

    public AnimationPlayback playback() {
        return this.playback;
    }

    public void pause() {
        this.playback.pause();
    }

    public void resume() {
        this.playback.resume();
    }

    public void restart() {
        if (this.stopped) throw new IllegalStateException("Animation instance has stopped");
        this.playback.restart();
    }

    public void stop() {
        if (this.stopped) return;
        this.stopped = true;
        if (this.task != null) this.task.cancel();
        this.onStop.run();
    }

    public boolean isStopped() {
        return this.stopped;
    }
}
