package com.geckolib.paper;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;

class PaperAnimationControllerCallbackTest {
    @Test
    void callbackFailureRunsControllerCleanupAndPreservesOriginalException() {
        IllegalStateException failure = new IllegalStateException("callback failed");
        AtomicBoolean cleanedUp = new AtomicBoolean();

        IllegalStateException thrown = assertThrows(IllegalStateException.class,
                () -> PaperAnimationController.runGuarded(() -> {
                    throw failure;
                }, () -> cleanedUp.set(true)));

        assertSame(failure, thrown);
        assertTrue(cleanedUp.get());
    }

    @Test
    void cleanupFailureIsSuppressedWithoutReplacingCallbackFailure() {
        IllegalArgumentException failure = new IllegalArgumentException("callback failed");
        IllegalStateException cleanupFailure = new IllegalStateException("cleanup failed");

        IllegalArgumentException thrown = assertThrows(IllegalArgumentException.class,
                () -> PaperAnimationController.runGuarded(() -> {
                    throw failure;
                }, () -> {
                    throw cleanupFailure;
                }));

        assertSame(failure, thrown);
        assertSame(cleanupFailure, thrown.getSuppressed()[0]);
    }
}
