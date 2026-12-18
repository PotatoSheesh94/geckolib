package com.geckolib.paper;

import com.geckolib.paper.animation.AnimationPlayback;
import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.BonePoseEvaluator;
import com.geckolib.paper.asset.AnimationAsset;
import com.geckolib.paper.asset.GeometryAsset;
import com.geckolib.paper.asset.AnimationAsset.AnimationEvent;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** Lifecycle and synchronous tick scheduler for server-authoritative animation instances. */
public final class PaperAnimationRuntime {
    private final JavaPlugin plugin;
    private final Set<PaperAnimationInstance> instances = new HashSet<>();
    private final Set<PaperAnimatedModel> models = new HashSet<>();
    private final BonePoseEvaluator evaluator = new BonePoseEvaluator();
    private boolean stopped;

    public PaperAnimationRuntime(JavaPlugin plugin) {
        if (plugin == null) throw new IllegalArgumentException("Plugin cannot be null");
        this.plugin = plugin;
    }

    public JavaPlugin plugin() {
        return this.plugin;
    }

    public boolean isStopped() {
        return this.stopped;
    }

    void requireMainThread() {
        if (!this.plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Animation controllers and models must be managed on the Paper main thread");
        }
    }

    public int activeAnimationCount() {
        return this.instances.size();
    }

    /** Returns the number of animated models owned by this runtime. */
    public int managedModelCount() {
        return this.models.size();
    }

    void registerModel(PaperAnimatedModel model) {
        if (this.stopped || !this.plugin.isEnabled()) {
            throw new IllegalStateException("GeckoLib Paper runtime is not active");
        }
        if (!this.plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Animated models must be managed on the Paper main thread");
        }
        this.models.add(model);
    }

    void unregisterModel(PaperAnimatedModel model) {
        this.models.remove(model);
    }

    /**
     * Starts an animation on the Paper main thread. The consumer receives the complete
     * server-evaluated bone pose map every tick and can apply it to display entities.
     */
    public PaperAnimationInstance play(GeometryAsset geometry, AnimationAsset.Clip clip,
                                       Consumer<Map<String, BonePose>> poseConsumer) {
        return play(geometry, clip, poseConsumer, event -> { });
    }

    /** Starts playback with a server-side callback for sound, particle, and custom timeline events. */
    public PaperAnimationInstance play(GeometryAsset geometry, AnimationAsset.Clip clip,
                                       Consumer<Map<String, BonePose>> poseConsumer,
                                       Consumer<AnimationEvent> eventConsumer) {
        if (this.stopped || !this.plugin.isEnabled()) {
            throw new IllegalStateException("GeckoLib Paper runtime is not active");
        }
        if (!this.plugin.getServer().isPrimaryThread()) {
            throw new IllegalStateException("Animations must be started on the Paper main thread");
        }
        if (geometry == null) throw new IllegalArgumentException("Geometry cannot be null");
        if (clip == null) throw new IllegalArgumentException("Animation clip cannot be null");
        if (poseConsumer == null) throw new IllegalArgumentException("Pose consumer cannot be null");
        if (eventConsumer == null) throw new IllegalArgumentException("Event consumer cannot be null");

        AnimationPlayback playback = new AnimationPlayback(clip, this::requireMainThread);
        PaperAnimationInstance[] holder = new PaperAnimationInstance[1];
        PaperAnimationInstance instance = new PaperAnimationInstance(playback, geometry,
                this.evaluator, poseConsumer, eventConsumer, () -> this.instances.remove(holder[0]),
                this::requireMainThread);
        holder[0] = instance;
        this.instances.add(instance);
        try {
            BukkitTask task = this.plugin.getServer().getScheduler().runTaskTimer(this.plugin,
                    instance::tick, 1L, 1L);
            instance.attach(task);
            return instance;
        } catch (RuntimeException | Error exception) {
            try {
                instance.stop();
            } catch (RuntimeException | Error cleanupException) {
                exception.addSuppressed(cleanupException);
            }
            throw exception;
        }
    }

    public void shutdown() {
        requireMainThread();
        if (this.stopped) return;
        this.stopped = true;

        Throwable failure = null;
        for (PaperAnimatedModel model : Set.copyOf(this.models)) {
            try {
                model.close();
            } catch (RuntimeException | Error exception) {
                if (failure == null) failure = exception;
                else failure.addSuppressed(exception);
            }
        }
        this.models.clear();

        for (PaperAnimationInstance instance : Set.copyOf(this.instances)) {
            try {
                instance.stop();
            } catch (RuntimeException | Error exception) {
                if (failure == null) failure = exception;
                else failure.addSuppressed(exception);
            }
        }
        this.instances.clear();

        if (failure instanceof RuntimeException exception) throw exception;
        if (failure instanceof Error error) throw error;
    }
}
