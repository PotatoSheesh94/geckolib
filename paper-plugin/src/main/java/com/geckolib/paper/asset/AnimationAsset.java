package com.geckolib.paper.asset;

import com.google.gson.JsonElement;
import java.util.List;
import java.util.Map;

/** Parsed animation metadata and server-dispatched timeline markers. */
public record AnimationAsset(Map<String, Clip> clips) {
    public AnimationAsset {
        clips = Map.copyOf(clips);
    }

    public record Clip(String name, double lengthSeconds, LoopMode loopMode,
                       Map<String, BoneChannels> bones, List<AnimationEvent> events) {
        public Clip {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Animation clip name is required");
            }
            if (!Double.isFinite(lengthSeconds) || lengthSeconds < 0) {
                throw new IllegalArgumentException("Animation length must be finite and non-negative");
            }
            if (loopMode == null) throw new IllegalArgumentException("Animation loop mode is required");
            if (bones == null) throw new IllegalArgumentException("Animation bone channels are required");
            if (events == null) throw new IllegalArgumentException("Animation events are required");
            bones = Map.copyOf(bones);
            events = events.stream().sorted(java.util.Comparator.comparingDouble(AnimationEvent::time)).toList();
            for (AnimationEvent event : events) {
                if (event == null) throw new IllegalArgumentException("Animation events cannot contain null entries");
                if (event.time() > lengthSeconds) {
                    throw new IllegalArgumentException("Animation event time cannot exceed the clip length");
                }
            }
        }

        public Clip(String name, double lengthSeconds, LoopMode loopMode, Map<String, BoneChannels> bones) {
            this(name, lengthSeconds, loopMode, bones, List.of());
        }
    }

    public record BoneChannels(JsonElement position, JsonElement rotation, JsonElement scale) {}

    /** A timeline event. Values remain raw identifiers or instruction text from the source asset. */
    public record AnimationEvent(double time, EventType type, String value, String locator) {
        public AnimationEvent {
            if (!Double.isFinite(time) || time < 0) throw new IllegalArgumentException("Event time must be finite and non-negative");
            if (type == null || value == null || value.isBlank()) throw new IllegalArgumentException("Event type and value are required");
        }
    }

    public enum EventType {
        SOUND, PARTICLE, CUSTOM_INSTRUCTION
    }

    public enum LoopMode {
        ONCE, LOOP, HOLD
    }
}
