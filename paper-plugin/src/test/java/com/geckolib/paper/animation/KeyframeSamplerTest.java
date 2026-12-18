package com.geckolib.paper.animation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

class KeyframeSamplerTest {
    private final KeyframeSampler sampler = new KeyframeSampler();

    @Test
    void interpolatesVectorKeyframesLinearly() {
        var channel = JsonParser.parseString("""
                {"0.0":[0,0,0],"2.0":[4,6,8]}
                """);
        assertEquals(new Vector3(2, 3, 4), sampler.sample(channel, 1, Vector3.zero()));
    }

    @Test
    void supportsStepKeyframes() {
        var channel = JsonParser.parseString("""
                {"0.0":{"post":[1,2,3],"lerp_mode":"step"},"1.0":[9,9,9]}
                """);
        assertEquals(new Vector3(1, 2, 3), sampler.sample(channel, 0.75, Vector3.zero()));
    }

    @Test
    void appliesGeckoLibEasingToVectorKeyframes() {
        var channel = JsonParser.parseString("""
                {"0.0":{"post":[0,0,0],"easing":"easeInQuad"},"2.0":[4,4,4]}
                """);
        assertEquals(new Vector3(1, 1, 1), sampler.sample(channel, 1, Vector3.zero()));
    }

    @Test
    void interpolatesCatmullRomKeyframesWithNeighboringControlPoints() {
        var channel = JsonParser.parseString("""
                {"0.0":[0,0,0],
                 "1.0":{"post":[1,1,1],"lerp_mode":"catmullrom"},
                 "2.0":[1,1,1],
                 "3.0":[0,0,0]}
                """);
        assertEquals(new Vector3(1.125, 1.125, 1.125),
                sampler.sample(channel, 1.5, Vector3.zero()));
    }

    @Test
    void acceptsCatmullRomSpellingWithUnderscore() {
        var channel = JsonParser.parseString("""
                {"0.0":{"post":[0,0,0],"lerp_mode":"catmull_rom"},"1.0":[2,2,2]}
                """);
        assertEquals(new Vector3(1, 1, 1), sampler.sample(channel, 0.5, Vector3.zero()));
    }


    @Test
    void interpolatesBetweenNestedPostAndPreKeyframes() {
        var channel = JsonParser.parseString("""
                {"0.0":{"vector":[0,0,0],"post":{"vector":[2,0,0]}},
                 "1.0":{"pre":{"vector":[4,0,0]},"vector":[6,0,0]}}
                """);
        assertEquals(new Vector3(3, 0, 0), sampler.sample(channel, 0.5, Vector3.zero()));
    }

    @Test
    void supportsNestedKeyframeVectorsWithInheritedEasing() {
        var channel = JsonParser.parseString("""
                {"0.0":{"vector":[0,0,0],"easing":"easeInQuad",
                        "post":{"vector":[2,2,2]}},
                 "2.0":{"pre":{"vector":[4,4,4]},"vector":[6,6,6]}}
                """);
        assertEquals(new Vector3(2.5, 2.5, 2.5), sampler.sample(channel, 1, Vector3.zero()));
    }

    @Test
    void appliesPostValueAtTheExactKeyframeTimestamp() {
        var channel = JsonParser.parseString("""
                {"0.0":[0,0,0],
                 "0.5":{"pre":[1,1,1],"post":[4,4,4]},
                 "1.0":[6,6,6]}
                """);
        assertEquals(new Vector3(4, 4, 4), sampler.sample(channel, 0.5, Vector3.zero()));
        assertEquals(new Vector3(2.5, 2.5, 2.5), sampler.sample(channel, 0.25, Vector3.zero()));
        assertEquals(new Vector3(5, 5, 5), sampler.sample(channel, 0.75, Vector3.zero()));
    }

    @Test
    void acceptsUniformBedrockVectorArrays() {
        var channel = JsonParser.parseString("""
                {"0.0":[1],"1.0":[3]}
                """);
        assertEquals(new Vector3(2, 2, 2), sampler.sample(channel, 0.5, Vector3.zero()));
    }

    @Test
    void returnsFinalValueAfterLastKeyframe() {
        var channel = JsonParser.parseString("""
                {"0.0":[1,1,1],"1.0":[3,3,3]}
                """);
        assertEquals(new Vector3(3, 3, 3), sampler.sample(channel, 4, Vector3.zero()));
    }

    @Test
    void returnsFallbackForMissingChannel() {
        assertEquals(Vector3.one(), sampler.sample(null, 0.5, Vector3.one()));
    }
}
