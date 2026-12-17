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

The animation core evaluates vector keyframes and easing curves on the server. `BonePoseEvaluator` composes local bone transforms into world-space poses. `PaperAnimationRuntime#play` advances clips on the synchronous Paper server tick and passes the complete pose map to a consumer every tick. `PaperDisplayRenderer` consumes these poses using one server-managed `ItemDisplay` per geometry cube. Supply a resource-pack-backed item model for each cube through its `CubeReference` resolver. Each supplied item model must render a unit cube centered on its item origin. The renderer applies geometry dimensions, cube pivots and rotations, and evaluated bone transforms on the server.

Example integration shape:

```java
PaperDisplayRenderer renderer = new PaperDisplayRenderer(
    anchor,
    geometry,
    cube -> modelItems.get(cube)
);
PaperAnimationInstance instance = plugin.animationRuntime().play(
    geometry,
    clip,
    renderer::apply
);
```

The `modelItems` resolver must return an item stack whose `item_model` component points to a resource-pack item definition for that cube. Each definition must render a centered unit cube. The consumer is called on the Paper main thread and must not perform blocking work. Close the renderer and stop the returned animation instance when the model is removed. Plugin shutdown automatically stops active animation instances. The renderer does not own the animation instance.

## Display renderer

`PaperDisplayRenderer` creates and manages one `ItemDisplay` per geometry cube. It applies the cube dimensions, inflate value, pivots, cube rotations, and evaluated bone transforms. All renderer methods must be called on the Paper main thread. The resource-pack generator and Bedrock texture UV conversion are not implemented yet, so the item model assets and item stacks must currently be supplied by the integrator.

## Rendering boundary

Animation clocks and bone transforms are server-authoritative. Paper cannot make a vanilla client execute custom Java renderers. The visible model must use vanilla-supported resource-pack assets and entities such as display entities, or a separate client renderer. The intended plugin backend is a hierarchy of server-managed display entities.
\n\n## Display renderer\n\n`PaperDisplayRenderer` creates and manages one `ItemDisplay` per geometry cube. Its item-model resolver receives the bone name, cube index, and parsed cube data. The resource pack must provide a centered unit-cube item model for each requested cube. The renderer scales that model to the Bedrock cube dimensions and applies the server-evaluated bone hierarchy. Call `apply(poses)` from the animation pose consumer and `close()` when the model is removed. All renderer methods must be called on the Paper main thread.\n