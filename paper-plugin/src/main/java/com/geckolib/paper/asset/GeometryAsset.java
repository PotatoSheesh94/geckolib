package com.geckolib.paper.asset;

import java.util.List;

/** Immutable representation of a Bedrock-format GeckoLib geometry asset. */
public record GeometryAsset(String identifier, double textureWidth, double textureHeight,
                            double visibleBoundsWidth, double visibleBoundsHeight,
                            List<Bone> bones) {
    public GeometryAsset {
        bones = List.copyOf(bones);
    }

    public record Vector3(double x, double y, double z) {}

    public record Cube(Vector3 origin, Vector3 size, double inflate, boolean mirror,
                       int uvU, int uvV, Vector3 pivot, Vector3 rotation) {}

    public record Bone(String name, String parent, Vector3 pivot, Vector3 rotation,
                       boolean mirror, List<Cube> cubes) {
        public Bone {
            cubes = List.copyOf(cubes);
        }
    }
}
