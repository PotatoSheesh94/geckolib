package com.geckolib.paper.asset;

import java.util.List;
import java.util.Map;

/** Immutable representation of a Bedrock-format GeckoLib geometry asset. */
public record GeometryAsset(String identifier, double textureWidth, double textureHeight,
                            double visibleBoundsWidth, double visibleBoundsHeight,
                            List<Bone> bones) {
    public GeometryAsset {
        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException("Geometry identifier is required");
        }
        requirePositiveFinite(textureWidth, "Texture width");
        requirePositiveFinite(textureHeight, "Texture height");
        requireNonNegativeFinite(visibleBoundsWidth, "Visible bounds width");
        requireNonNegativeFinite(visibleBoundsHeight, "Visible bounds height");
        if (bones == null) throw new IllegalArgumentException("Geometry bones are required");
        bones = List.copyOf(bones);
    }

    public record Vector3(double x, double y, double z) {
        public Vector3 {
            requireFinite(x, "Vector x");
            requireFinite(y, "Vector y");
            requireFinite(z, "Vector z");
        }
    }

    public record FaceUv(int u, int v, int width, int height) {}

    public record Locator(Vector3 offset, Vector3 rotation) {
        public Locator {
            if (offset == null || rotation == null) {
                throw new IllegalArgumentException("Locator offset and rotation are required");
            }
        }
    }

    public record Cube(Vector3 origin, Vector3 size, double inflate, boolean mirror,
                       int uvU, int uvV, Vector3 pivot, Vector3 rotation,
                       Map<String, FaceUv> faceUvs) {
        public Cube {
            if (origin == null || size == null || pivot == null || rotation == null) {
                throw new IllegalArgumentException("Cube origin, size, pivot, and rotation are required");
            }
            if (size.x() < 0 || size.y() < 0 || size.z() < 0) {
                throw new IllegalArgumentException("Cube dimensions must be non-negative");
            }
            requireFinite(inflate, "Cube inflate");
            if (faceUvs == null) throw new IllegalArgumentException("Cube face UV map is required");
            faceUvs = Map.copyOf(faceUvs);
        }
    }

    public record Bone(String name, String parent, Vector3 pivot, Vector3 rotation,
                       boolean mirror, List<Cube> cubes, Map<String, Locator> locators) {
        public Bone {
            if (name == null || name.isBlank()) throw new IllegalArgumentException("Bone name is required");
            if (parent != null && parent.isBlank()) throw new IllegalArgumentException("Bone parent cannot be blank");
            if (pivot == null || rotation == null) throw new IllegalArgumentException("Bone pivot and rotation are required");
            if (cubes == null || locators == null) {
                throw new IllegalArgumentException("Bone cubes and locators are required");
            }
            cubes = List.copyOf(cubes);
            locators = Map.copyOf(locators);
        }

        /** Backwards-compatible constructor for geometry without locators. */
        public Bone(String name, String parent, Vector3 pivot, Vector3 rotation,
                    boolean mirror, List<Cube> cubes) {
            this(name, parent, pivot, rotation, mirror, cubes, Map.of());
        }
    }

    private static void requirePositiveFinite(double value, String field) {
        requireFinite(value, field);
        if (value <= 0) throw new IllegalArgumentException(field + " must be greater than zero");
    }

    private static void requireNonNegativeFinite(double value, String field) {
        requireFinite(value, field);
        if (value < 0) throw new IllegalArgumentException(field + " must be non-negative");
    }

    private static void requireFinite(double value, String field) {
        if (!Double.isFinite(value)) throw new IllegalArgumentException(field + " must be finite");
    }
}
