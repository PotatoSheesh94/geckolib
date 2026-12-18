package com.geckolib.paper.asset;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Reads GeckoLib/Bedrock geometry and animation JSON without Minecraft client classes. */
public final class BedrockAssetLoader {
    /**
     * Reads the first geometry for backwards compatibility with single-model callers.
     * Use {@link #readGeometries(Reader)} when the Bedrock file contains multiple geometries.
     */
    public GeometryAsset readGeometry(Reader reader) {
        return readGeometries(reader).get(0);
    }

    /** Reads every geometry entry in the Bedrock minecraft:geometry array, preserving source order. */
    public List<GeometryAsset> readGeometries(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        JsonArray geometries = root.getAsJsonArray("minecraft:geometry");
        if (geometries == null || geometries.isEmpty()) {
            throw new IllegalArgumentException("Missing minecraft:geometry array");
        }

        List<GeometryAsset> assets = new ArrayList<>(geometries.size());
        for (JsonElement element : geometries) {
            assets.add(readGeometry(element.getAsJsonObject()));
        }
        return List.copyOf(assets);
    }

    private static GeometryAsset readGeometry(JsonObject geometry) {
        JsonObject description = geometry.getAsJsonObject("description");
        if (description == null) throw new IllegalArgumentException("Missing geometry description");
        String identifier = requiredString(description, "identifier");
        double textureWidth = number(description, "texture_width", 64);
        double textureHeight = number(description, "texture_height", 64);
        double boundsWidth = number(description, "visible_bounds_width", 0);
        double boundsHeight = number(description, "visible_bounds_height", 0);

        List<GeometryAsset.Bone> bones = new ArrayList<>();
        JsonArray boneArray = geometry.getAsJsonArray("bones");
        if (boneArray != null) {
            for (JsonElement element : boneArray) {
                JsonObject bone = element.getAsJsonObject();
                List<GeometryAsset.Cube> cubes = new ArrayList<>();
                JsonArray cubeArray = bone.getAsJsonArray("cubes");
                if (cubeArray != null) {
                    for (JsonElement cubeElement : cubeArray) {
                        JsonObject cube = cubeElement.getAsJsonObject();
                        GeometryAsset.Vector3 origin = vector(cube, "origin", new GeometryAsset.Vector3(0, 0, 0));
                        GeometryAsset.Vector3 size = vector(cube, "size", new GeometryAsset.Vector3(0, 0, 0));
                        GeometryAsset.Vector3 pivot = vector(cube, "pivot", new GeometryAsset.Vector3(0, 0, 0));
                        GeometryAsset.Vector3 rotation = vector(cube, "rotation", new GeometryAsset.Vector3(0, 0, 0));
                        UvData uv = uv(cube.get("uv"));
                        cubes.add(new GeometryAsset.Cube(origin, size, number(cube, "inflate", 0),
                                bool(cube, "mirror", false), uv.baseU(), uv.baseV(), pivot, rotation, uv.faces()));
                    }
                }
                Map<String, GeometryAsset.Locator> locators = new LinkedHashMap<>();
                JsonObject locatorObject = bone.getAsJsonObject("locators");
                if (locatorObject != null) {
                    for (Map.Entry<String, JsonElement> locator : locatorObject.entrySet()) {
                        JsonObject locatorData = locator.getValue().getAsJsonObject();
                        locators.put(locator.getKey(), new GeometryAsset.Locator(
                                vector(locatorData, "offset", new GeometryAsset.Vector3(0, 0, 0)),
                                vector(locatorData, "rotation", new GeometryAsset.Vector3(0, 0, 0))));
                    }
                }
                bones.add(new GeometryAsset.Bone(requiredString(bone, "name"),
                        optionalString(bone, "parent"), vector(bone, "pivot", new GeometryAsset.Vector3(0, 0, 0)),
                        vector(bone, "rotation", new GeometryAsset.Vector3(0, 0, 0)),
                        bool(bone, "mirror", false), cubes, locators));
            }
        }
        validateParents(bones);
        return new GeometryAsset(identifier, textureWidth, textureHeight, boundsWidth, boundsHeight, bones);
    }

    public AnimationAsset readAnimations(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        JsonObject animationsRoot = root.getAsJsonObject("animations");
        if (animationsRoot == null) {
            throw new IllegalArgumentException("Missing animations object");
        }

        Map<String, AnimationAsset.Clip> clips = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : animationsRoot.entrySet()) {
            JsonObject animation = entry.getValue().getAsJsonObject();
            double length = number(animation, "animation_length", 0);
            AnimationAsset.LoopMode loop = loopMode(animation.get("loop"));
            Map<String, AnimationAsset.BoneChannels> boneChannels = new LinkedHashMap<>();
            JsonObject bones = animation.getAsJsonObject("bones");
            if (bones != null) {
                for (Map.Entry<String, JsonElement> bone : bones.entrySet()) {
                    JsonObject channels = bone.getValue().getAsJsonObject();
                    boneChannels.put(bone.getKey(), new AnimationAsset.BoneChannels(
                            copy(channels.get("position")), copy(channels.get("rotation")),
                            copy(channels.get("scale"))));
                }
            }
            List<AnimationAsset.AnimationEvent> events = new ArrayList<>();
            readEvents(animation.get("sound_effects"), AnimationAsset.EventType.SOUND, events);
            readEvents(animation.get("particle_effects"), AnimationAsset.EventType.PARTICLE, events);
            readEvents(animation.get("timeline"), AnimationAsset.EventType.CUSTOM_INSTRUCTION, events);
            clips.put(entry.getKey(), new AnimationAsset.Clip(entry.getKey(), length, loop, boneChannels, events));
        }
        return new AnimationAsset(clips);
    }

    private static void readEvents(JsonElement source, AnimationAsset.EventType type,
                                   List<AnimationAsset.AnimationEvent> target) {
        if (source == null || source.isJsonNull()) return;
        if (!source.isJsonObject()) throw new IllegalArgumentException(type + " events must be a time-keyed object");
        for (Map.Entry<String, JsonElement> entry : source.getAsJsonObject().entrySet()) {
            double time;
            try {
                time = Double.parseDouble(entry.getKey());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid animation event time: " + entry.getKey(), exception);
            }
            JsonElement payload = entry.getValue();
            if (payload.isJsonArray()) {
                for (JsonElement item : payload.getAsJsonArray()) addEvent(time, item, type, target);
            } else {
                addEvent(time, payload, type, target);
            }
        }
    }

    private static void addEvent(double time, JsonElement payload, AnimationAsset.EventType type,
                                 List<AnimationAsset.AnimationEvent> target) {
        String value;
        String locator = null;
        if (payload.isJsonObject()) {
            JsonObject object = payload.getAsJsonObject();
            String field = type == AnimationAsset.EventType.CUSTOM_INSTRUCTION ? "instructions" : "effect";
            JsonElement data = object.get(field);
            if (data == null && type == AnimationAsset.EventType.SOUND) data = object.get("sound");
            if (data == null) throw new IllegalArgumentException("Missing " + field + " in " + type + " event");
            value = data.getAsString();
            locator = optionalString(object, "locator");
        } else if (payload.isJsonPrimitive()) {
            value = payload.getAsString();
        } else {
            throw new IllegalArgumentException("Unsupported " + type + " event payload");
        }
        target.add(new AnimationAsset.AnimationEvent(time, type, value, locator));
    }

    private static JsonElement copy(JsonElement element) {
        return element == null ? null : element.deepCopy();
    }

    private static AnimationAsset.LoopMode loopMode(JsonElement value) {
        if (value == null || value.isJsonNull() || (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && !value.getAsBoolean())) {
            return AnimationAsset.LoopMode.ONCE;
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()) {
            return AnimationAsset.LoopMode.LOOP;
        }
        return switch (value.getAsString().toLowerCase()) {
            case "hold_on_last_frame" -> AnimationAsset.LoopMode.HOLD;
            case "true", "loop" -> AnimationAsset.LoopMode.LOOP;
            default -> AnimationAsset.LoopMode.ONCE;
        };
    }

    private record UvData(int baseU, int baseV, Map<String, GeometryAsset.FaceUv> faces) {}

    private static UvData uv(JsonElement value) {
        if (value == null || value.isJsonNull()) return new UvData(0, 0, Map.of());
        if (value.isJsonArray()) {
            JsonArray array = value.getAsJsonArray();
            return new UvData(array.size() > 0 ? array.get(0).getAsInt() : 0,
                    array.size() > 1 ? array.get(1).getAsInt() : 0, Map.of());
        }
        if (!value.isJsonObject()) throw new IllegalArgumentException("Cube UV must be an array or face object");
        Map<String, GeometryAsset.FaceUv> faces = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : value.getAsJsonObject().entrySet()) {
            JsonObject face = entry.getValue().getAsJsonObject();
            int[] coordinate = pair(face.get("uv"), "face uv");
            int[] dimensions = pair(face.get("uv_size"), "face uv_size");
            faces.put(entry.getKey(), new GeometryAsset.FaceUv(coordinate[0], coordinate[1],
                    dimensions[0], dimensions[1]));
        }
        return new UvData(0, 0, faces);
    }

    private static int[] pair(JsonElement value, String field) {
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().size() != 2) {
            throw new IllegalArgumentException(field + " must contain exactly 2 numbers");
        }
        JsonArray array = value.getAsJsonArray();
        return new int[] {array.get(0).getAsInt(), array.get(1).getAsInt()};
    }

    private static GeometryAsset.Vector3 vector(JsonObject object, String key, GeometryAsset.Vector3 fallback) {
        JsonElement value = object.get(key);
        if (value == null || !value.isJsonArray()) return fallback;
        JsonArray array = value.getAsJsonArray();
        if (array.size() != 3) throw new IllegalArgumentException(key + " must contain exactly 3 numbers");
        double x = array.get(0).getAsDouble();
        double y = array.get(1).getAsDouble();
        double z = array.get(2).getAsDouble();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException(key + " values must be finite");
        }
        return new GeometryAsset.Vector3(x, y, z);
    }

    private static String requiredString(JsonObject object, String key) {
        String value = optionalString(object, key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required string: " + key);
        return value;
    }

    private static String optionalString(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private static double number(JsonObject object, String key, double fallback) {
        JsonElement value = object.get(key);
        double result = value == null || value.isJsonNull() ? fallback : value.getAsDouble();
        if (!Double.isFinite(result)) {
            throw new IllegalArgumentException(key + " must be finite");
        }
        return result;
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? fallback : value.getAsBoolean();
    }

    private static void validateParents(List<GeometryAsset.Bone> bones) {
        Map<String, GeometryAsset.Bone> byName = new LinkedHashMap<>();
        for (GeometryAsset.Bone bone : bones) {
            if (byName.putIfAbsent(bone.name(), bone) != null) {
                throw new IllegalArgumentException("Duplicate geometry bone: " + bone.name());
            }
        }
        for (GeometryAsset.Bone bone : bones) {
            if (bone.parent() != null && !byName.containsKey(bone.parent())) {
                throw new IllegalArgumentException("Unknown parent '" + bone.parent() + "' for bone '" + bone.name() + "'");
            }
        }
        Map<String, Integer> visitState = new LinkedHashMap<>();
        for (GeometryAsset.Bone bone : bones) {
            validateAcyclicParentChain(bone, byName, visitState);
        }
    }

    private static void validateAcyclicParentChain(GeometryAsset.Bone bone,
                                                   Map<String, GeometryAsset.Bone> byName,
                                                   Map<String, Integer> visitState) {
        int state = visitState.getOrDefault(bone.name(), 0);
        if (state == 2) return;
        if (state == 1) {
            throw new IllegalArgumentException("Bone hierarchy contains a parent cycle at '" + bone.name() + "'");
        }
        visitState.put(bone.name(), 1);
        if (bone.parent() != null) {
            validateAcyclicParentChain(byName.get(bone.parent()), byName, visitState);
        }
        visitState.put(bone.name(), 2);
    }
}
