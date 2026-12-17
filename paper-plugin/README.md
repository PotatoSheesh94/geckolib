# GeckoLib Paper Plugin

This module is the Paper-native runtime for Minecraft 26.4. It is built separately from the Fabric, Forge, and NeoForge mod artifacts.

## Build

Requires JDK 25 and an internet connection.

```bash
./gradlew :paper-plugin:build
```

The plugin JAR is written to `paper-plugin/build/libs/`.

## Current scope

The module parses Bedrock geometry and animation JSON, including bone hierarchies, cube UV data, per-face UV mappings, animation lengths, loop modes, and position/rotation/scale channels.

The animation core evaluates vector keyframes and easing curves on the server. `BonePoseEvaluator` composes local bone transforms into world-space poses. `PaperAnimationRuntime#play` advances clips on the synchronous Paper server tick and passes the complete pose map to a consumer every tick. A future display-entity renderer will consume these poses.

Example integration shape:

```java
PaperAnimationInstance instance = plugin.animationRuntime().play(
    geometry,
    clip,
    poses -> {
        // Apply server-evaluated bone poses to the model's display entities.
    }
);
```

The consumer is called on the Paper main thread. It must not perform blocking work. Stop the returned instance when the model is removed. Plugin shutdown automatically stops all active instances.

## Rendering boundary

Animation clocks and bone transforms are server-authoritative. Paper cannot make a vanilla client execute custom Java renderers. The visible model must use vanilla-supported resource-pack assets and entities such as display entities, or a separate client renderer. The intended plugin backend is a hierarchy of server-managed display entities.
