package com.geckolib.paper;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Owns named, independently ticking controllers for one animated server-side entity.
 * Pose consumers can target separate model parts or combine their output in an entity adapter.
 */
public final class PaperAnimationControllerGroup {
    private record Trigger(String controllerName, AnimationAsset.Clip clip, int transitionTicks) {}

    private final PaperAnimationRuntime runtime;
    private final GeometryAsset geometry;
    private final Map<String, PaperAnimationController> controllers = new LinkedHashMap<>();
    private final Map<String, Trigger> triggers = new LinkedHashMap<>();
    private boolean stopped;

    public PaperAnimationControllerGroup(PaperAnimationRuntime runtime, GeometryAsset geometry) {
        if (runtime == null || geometry == null) {
            throw new IllegalArgumentException("Runtime and geometry are required");
        }
        this.runtime = runtime;
        this.geometry = geometry;
    }

    public PaperAnimationController createController(String name,
            Consumer<Map<String, BonePose>> poseConsumer,
            Consumer<AnimationAsset.AnimationEvent> eventConsumer) {
        this.runtime.requireMainThread();
        ensureActive();
        requireName(name, "Controller name");
        if (this.controllers.containsKey(name)) {
            throw new IllegalArgumentException("Controller already exists: " + name);
        }
        PaperAnimationController controller = new PaperAnimationController(
                this.runtime, this.geometry, poseConsumer, eventConsumer);
        this.controllers.put(name, controller);
        return controller;
    }

    public PaperAnimationController createController(String name,
            Consumer<Map<String, BonePose>> poseConsumer) {
        return createController(name, poseConsumer, event -> { });
    }

    public PaperAnimationController controller(String name) {
        this.runtime.requireMainThread();
        return this.controllers.get(name);
    }

    public boolean removeController(String name) {
        this.runtime.requireMainThread();
        PaperAnimationController removed = this.controllers.remove(name);
        if (removed == null) return false;
        removed.stop();
        this.triggers.values().removeIf(trigger -> trigger.controllerName().equals(name));
        return true;
    }

    /** Registers a named animation trigger routed to an existing controller. */
    public void registerTrigger(String triggerName, String controllerName,
                                AnimationAsset.Clip clip, int transitionTicks) {
        this.runtime.requireMainThread();
        ensureActive();
        requireName(triggerName, "Trigger name");
        requireName(controllerName, "Controller name");
        if (!this.controllers.containsKey(controllerName)) {
            throw new IllegalArgumentException("Unknown controller: " + controllerName);
        }
        if (clip == null) throw new IllegalArgumentException("Trigger clip cannot be null");
        if (transitionTicks < 0) throw new IllegalArgumentException("Transition ticks cannot be negative");
        this.triggers.put(triggerName, new Trigger(controllerName, clip, transitionTicks));
    }

    public void registerTrigger(String triggerName, String controllerName,
                                AnimationAsset.Clip clip) {
        registerTrigger(triggerName, controllerName, clip, 0);
    }

    /** Plays a registered trigger. Returns false when no trigger with that name exists. */
    public boolean trigger(String triggerName) {
        this.runtime.requireMainThread();
        ensureActive();
        Trigger trigger = this.triggers.get(triggerName);
        if (trigger == null) return false;
        PaperAnimationController controller = this.controllers.get(trigger.controllerName());
        if (controller == null || controller.isStopped()) return false;
        controller.play(trigger.clip(), trigger.transitionTicks());
        return true;
    }

    public int controllerCount() {
        return this.controllers.size();
    }

    public int triggerCount() {
        return this.triggers.size();
    }

    public void stopAll() {
        this.runtime.requireMainThread();
        if (this.stopped) return;
        this.stopped = true;

        Throwable failure = null;
        for (PaperAnimationController controller : this.controllers.values()) {
            try {
                controller.stop();
            } catch (RuntimeException | Error exception) {
                if (failure == null) failure = exception;
                else failure.addSuppressed(exception);
            }
        }
        this.controllers.clear();
        this.triggers.clear();

        if (failure instanceof RuntimeException exception) throw exception;
        if (failure instanceof Error error) throw error;
    }

    public boolean isStopped() {
        return this.stopped;
    }

    private void ensureActive() {
        if (this.stopped) throw new IllegalStateException("Controller group has stopped");
        if (this.runtime.isStopped()) throw new IllegalStateException("Animation runtime has stopped");
    }

    private static void requireName(String name, String label) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException(label + " is required");
    }
}
