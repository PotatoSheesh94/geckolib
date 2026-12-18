package com.geckolib.paper.animation;

import com.geckolib.paper.asset.AnimationAsset;

/**
 * Deterministic server-side playback clock for a parsed animation clip.
 * Call advance from the plugin's synchronous server tick task.
 */
public final class AnimationPlayback {
    private final AnimationAsset.Clip clip;
    private double elapsedSeconds;
    private double totalElapsedSeconds;
    private double speed = 1;
    private boolean playing = true;
    private boolean finished;

    public AnimationPlayback(AnimationAsset.Clip clip) {
        if (clip == null) {
            throw new IllegalArgumentException("Animation clip cannot be null");
        }
        if (clip.lengthSeconds() < 0) {
            throw new IllegalArgumentException("Animation length cannot be negative");
        }
        this.clip = clip;
    }

    public AnimationAsset.Clip clip() {
        return this.clip;
    }

    public double elapsedSeconds() {
        return this.elapsedSeconds;
    }

    /** Monotonic elapsed playback time, including completed loop cycles. */
    public double totalElapsedSeconds() {
        return this.totalElapsedSeconds;
    }

    public double progress() {
        if (this.clip.lengthSeconds() == 0) return 1;
        return Math.min(1, this.elapsedSeconds / this.clip.lengthSeconds());
    }

    public boolean isPlaying() {
        return this.playing;
    }

    /** True only when the clip has reached its terminal state, not when it is paused. */
    public boolean isFinished() {
        return this.finished;
    }

    public void setSpeed(double speed) {
        if (!Double.isFinite(speed) || speed < 0) {
            throw new IllegalArgumentException("Animation speed must be finite and non-negative");
        }
        this.speed = speed;
    }

    public void pause() {
        this.playing = false;
    }

    public void resume() {
        if (!this.finished) this.playing = true;
    }

    public void restart() {
        this.elapsedSeconds = 0;
        this.totalElapsedSeconds = 0;
        this.finished = false;
        this.playing = true;
    }

    /** Advances the authoritative clock and returns the current clip time in seconds. */
    public double advance(double deltaSeconds) {
        if (!Double.isFinite(deltaSeconds) || deltaSeconds < 0) {
            throw new IllegalArgumentException("Delta must be finite and non-negative");
        }
        if (!this.playing || this.clip.lengthSeconds() == 0) {
            if (this.clip.lengthSeconds() == 0) {
                this.playing = false;
                this.finished = true;
            }
            return currentTime();
        }

        double delta = deltaSeconds * this.speed;
        double nextElapsed = this.elapsedSeconds + delta;
        double nextTotalElapsed = this.totalElapsedSeconds + delta;
        if (!Double.isFinite(delta) || !Double.isFinite(nextElapsed) || !Double.isFinite(nextTotalElapsed)) {
            throw new IllegalArgumentException("Animation advancement exceeds the finite playback time range");
        }
        this.elapsedSeconds = nextElapsed;
        this.totalElapsedSeconds = nextTotalElapsed;
        double length = this.clip.lengthSeconds();

        switch (this.clip.loopMode()) {
            case LOOP -> this.elapsedSeconds %= length;
            case HOLD -> {
                if (this.elapsedSeconds >= length) {
                    this.elapsedSeconds = length;
                    this.playing = false;
                    this.finished = true;
                }
            }
            case ONCE -> {
                if (this.elapsedSeconds >= length) {
                    this.elapsedSeconds = length;
                    this.playing = false;
                    this.finished = true;
                }
            }
        }
        return currentTime();
    }

    public double currentTime() {
        if (this.clip.loopMode() == AnimationAsset.LoopMode.HOLD
                || this.clip.loopMode() == AnimationAsset.LoopMode.ONCE) {
            return Math.min(this.elapsedSeconds, this.clip.lengthSeconds());
        }
        return this.clip.lengthSeconds() == 0 ? 0 : this.elapsedSeconds % this.clip.lengthSeconds();
    }
}
