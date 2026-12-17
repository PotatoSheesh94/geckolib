package com.geckolib.paper.animation;

/** Evaluated local and world-space pose for one model bone. */
public record BonePose(Vector3 localPosition, Vector3 localRotationDegrees, Vector3 localScale,
                       Vector3 worldPosition, Quaternion worldRotation, Vector3 worldScale) {
    /** Transforms a bone-local point into world-space model coordinates. */
    public Vector3 transformPoint(Vector3 localPoint) {
        Vector3 scaled = new Vector3(localPoint.x() * worldScale.x(),
                localPoint.y() * worldScale.y(), localPoint.z() * worldScale.z());
        Vector3 rotated = worldRotation.rotate(scaled);
        return new Vector3(worldPosition.x() + rotated.x(),
                worldPosition.y() + rotated.y(), worldPosition.z() + rotated.z());
    }

    /** Combines a locator's bone-local Euler rotation with this bone's world rotation. */
    public Quaternion transformRotation(Vector3 localRotationDegrees) {
        return worldRotation.multiply(Quaternion.fromEulerDegrees(localRotationDegrees)).normalized();
    }
}
