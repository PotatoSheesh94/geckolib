package com.geckolib.paper.animation;

import java.util.Locale;

/** Named easing curves used by GeckoLib animation keyframes. */
public final class EasingFunctions {
    private EasingFunctions() {}

    public static double apply(String name, double progress, Double argument) {
        double t = Math.max(0, Math.min(1, progress));
        String easing = name == null ? "linear" : name.replace("_", "").replace("-", "").toLowerCase(Locale.ROOT);
        double n = argument == null ? 1.70158 : argument;
        return switch (easing) {
            case "linear", "none" -> t;
            case "step" -> {
                int steps = argument == null ? 2 : Math.max(2, argument.intValue());
                yield Math.floor(t * steps) / steps;
            }
            case "easeinsine" -> 1 - Math.cos(t * Math.PI / 2);
            case "easeoutsine" -> Math.sin(t * Math.PI / 2);
            case "easeinoutsine" -> -(Math.cos(Math.PI * t) - 1) / 2;
            case "easeinquad" -> t * t;
            case "easeoutquad" -> 1 - (1 - t) * (1 - t);
            case "easeinoutquad" -> t < 0.5 ? 2 * t * t : 1 - Math.pow(-2 * t + 2, 2) / 2;
            case "easeincubic" -> t * t * t;
            case "easeoutcubic" -> 1 - Math.pow(1 - t, 3);
            case "easeinoutcubic" -> t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
            case "easeinquart" -> Math.pow(t, 4);
            case "easeoutquart" -> 1 - Math.pow(1 - t, 4);
            case "easeinoutquart" -> t < 0.5 ? 8 * Math.pow(t, 4) : 1 - Math.pow(-2 * t + 2, 4) / 2;
            case "easeinquint" -> Math.pow(t, 5);
            case "easeoutquint" -> 1 - Math.pow(1 - t, 5);
            case "easeinoutquint" -> t < 0.5 ? 16 * Math.pow(t, 5) : 1 - Math.pow(-2 * t + 2, 5) / 2;
            case "easeinexpo" -> t == 0 ? 0 : Math.pow(2, 10 * t - 10);
            case "easeoutexpo" -> t == 1 ? 1 : 1 - Math.pow(2, -10 * t);
            case "easeinoutexpo" -> t == 0 || t == 1 ? t : t < 0.5 ? Math.pow(2, 20 * t - 10) / 2 : (2 - Math.pow(2, -20 * t + 10)) / 2;
            case "easeincirc" -> 1 - Math.sqrt(1 - t * t);
            case "easeoutcirc" -> Math.sqrt(1 - Math.pow(t - 1, 2));
            case "easeinoutcirc" -> t < 0.5 ? (1 - Math.sqrt(1 - Math.pow(2 * t, 2))) / 2 : (Math.sqrt(1 - Math.pow(-2 * t + 2, 2)) + 1) / 2;
            case "easeinback" -> (n + 1) * t * t * t - n * t * t;
            case "easeoutback" -> 1 + (n + 1) * Math.pow(t - 1, 3) + n * Math.pow(t - 1, 2);
            case "easeinoutback" -> {
                double c = n * 1.525;
                yield t < 0.5 ? Math.pow(2 * t, 2) * ((c + 1) * 2 * t - c) / 2
                        : (Math.pow(2 * t - 2, 2) * ((c + 1) * (t * 2 - 2) + c) + 2) / 2;
            }
            case "easeinelastic" -> t == 0 || t == 1 ? t : -Math.pow(2, 10 * t - 10) * Math.sin((t * 10 - 10.75) * (2 * Math.PI / 3));
            case "easeoutelastic" -> t == 0 || t == 1 ? t : Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI / 3)) + 1;
            case "easeinoutelastic" -> {
                if (t == 0 || t == 1) yield t;
                yield t < 0.5 ? -(Math.pow(2, 20 * t - 10) * Math.sin((20 * t - 11.125) * (2 * Math.PI / 4.5))) / 2
                        : Math.pow(2, -20 * t + 10) * Math.sin((20 * t - 11.125) * (2 * Math.PI / 4.5)) / 2 + 1;
            }
            case "easeoutbounce" -> bounceOut(t);
            case "easeinbounce" -> 1 - bounceOut(1 - t);
            case "easeinoutbounce" -> t < 0.5 ? (1 - bounceOut(1 - 2 * t)) / 2 : (1 + bounceOut(2 * t - 1)) / 2;
            default -> throw new IllegalArgumentException("Unknown easing function: " + name);
        };
    }

    private static double bounceOut(double t) {
        double n = 7.5625;
        double d = 2.75;
        if (t < 1 / d) return n * t * t;
        if (t < 2 / d) { t -= 1.5 / d; return n * t * t + 0.75; }
        if (t < 2.5 / d) { t -= 2.25 / d; return n * t * t + 0.9375; }
        t -= 2.625 / d;
        return n * t * t + 0.984375;
    }
}
