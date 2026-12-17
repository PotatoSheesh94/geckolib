# GeckoLib Paper Plugin

This module is the Paper-native runtime for Minecraft 26.4. It is built separately from the Fabric, Forge, and NeoForge mod artifacts.

## Build

Requires JDK 25 and an internet connection.

```bash
./gradlew :paper-plugin:build
```

The plugin JAR is written to `paper-plugin/build/libs/`.

## Current scope

The initial port stage establishes the plugin lifecycle and Bedrock JSON asset models. It reads geometry identifiers, texture dimensions, bone hierarchies, cube metadata, animation lengths, loop modes, and raw position/rotation/scale keyframe channels.

The rendering backend and animation evaluator are being ported separately. This module is not yet a complete GeckoLib replacement.
