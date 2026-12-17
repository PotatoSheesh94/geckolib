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

The animation core evaluates vector keyframes, including linear, step, easing, and Catmull-Rom interpolation, on the server. `BonePoseEvaluator` composes local bone transforms into world-space poses. `PaperAnimationRuntime#play` advances clips on the synchronous Paper server tick and passes the complete pose map to a consumer every tick. `PaperDisplayRenderer` consumes these poses using one server-managed `ItemDisplay` per geometry cube. Each supplied item model must render a centered unit cube. The renderer applies geometry dimensions, cube pivots and rotations, and evaluated bone transforms on the server.

## Resource-pack generation

`BedrockResourcePackGenerator` writes a ZIP resource pack containing:

- `pack.mcmeta` with a caller-supplied target pack format
- A copied PNG texture under the requested namespace and model path
- One centered unit-cube Java item model per Bedrock geometry cube
- Face UV rectangles converted from Bedrock texture-pixel coordinates into Java model UV coordinates
- An item definition for each generated model using the `minecraft:model` item model type

Example:

```java
List<BedrockResourcePackGenerator.GeneratedCubeModel> models =
    new BedrockResourcePackGenerator().generate(
        geometry,
        "myplugin",
        "models/robot",
        texturePngBytes,
        targetPackFormat,
        dataDirectory.resolve("resource-pack.zip")
    );
```

The generator currently accepts one PNG texture per geometry. The caller must supply the pack format for the exact target client version. `PaperDisplayRenderer` now has an overload that accepts the returned model list and a base `Material`. It creates an item stack for each cube and assigns the generated item definition with Paper's `DataComponentTypes.ITEM_MODEL` component, so callers no longer need to construct item stacks or map model IDs manually. The generator does not yet package multiple material textures, animation metadata, or Bedrock locator data.

## Display renderer

`PaperDisplayRenderer` creates and manages one `ItemDisplay` per geometry cube. It applies the cube dimensions, inflate value, pivots, cube rotations, and evaluated bone transforms. All renderer methods must be called on the Paper main thread. The item-model resolver must return an item stack whose item model points to the generated item definition for that cube.

Example integration shape:

```java
List<BedrockResourcePackGenerator.GeneratedCubeModel> models =
    new BedrockResourcePackGenerator().generate(
        geometry, "myplugin", "models/robot", texturePngBytes,
        targetPackFormat, dataDirectory.resolve("resource-pack.zip")
    );

PaperDisplayRenderer renderer = new PaperDisplayRenderer(
    anchor,
    geometry,
    models,
    Material.PAPER
);
PaperAnimationInstance instance = plugin.animationRuntime().play(
    geometry,
    clip,
    renderer::apply
);
```

The consumer is called on the Paper main thread and must not perform blocking work. Close the renderer and stop the returned animation instance when the model is removed. Plugin shutdown automatically stops active animation instances. The renderer does not own the animation instance.

## Rendering boundary

Animation clocks and bone transforms are server-authoritative. Paper cannot make a vanilla client execute custom Java renderers. The visible model uses vanilla-supported resource-pack assets and server-managed display entities. Clients render the supplied resource-pack model, while the server owns animation time and every bone transform.


### Bedrock bone locators

Geometry bones retain named Bedrock locator offsets and rotations from each bone's `locators` object. Resolve a locator against the current evaluated pose map with `BoneLocatorResolver`. The returned `AttachmentPose` contains the locator's model-space position and composed world-space orientation. Coordinates remain in Bedrock model units, so convert the position to block coordinates using the same scale and anchor used by the display renderer. This supports attachment points such as muzzle, hand, and held-item positions without moving animation evaluation to the client.

Example:

```java
BoneLocatorResolver resolver = new BoneLocatorResolver();
PaperAnimationInstance instance = plugin.animationRuntime().play(geometry, clip, poses -> {
    renderer.apply(poses);
    BoneLocatorResolver.AttachmentPose muzzle =
        resolver.resolve(geometry, poses, "weapon", "muzzle");
    // Use muzzle.position() and muzzle.rotation() for server-side attachments.
});
```

### Server-side animation events

Animation JSON sound effects, particle effects, and custom timeline instructions are parsed into ordered `AnimationEvent` markers. Use the four-argument `PaperAnimationRuntime#play` overload to receive them on the Paper main thread alongside the pose callback:

```java
plugin.animationRuntime().play(geometry, clip, renderer::apply, event -> {
    switch (event.type()) {
        case SOUND -> {
            // Resolve event.value() to a server sound and play it at the model or locator.
        }
        case PARTICLE -> {
            // Resolve event.value() to a particle effect and spawn it server-side.
        }
        case CUSTOM_INSTRUCTION -> {
            // Handle an application-specific instruction such as reload or muzzle flash.
        }
    }
});
```

Events are emitted when the authoritative playback clock crosses their timestamp, including across loop boundaries. The event contains its type, source value, timestamp, and optional locator name. The plugin leaves sound and particle ID resolution to the application so it can use registered server resources and its own entity or locator positioning policy.
