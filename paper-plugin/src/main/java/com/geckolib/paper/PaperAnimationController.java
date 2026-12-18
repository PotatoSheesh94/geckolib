package com.geckolib.paper;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseBlender;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Paper-native animation controller with server-side pose transitions.
 * The outgoing clip continues advancing during the transition and its evaluated
 * pose is blended with the incoming clip every server tick.
 */
public final class PaperAnimationController {
    /** Controller-level playback states. CONTINUE resumes a paused controller. */
    public enum State {
        CONTINUE,
        PAUSE,
        STOP
    }

    private final PaperAnimationRuntime runtime;
    private final GeometryAsset geometry;
    private final Consumer<Map<String, BonePose>> poseConsumer;
    private final Consumer<AnimationAsset.AnimationEvent> eventConsumer;
    private final ArrayDeque<QueuedClip> queue = new ArrayDeque<>();

    private record QueuedClip(AnimationAsset.Clip clip, int transitionTicks) {}

    private PaperAnimationInstance active;
    private PaperAnimationInstance outgoing;
    private Map<String, BonePose> outgoingPose = Map.of();
    private Map<String, BonePose> lastPose = Map.of();
    private int transitionTicks;
    private int transitionElapsedTicks;
    private boolean stopped;
    private State state = State.CONTINUE;
    private double speed = 1.0;

    public PaperAnimationController(PaperAnimationRuntime runtime, GeometryAsset geometry,
                                    Consumer<Map<String, BonePose>> poseConsumer,
                                    Consumer<AnimationAsset.AnimationEvent> eventConsumer) {
        if (runtime == null || geometry == null || poseConsumer == null || eventConsumer == null) {
            throw new IllegalArgumentException("Runtime, geometry, and consumers are required");
        }
        this.runtime = runtime;
        this.geometry = geometry;
        this.poseConsumer = poseConsumer;
        this.eventConsumer = eventConsumer;
    }

    public PaperAnimationController(PaperAnimationRuntime runtime, GeometryAsset geometry,
                                    Consumer<Map<String, BonePose>> poseConsumer) {
        this(runtime, geometry, poseConsumer, event -> { });
    }

    /** Starts or replaces the current clip, blending from the previous clip over the given ticks. */
    public PaperAnimationInstance play(AnimationAsset.Clip clip, int transitionTicks) {
        this.runtime.requireMainThread();
        this.queue.clear();
        return startClip(clip, transitionTicks);
    }

    private PaperAnimationInstance startClip(AnimationAsset.Clip clip, int transitionTicks) {
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (clip == null) throw new IllegalArgumentException("Animation clip cannot be null");
        if (transitionTicks < 0) throw new IllegalArgumentException("Transition ticks cannot be negative");

        if (this.outgoing != null) this.outgoing.stop();
        boolean previousActive = this.active != null && !this.active.isStopped();
        boolean previousFinished = previousActive && this.active.playback().isFinished();
        this.outgoing = previousActive && !previousFinished ? this.active : null;
        this.outgoingPose = previousFinished ? this.lastPose : Map.of();
        this.transitionTicks = (this.outgoing != null || !this.outgoingPose.isEmpty()) ? transitionTicks : 0;
        this.transitionElapsedTicks = 0;

        PaperAnimationInstance[] holder = new PaperAnimationInstance[1];
        PaperAnimationInstance next;
        try {
            next = this.runtime.play(this.geometry, clip, pose ->
                runGuarded(() -> {
                    if (holder[0] == this.outgoing) {
                        this.outgoingPose = pose;
                        return;
                    }

                    if (this.transitionTicks > 0 && !this.outgoingPose.isEmpty()
                            && (this.outgoing == null || !this.outgoing.isStopped())) {
                        double alpha = Math.min(1.0,
                                (double) (this.transitionElapsedTicks + 1) / this.transitionTicks);
                        Map<String, BonePose> blended = BonePoseBlender.blend(this.outgoingPose, pose, alpha);
                        this.lastPose = blended;
                        this.poseConsumer.accept(blended);
                        this.transitionElapsedTicks++;
                        if (this.transitionElapsedTicks >= this.transitionTicks) {
                            if (this.outgoing != null) this.outgoing.stop();
                            this.outgoing = null;
                        }
                    } else {
                        if (this.outgoing != null) {
                            this.outgoing.stop();
                            this.outgoing = null;
                        }
                        this.lastPose = pose;
                        this.poseConsumer.accept(pose);
                    }
                    if (holder[0] == this.active && holder[0].playback().isFinished() && !this.queue.isEmpty()) {
                        QueuedClip queued = this.queue.removeFirst();
                        startClip(queued.clip(), queued.transitionTicks());
                    }
                }, this::stop),
                event -> runGuarded(() -> this.eventConsumer.accept(event), this::stop));
        } catch (RuntimeException | Error exception) {
            stop();
            throw exception;
        }
        holder[0] = next;
        this.active = next;
        next.playback().setSpeed(this.speed);
        if (this.state == State.PAUSE) next.pause();
        return next;
    }

    public PaperAnimationInstance play(AnimationAsset.Clip clip) {
        return play(clip, 0);
    }

    /** Adds a clip to play after the current non-looping clip completes. */
    public void queue(AnimationAsset.Clip clip, int transitionTicks) {
        this.runtime.requireMainThread();
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (clip == null) throw new IllegalArgumentException("Animation clip cannot be null");
        if (transitionTicks < 0) throw new IllegalArgumentException("Transition ticks cannot be negative");
        this.queue.addLast(new QueuedClip(clip, transitionTicks));
        if (this.active == null || this.active.isStopped()) {
            QueuedClip next = this.queue.removeFirst();
            startClip(next.clip(), next.transitionTicks());
        }
    }

    public void queue(AnimationAsset.Clip clip) {
        queue(clip, 0);
    }

    public void clearQueue() {
        this.runtime.requireMainThread();
        this.queue.clear();
    }

    public int queuedCount() {
        return this.queue.size();
    }

    public void pause() {
        setState(State.PAUSE);
    }

    public void resume() {
        setState(State.CONTINUE);
    }

    /** Applies a GeckoLib-style controller state to all clips owned by this controller. */
    public void setState(State state) {
        this.runtime.requireMainThread();
        if (state == null) throw new IllegalArgumentException("Controller state cannot be null");
        if (state == State.STOP) {
            this.state = State.STOP;
            stop();
            return;
        }
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        this.state = state;
        if (state == State.PAUSE) {
            if (this.active != null) this.active.pause();
            if (this.outgoing != null) this.outgoing.pause();
        } else {
            if (this.active != null) this.active.resume();
            if (this.outgoing != null) this.outgoing.resume();
        }
    }

    public State state() {
        return this.state;
    }

    /** Changes playback speed for both sides of an active transition. */
    public void setSpeed(double speed) {
        this.runtime.requireMainThread();
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (!Double.isFinite(speed) || speed < 0) {
            throw new IllegalArgumentException("Animation speed must be finite and non-negative");
        }
        this.speed = speed;
        if (this.active != null) this.active.playback().setSpeed(speed);
        if (this.outgoing != null) this.outgoing.playback().setSpeed(speed);
    }

    /** Restarts the active clip and cancels any in-progress transition. */
    public void restart() {
        this.runtime.requireMainThread();
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (this.active == null || this.active.isStopped()) return;
        if (this.outgoing != null) this.outgoing.stop();
        this.outgoing = null;
        this.outgoingPose = Map.of();
        this.lastPose = Map.of();
        this.transitionTicks = 0;
        this.transitionElapsedTicks = 0;
        this.active.restart();
        if (this.state == State.PAUSE) this.active.pause();
    }

    public void stop() {
        this.runtime.requireMainThread();
        if (this.stopped) return;
        this.stopped = true;
        this.state = State.STOP;
        if (this.active != null) this.active.stop();
        if (this.outgoing != null) this.outgoing.stop();
        this.active = null;
        this.outgoing = null;
        this.outgoingPose = Map.of();
        this.lastPose = Map.of();
        this.queue.clear();
    }

    static void runGuarded(Runnable callback, Runnable cleanup) {
        try {
            callback.run();
        } catch (RuntimeException | Error exception) {
            try {
                cleanup.run();
            } catch (RuntimeException | Error cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    public boolean isStopped() {
        return this.stopped;
    }

    public boolean isPlaying() {
        return !this.stopped && this.active != null && !this.active.isStopped();
    }

    public PaperAnimationInstance activeInstance() {
        return this.active;
    }

    public int transitionElapsedTicks() {
        return this.transitionElapsedTicks;
    }
}
