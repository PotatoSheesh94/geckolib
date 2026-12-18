package com.geckolib.paper;

import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.BedrockResourcePackGenerator.GeneratedCubeModel;
import com.geckolib.paper.asset.GeometryAsset;
import com.geckolib.paper.render.PaperDisplayRenderer;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import org.bukkit.Location;
import org.bukkit.Material;

/**
 * Owns a complete server-rendered animated model: resource-pack-backed cube displays,
 * a controller group, and the controller that applies evaluated poses to those displays.
 *
 * <p>The animation is evaluated on the Paper server thread. ItemDisplay transformations
 * are updated by the server and replicated to clients through normal entity tracking.</p>
 */
public final class PaperAnimatedModel implements AutoCloseable {
    private final PaperAnimationRuntime runtime;
    private final PaperDisplayRenderer renderer;
    private final PaperAnimationControllerGroup controllers;
    private final PaperAnimationController controller;
    private boolean closed;

    /**
     * Spawns one ItemDisplay per geometry cube and connects the main animation controller
     * directly to the display renderer.
     *
     * @param runtime active Paper animation runtime
     * @param anchor world-space origin of the model
     * @param geometry parsed Bedrock geometry
     * @param generatedModels matching models returned by BedrockResourcePackGenerator
     * @param baseMaterial item material used to carry each generated item model
     * @param eventConsumer server-side animation event handler
     */
    public PaperAnimatedModel(PaperAnimationRuntime runtime, Location anchor,
                              GeometryAsset geometry, List<GeneratedCubeModel> generatedModels,
                              Material baseMaterial,
                              Consumer<AnimationAsset.AnimationEvent> eventConsumer) {
        this.runtime = Objects.requireNonNull(runtime, "runtime");
        Objects.requireNonNull(geometry, "geometry");
        Objects.requireNonNull(eventConsumer, "eventConsumer");
        this.renderer = new PaperDisplayRenderer(anchor, geometry, generatedModels, baseMaterial);
        try {
            this.controllers = new PaperAnimationControllerGroup(runtime, geometry);
            this.controller = this.controllers.createController("main", this.renderer::apply, eventConsumer);
            runtime.registerModel(this);
        } catch (RuntimeException | Error exception) {
            try {
                this.renderer.close();
            } catch (RuntimeException | Error cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    /** Convenience constructor without animation event callbacks. */
    public PaperAnimatedModel(PaperAnimationRuntime runtime, Location anchor,
                              GeometryAsset geometry, List<GeneratedCubeModel> generatedModels,
                              Material baseMaterial) {
        this(runtime, anchor, geometry, generatedModels, baseMaterial, event -> { });
    }

    /** Starts a clip, optionally blending from the previous pose over transitionTicks. */
    public void play(AnimationAsset.Clip clip, int transitionTicks) {
        ensureOpen();
        this.controller.play(clip, transitionTicks);
    }

    public void play(AnimationAsset.Clip clip) {
        play(clip, 0);
    }

    /** Queues a clip to start when the current non-looping clip finishes. */
    public void queue(AnimationAsset.Clip clip, int transitionTicks) {
        ensureOpen();
        this.controller.queue(clip, transitionTicks);
    }

    public void queue(AnimationAsset.Clip clip) {
        queue(clip, 0);
    }

    public void pause() {
        ensureOpen();
        this.controller.pause();
    }

    public void resume() {
        ensureOpen();
        this.controller.resume();
    }

    public void setSpeed(double speed) {
        ensureOpen();
        this.controller.setSpeed(speed);
    }

    /** Exposes the controller for advanced playback state and queue management. */
    public PaperAnimationController controller() {
        ensureOpen();
        return this.controller;
    }

    /** Exposes the renderer for diagnostics such as cubeCount(). */
    public PaperDisplayRenderer renderer() {
        ensureOpen();
        return this.renderer;
    }

    /** Exposes the controller group for future named-trigger integrations. */
    public PaperAnimationControllerGroup controllers() {
        ensureOpen();
        return this.controllers;
    }

    private void controllersRuntimeUnregister() {
        this.runtime.unregisterModel(this);
    }

    private void ensureOpen() {
        if (this.closed) throw new IllegalStateException("Animated model is closed");
    }

    /** Stops animation playback and removes all owned display entities. */
    @Override
    public void close() {
        this.runtime.requireMainThread();
        if (this.closed) return;
        this.closed = true;

        Throwable failure = null;
        try {
            this.controllers.stopAll();
        } catch (RuntimeException | Error exception) {
            failure = exception;
        }
        try {
            this.renderer.close();
        } catch (RuntimeException | Error exception) {
            if (failure == null) failure = exception;
            else failure.addSuppressed(exception);
        }
        try {
            this.controllersRuntimeUnregister();
        } catch (RuntimeException | Error exception) {
            if (failure == null) failure = exception;
            else failure.addSuppressed(exception);
        }

        if (failure instanceof RuntimeException exception) throw exception;
        if (failure instanceof Error error) throw error;
    }
}
