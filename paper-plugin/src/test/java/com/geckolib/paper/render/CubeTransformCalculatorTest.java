package com.geckolib.paper.render;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.Quaternion;
import com.geckolib.paper.animation.Vector3;
import com.geckolib.paper.asset.GeometryAsset;
import org.junit.jupiter.api.Test;

class CubeTransformCalculatorTest {
    private static final double EPSILON = 0.000001;

    @Test
    void convertsCenteredSixteenPixelCubeToOneBlock() {
        GeometryAsset.Bone bone = bone(new GeometryAsset.Vector3(0, 0, 0));
        GeometryAsset.Cube cube = cube(new GeometryAsset.Vector3(0, 0, 0),
                new GeometryAsset.Vector3(16, 16, 16), null, null, 0);
        BonePose pose = pose(new Vector3(0, 0, 0), Quaternion.identity(), Vector3.one());

        CubeTransformCalculator.CubeTransform result =
                CubeTransformCalculator.calculate(bone, cube, pose);

        assertVector(result.translation(), 0.5, 0.5, 0.5);
        assertVector(result.scale(), 1, 1, 1);
        assertQuaternion(result.rotation(), Quaternion.identity());
    }

    @Test
    void appliesBonePivotWorldPositionAndRotationToCubeOffset() {
        GeometryAsset.Bone bone = bone(new GeometryAsset.Vector3(0, 0, 0));
        GeometryAsset.Cube cube = cube(new GeometryAsset.Vector3(0, 0, 0),
                new GeometryAsset.Vector3(16, 16, 16), new GeometryAsset.Vector3(0, 0, 0), null, 0);
        Quaternion rotation = Quaternion.fromEulerDegrees(new Vector3(0, 90, 0));
        BonePose pose = pose(new Vector3(8, 0, 0), rotation, Vector3.one());

        CubeTransformCalculator.CubeTransform result =
                CubeTransformCalculator.calculate(bone, cube, pose);

        assertVector(result.translation(), 0.5, 0.5, -0.5);
        assertVector(result.scale(), 1, 1, 1);
        assertQuaternion(result.rotation(), rotation);
    }

    @Test
    void appliesCubePivotRotationAndInflateBeforeWorldTransform() {
        GeometryAsset.Bone bone = bone(new GeometryAsset.Vector3(0, 0, 0));
        GeometryAsset.Cube cube = cube(new GeometryAsset.Vector3(0, 0, 0),
                new GeometryAsset.Vector3(16, 16, 16), new GeometryAsset.Vector3(0, 0, 0),
                new GeometryAsset.Vector3(0, 90, 0), 1);
        BonePose pose = pose(new Vector3(0, 0, 0), Quaternion.identity(), Vector3.one());

        CubeTransformCalculator.CubeTransform result =
                CubeTransformCalculator.calculate(bone, cube, pose);

        assertVector(result.translation(), 0.5, 0.5, -0.5);
        assertVector(result.scale(), 1.125, 1.125, 1.125);
        assertQuaternion(result.rotation(), Quaternion.fromEulerDegrees(new Vector3(0, 90, 0)));
    }

    @Test
    void appliesNonUniformWorldScaleToPositionAndDimensions() {
        GeometryAsset.Bone bone = bone(new GeometryAsset.Vector3(0, 0, 0));
        GeometryAsset.Cube cube = cube(new GeometryAsset.Vector3(0, 0, 0),
                new GeometryAsset.Vector3(16, 8, 4), null, null, 0);
        BonePose pose = pose(new Vector3(16, 0, 0), Quaternion.identity(),
                new Vector3(2, 3, 4));

        CubeTransformCalculator.CubeTransform result =
                CubeTransformCalculator.calculate(bone, cube, pose);

        assertVector(result.translation(), 1, 0.75, 0.5);
        assertVector(result.scale(), 2, 1.5, 1);
    }

    private static GeometryAsset.Bone bone(GeometryAsset.Vector3 pivot) {
        return new GeometryAsset.Bone("root", null, pivot,
                new GeometryAsset.Vector3(0, 0, 0), false, java.util.List.of());
    }

    private static GeometryAsset.Cube cube(GeometryAsset.Vector3 origin, GeometryAsset.Vector3 size,
                                           GeometryAsset.Vector3 pivot, GeometryAsset.Vector3 rotation,
                                           double inflate) {
        return new GeometryAsset.Cube(origin, size, inflate, false, 0, 0,
                pivot, rotation, java.util.Map.of());
    }

    private static BonePose pose(Vector3 position, Quaternion rotation, Vector3 scale) {
        return new BonePose(Vector3.zero(), Vector3.zero(), Vector3.one(),
                position, rotation, scale);
    }

    private static void assertVector(Vector3 actual, double x, double y, double z) {
        assertEquals(x, actual.x(), EPSILON);
        assertEquals(y, actual.y(), EPSILON);
        assertEquals(z, actual.z(), EPSILON);
    }

    private static void assertQuaternion(Quaternion actual, Quaternion expected) {
        Quaternion a = actual.normalized();
        Quaternion e = expected.normalized();
        double dot = a.x() * e.x() + a.y() * e.y() + a.z() * e.z() + a.w() * e.w();
        assertEquals(1, Math.abs(dot), EPSILON);
    }
}
