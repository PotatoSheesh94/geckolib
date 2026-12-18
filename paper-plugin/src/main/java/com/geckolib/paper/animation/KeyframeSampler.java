package com.geckolib.paper.animation;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * Evaluates Bedrock-format vector channels on the server.
 * Supports constant vectors, timestamp maps, linear/step interpolation, and GeckoLib easing curves.
 */
public final class KeyframeSampler {
    public enum Interpolation {
        LINEAR, STEP, EASING, CATMULL_ROM
    }

    private record Point(double time, Vector3 pre, Vector3 post, Interpolation interpolation,
                         String easing, Double easingArgument) {}

    public Vector3 sample(JsonElement channel, double time, Vector3 fallback) {
        if (channel == null || channel.isJsonNull()) return fallback;
        if (!Double.isFinite(time)) throw new IllegalArgumentException("Animation time must be finite");
        if (channel.isJsonArray()) return vector(channel.getAsJsonArray());
        if (!channel.isJsonObject()) throw new IllegalArgumentException("Animation channel must be an array or object");

        JsonObject object = channel.getAsJsonObject();
        if (isVectorObject(object)) {
            return new Vector3(number(object, "x"), number(object, "y"), number(object, "z"));
        }

        List<Point> points = new ArrayList<>();
        for (Map.Entry<String, JsonElement> entry : object.entrySet()) {
            double timestamp;
            try {
                timestamp = Double.parseDouble(entry.getKey());
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Invalid animation keyframe timestamp: " + entry.getKey(), exception);
            }
            if (!Double.isFinite(timestamp) || timestamp < 0) {
                throw new IllegalArgumentException("Keyframe timestamp must be finite and non-negative");
            }
            points.add(parsePoint(entry.getValue(), timestamp));
        }
        if (points.isEmpty()) return fallback;
        points.sort(Comparator.comparingDouble(Point::time));

        Point first = points.get(0);
        if (time < first.time()) return first.pre();
        if (time == first.time()) return first.post();
        for (int i = 1; i < points.size(); i++) {
            Point next = points.get(i);
            Point previous = points.get(i - 1);
            if (time == next.time()) return next.post();
            if (time < next.time()) {
                if (previous.interpolation() == Interpolation.STEP) return previous.post();
                double alpha = (time - previous.time()) / (next.time() - previous.time());
                if (previous.interpolation() == Interpolation.EASING && previous.easing() != null) {
                    alpha = EasingFunctions.apply(previous.easing(), alpha, previous.easingArgument());
                }
                if (previous.interpolation() == Interpolation.CATMULL_ROM) {
                    Vector3 before = points.get(Math.max(0, i - 2)).post();
                    Vector3 after = points.get(Math.min(points.size() - 1, i + 1)).pre();
                    return catmullRom(before, previous.post(), next.pre(), after, alpha);
                }
                return Vector3.lerp(previous.post(), next.pre(), alpha);
            }
        }
        return points.get(points.size() - 1).post();
    }

    private static Point parsePoint(JsonElement source, double timestamp) {
        if (source == null || source.isJsonNull()) {
            throw new IllegalArgumentException("Animation keyframe cannot be null");
        }
        if (!source.isJsonObject()) {
            Vector3 value = vector(source);
            return new Point(timestamp, value, value, Interpolation.LINEAR, null, null);
        }

        JsonObject keyframe = source.getAsJsonObject();
        if (isVectorObject(keyframe)) {
            Vector3 value = vector(keyframe);
            return new Point(timestamp, value, value, Interpolation.LINEAR, null, null);
        }

        Interpolation mode = keyframe.has("lerp_mode") || keyframe.has("easing")
                ? interpolation(keyframe) : Interpolation.LINEAR;
        String easing = string(keyframe, "easing");
        Double argument = firstNumber(keyframe.get("easingArgs"));
        JsonElement vector = keyframe.get("vector");
        JsonElement preElement = keyframe.get("pre");
        JsonElement postElement = keyframe.get("post");

        JsonElement shared = vector != null && !vector.isJsonNull() ? vector : null;
        if (preElement == null || preElement.isJsonNull()) preElement = shared != null ? shared : postElement;
        if (postElement == null || postElement.isJsonNull()) postElement = shared != null ? shared : preElement;
        if (preElement == null || preElement.isJsonNull() || postElement == null || postElement.isJsonNull()) {
            throw new IllegalArgumentException("Keyframe must contain a vector, pre, or post value");
        }
        return new Point(timestamp, nestedVector(preElement), nestedVector(postElement), mode, easing, argument);
    }

    private static Vector3 nestedVector(JsonElement value) {
        if (value != null && value.isJsonObject() && value.getAsJsonObject().has("vector")) {
            return vector(value.getAsJsonObject().get("vector"));
        }
        return vector(value);
    }

    private static Interpolation interpolation(JsonObject keyframe) {
        JsonElement mode = keyframe.get("lerp_mode");
        if (mode == null || mode.isJsonNull()) {
            return keyframe.has("easing") ? Interpolation.EASING : Interpolation.LINEAR;
        }
        return switch (mode.getAsString().toLowerCase()) {
            case "step" -> Interpolation.STEP;
            case "linear" -> Interpolation.LINEAR;
            case "catmullrom", "catmull_rom", "catmull-rom" -> Interpolation.CATMULL_ROM;
            default -> throw new IllegalArgumentException("Unsupported keyframe interpolation: " + mode.getAsString());
        };
    }

    private static Vector3 catmullRom(Vector3 p0, Vector3 p1, Vector3 p2, Vector3 p3, double t) {
        double t2 = t * t;
        double t3 = t2 * t;
        return new Vector3(
                catmullComponent(p0.x(), p1.x(), p2.x(), p3.x(), t, t2, t3),
                catmullComponent(p0.y(), p1.y(), p2.y(), p3.y(), t, t2, t3),
                catmullComponent(p0.z(), p1.z(), p2.z(), p3.z(), t, t2, t3));
    }

    private static double catmullComponent(double p0, double p1, double p2, double p3,
                                           double t, double t2, double t3) {
        return 0.5 * (2 * p1 + (-p0 + p2) * t
                + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t2
                + (-p0 + 3 * p1 - 3 * p2 + p3) * t3);
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value == null || value.isJsonNull() ? null : value.getAsString();
    }

    private static Double firstNumber(JsonElement value) {
        if (value == null || value.isJsonNull()) return null;
        if (value.isJsonArray() && !value.getAsJsonArray().isEmpty()) {
            return value.getAsJsonArray().get(0).getAsDouble();
        }
        if (value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) return value.getAsDouble();
        return null;
    }

    private static boolean isVectorObject(JsonObject object) {
        return object.has("x") && object.has("y") && object.has("z");
    }

    private static double number(JsonObject object, String key) {
        double value = object.get(key).getAsDouble();
        if (!Double.isFinite(value)) throw new IllegalArgumentException("Vector component must be finite");
        return value;
    }

    private static Vector3 vector(JsonElement value) {
        if (value == null || value.isJsonNull()) throw new IllegalArgumentException("Missing keyframe vector value");
        if (value.isJsonArray()) return vector(value.getAsJsonArray());
        if (value.isJsonObject() && isVectorObject(value.getAsJsonObject())) {
            JsonObject object = value.getAsJsonObject();
            return new Vector3(number(object, "x"), number(object, "y"), number(object, "z"));
        }
        throw new IllegalArgumentException("Keyframe value must be a three-component vector");
    }

    private static Vector3 vector(JsonArray array) {
        if (array.size() == 1) {
            double value = array.get(0).getAsDouble();
            if (!Double.isFinite(value)) throw new IllegalArgumentException("Vector component must be finite");
            return new Vector3(value, value, value);
        }
        if (array.size() != 3) throw new IllegalArgumentException("Keyframe vector must contain one or three numbers");
        double x = array.get(0).getAsDouble();
        double y = array.get(1).getAsDouble();
        double z = array.get(2).getAsDouble();
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Keyframe vector components must be finite");
        }
        return new Vector3(x, y, z);
    }
}
