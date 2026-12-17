package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class EasingFunctionsTest {
    @Test
    void linearPreservesProgress() {
        assertEquals(0.35, EasingFunctions.apply("linear", 0.35, null), 0.000001);
    }

    @Test
    void easeInQuadAcceleratesFromZero() {
        assertEquals(0.25, EasingFunctions.apply("easeInQuad", 0.5, null), 0.000001);
    }

    @Test
    void easeOutBounceEndsAtOne() {
        assertEquals(1, EasingFunctions.apply("easeOutBounce", 1, null), 0.000001);
    }

    @Test
    void rejectsUnknownEasingNames() {
        assertThrows(IllegalArgumentException.class,
                () -> EasingFunctions.apply("notAnEasing", 0.5, null));
    }
}
