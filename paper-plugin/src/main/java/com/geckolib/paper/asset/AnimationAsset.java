package com.geckolib.paper.asset;

import com.google.gson.JsonElement;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Parsed animation metadata. Channel keyframes are retained as JSON values so
 * interpolation and Molang evaluation can preserve the source format exactly.
 */
public record AnimationAsset(Map<String, Clip> clips) {
    public AnimationAsset {
        clips = Map.copyOf(clips);
    }

    public record Clip(String name, double lengthSeconds, LoopMode loopMode,
                       Map<String, BoneChannels> bones) {
        public Clip {
            bones = Map.copyOf(bones);
        }
    }

    public record BoneChannels(JsonElement position, JsonElement rotation, JsonElement scale) {}

    public enum LoopMode {
        ONCE, LOOP, HOLD
    }
}
