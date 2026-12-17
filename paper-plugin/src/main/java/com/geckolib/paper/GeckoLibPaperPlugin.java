package com.geckolib.paper;

import org.bukkit.plugin.java.JavaPlugin;

/**
 * Paper-native entry point for the GeckoLib 26.4 port.
 *
 * The port deliberately does not load Fabric, Forge, NeoForge, Minecraft client,
 * renderer, or mixin classes. Animation state is evaluated by the server and
 * replicated through Paper-supported entities and packets.
 */
public final class GeckoLibPaperPlugin extends JavaPlugin {
    private PaperAnimationRuntime animationRuntime;

    @Override
    public void onEnable() {
        this.animationRuntime = new PaperAnimationRuntime(this);
        getLogger().info("GeckoLib Paper runtime initialized.");
    }

    @Override
    public void onDisable() {
        if (this.animationRuntime != null) {
            this.animationRuntime.shutdown();
            this.animationRuntime = null;
        }
    }

    public PaperAnimationRuntime animationRuntime() {
        if (this.animationRuntime == null) {
            throw new IllegalStateException("GeckoLib Paper runtime is not enabled");
        }
        return this.animationRuntime;
    }
}
