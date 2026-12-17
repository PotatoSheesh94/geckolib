package com.geckolib.paper;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseBlender;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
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

    private PaperAnimationInstance active;
    private PaperAnimationInstance outgoing;
    private Map<String, BonePose> outgoingPose = Map.of();
    private int transitionTicks;
    private int transitionElapsedTicks;
    private boolean stopped;
    private State state = State.CONTINUE;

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
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (clip == null) throw new IllegalArgumentException("Animation clip cannot be null");
        if (transitionTicks < 0) throw new IllegalArgumentException("Transition ticks cannot be negative");

        if (this.outgoing != null) this.outgoing.stop();
        this.outgoing = this.active != null && !this.active.isStopped() ? this.active : null;
        this.outgoingPose = Map.of();
        this.transitionTicks = this.outgoing == null ? 0 : transitionTicks;
        this.transitionElapsedTicks = 0;

        PaperAnimationInstance[] holder = new PaperAnimationInstance[1];
        PaperAnimationInstance next = this.runtime.play(this.geometry, clip, pose -> {
            if (holder[0] == this.outgoing) {
                this.outgoingPose = pose;
                return;
            }

            if (this.outgoing != null && !this.outgoing.isStopped()
                    && this.transitionTicks > 0 && !this.outgoingPose.isEmpty()) {
                double alpha = Math.min(1.0,
                        (double) (this.transitionElapsedTicks + 1) / this.transitionTicks);
                this.poseConsumer.accept(BonePoseBlender.blend(this.outgoingPose, pose, alpha));
                this.transitionElapsedTicks++;
                if (this.transitionElapsedTicks >= this.transitionTicks) {
                    this.outgoing.stop();
                    this.outgoing = null;
                }
            } else {
                if (this.outgoing != null) {
                    this.outgoing.stop();
                    this.outgoing = null;
                }
                this.poseConsumer.accept(pose);
            }
        }, this.eventConsumer);
        holder[0] = next;
        this.active = next;
        return next;
    }

    public PaperAnimationInstance play(AnimationAsset.Clip clip) {
        return play(clip, 0);
    }

    public void pause() {
        setState(State.PAUSE);
    }

    public void resume() {
        setState(State.CONTINUE);
    }

    /** Applies a GeckoLib-style controller state to all clips owned by this controller. */
    public void setState(State state) {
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
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (this.active != null) this.active.playback().setSpeed(speed);
        if (this.outgoing != null) this.outgoing.playback().setSpeed(speed);
    }

    /** Restarts the active clip and cancels any in-progress transition. */
    public void restart() {
        if (this.stopped) throw new IllegalStateException("Animation controller has stopped");
        if (this.active == null || this.active.isStopped()) return;
        if (this.outgoing != null) this.outgoing.stop();
        this.outgoing = null;
        this.outgoingPose = Map.of();
        this.transitionTicks = 0;
        this.transitionElapsedTicks = 0;
        this.active.restart();
        if (this.state == State.PAUSE) this.active.pause();
    }

    public void stop() {
        if (this.stopped) return;
        this.stopped = true;
        this.state = State.STOP;
        if (this.active != null) this.active.stop();
        if (this.outgoing != null) this.outgoing.stop();
        this.active = null;
        this.outgoing = null;
        this.outgoingPose = Map.of();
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
