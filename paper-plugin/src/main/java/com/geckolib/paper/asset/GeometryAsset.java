package com.geckolib.paper.asset;

import java.util.List;
import java.util.Map;

/** Immutable representation of a Bedrock-format GeckoLib geometry asset. */
public record GeometryAsset(String identifier, double textureWidth, double textureHeight,
                            double visibleBoundsWidth, double visibleBoundsHeight,
                            List<Bone> bones) {
    public GeometryAsset {
        bones = List.copyOf(bones);
    }

    public record Vector3(double x, double y, double z) {}

    public record FaceUv(int u, int v, int width, int height) {}

    public record Locator(Vector3 offset, Vector3 rotation) {}

    public record Cube(Vector3 origin, Vector3 size, double inflate, boolean mirror,
                       int uvU, int uvV, Vector3 pivot, Vector3 rotation,
                       Map<String, FaceUv> faceUvs) {
        public Cube {
            faceUvs = Map.copyOf(faceUvs);
        }
    }

    public record Bone(String name, String parent, Vector3 pivot, Vector3 rotation,
                       boolean mirror, List<Cube> cubes, Map<String, Locator> locators) {
        public Bone {
            cubes = List.copyOf(cubes);
            locators = Map.copyOf(locators);
        }

        /** Backwards-compatible constructor for geometry without locators. */
        public Bone(String name, String parent, Vector3 pivot, Vector3 rotation,
                    boolean mirror, List<Cube> cubes) {
            this(name, parent, pivot, rotation, mirror, cubes, Map.of());
        }
    }
}
