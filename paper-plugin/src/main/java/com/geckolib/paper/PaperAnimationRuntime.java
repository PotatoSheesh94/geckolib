package com.geckolib.paper;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Lifecycle boundary for the server-authoritative animation engine.
 *
 * Subsequent port stages will attach Bedrock geometry/animation deserialization,
 * controller evaluation, per-bone transforms, and synchronized display entities.
 */
public final class PaperAnimationRuntime {
    private final JavaPlugin plugin;
    private boolean stopped;

    public PaperAnimationRuntime(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public JavaPlugin plugin() {
        return this.plugin;
    }

    public boolean isStopped() {
        return this.stopped;
    }

    public void shutdown() {
        this.stopped = true;
    }
}
