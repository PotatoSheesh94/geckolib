# GeckoLib Paper 26.4 Port

This branch adds a Paper-native implementation alongside the original Fabric, Forge, NeoForge, and shared mod projects. The original mod projects remain unchanged.

## Source and decompilation decision

The GeckoLib fork already contains readable Java source under `common/src/main/java/com/geckolib`, plus loader adapters under `fabric`, `forge`, and `neoforge`. The common source is the authoritative implementation to port. CFR is retained as a supporting reverse-engineering tool for compiled-only dependencies or bytecode whose source is unavailable. Re-decompiling the existing readable source would reduce fidelity and is not a useful first step.

## Target

- Minecraft / Paper: 26.4
- Paper API: `io.papermc.paper:paper-api:26.4.build.+`
- Java toolchain: 25
- Output: standalone `GeckoLib-Paper.jar`
- Resource assets: a separate compatible resource pack, generated/published independently of the plugin

## Architecture

1. **Asset ingestion**: parse GeckoLib Bedrock geometry JSON, animation JSON, textures, locators, and animation metadata.
2. **Animation core**: port timelines, keyframe interpolation, easing, looping, transitions, controller state, concurrent controllers, and Molang evaluation from `common`.
3. **Server-authoritative runtime**: evaluate animation time and bone transforms on the server. Replicate transforms to all tracking players using server-controlled entities and supported Paper APIs. Clients do not calculate animation state.
4. **Rendering bridge**: represent model bones with server-managed display entities and apply interpolated transforms. Keep the entity hierarchy and synchronization efficient.
5. **Events**: dispatch sound, particle, and custom instruction keyframes from the server.
6. **Public API**: expose Paper-friendly animatable, controller, model, and registration APIs. Do not expose Fabric/Forge/NeoForge or Minecraft client classes.
7. **Resource pack**: package model textures and any required client rendering assets. A resource pack is still required for custom visual assets even though animation timing and transforms are server-authoritative.

## Porting constraints

A Paper plugin cannot reuse Minecraft mod renderer classes, mixins, loader services, or client-only rendering code. The common GeckoLib algorithms and JSON formats are the reusable foundation. Display-entity rendering is a new Paper backend and is not binary-compatible with the original mod renderer API.

## Current implementation status

- [x] Isolated branch created from the GeckoLib fork's `main`.
- [x] Paper 26.4 / Java 25 Gradle module scaffolded.
- [x] Paper plugin entry point and runtime lifecycle boundary added.
- [x] Bedrock geometry and animation metadata deserialization, including cube UV arrays and per-face UV mappings, with parser tests.
- [x] Server-side bone hierarchy evaluator with quaternion rotations, parent-relative pivots, animated position/rotation/scale channels, and world-space pose composition.
- [x] Synchronous Paper tick scheduler that advances animation instances and publishes authoritative bone poses to a renderer consumer.
- [x] Display-entity renderer that creates one server-managed ItemDisplay per geometry cube and applies evaluated bone transforms.
- [x] Resource-pack ZIP generator for one PNG texture, centered unit-cube item models, item definitions, and Bedrock cube face UV conversion.
- [x] Basic authoritative playback clock with once, loop, and hold modes, with unit tests authored.
- [x] Server-side vector keyframe sampling with linear and step modes, plus named GeckoLib easing curves (sine, polynomial, exponential, circular, back, elastic, bounce, and step) and tests. Easing arguments currently support the first numeric argument only.
- [ ] Multiple texture/material support.
- [x] Bedrock locator parsing, including offsets and rotations, plus server-side world-space transform composition.
- [x] Automated Paper item-stack model assignment using generated item model definitions.
- [ ] Full GeckoLib timeline composition, Catmull-Rom spline control points, transitions, and controller state behavior.
- [ ] Molang expression engine port.
- [x] Parse sound, particle, and custom timeline events and dispatch them from the server playback clock through an application callback. Event IDs are exposed to the application for server-side resolution.
- [ ] Resource-pack publishing and example assets.
- [x] Initial scaffold tests and compile against the live Paper 26.4 API passed.
- [x] CI runs the complete `:paper-plugin:build` Gradle task, including test compilation and unit tests.
- [ ] Integration and Paper server tests.

The plugin is a scaffold at this stage, not yet a feature-complete GeckoLib replacement.


### Locator support

- [x] Parse named Bedrock bone locator offsets and rotations.
- [x] Transform locator points through evaluated server-side bone poses.
- [x] Resolve named locators through `BoneLocatorResolver` into an attachment position and orientation.
- [x] Unit tests cover animated locator transforms and unknown locator handling.
