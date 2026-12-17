package com.geckolib.paper.animation;

/** Evaluated local and world-space pose for one model bone. */
public record BonePose(Vector3 localPosition, Vector3 localRotationDegrees, Vector3 localScale,
                       Vector3 worldPosition, Quaternion worldRotation, Vector3 worldScale) {}
