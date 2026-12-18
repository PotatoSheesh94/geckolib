package com.geckolib.paper.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.StringReader;
import org.junit.jupiter.api.Test;

class BedrockAssetLoaderTest {
    private final BedrockAssetLoader loader = new BedrockAssetLoader();

    @Test
    void readsGeometryBonesAndCubes() {
        String json = """
                {
                  "minecraft:geometry": [{
                    "description": {
                      "identifier": "geometry.test",
                      "texture_width": 64,
                      "texture_height": 32
                    },
                    "bones": [
                      {"name": "root", "pivot": [0, 0, 0]},
                      {"name": "body", "parent": "root", "pivot": [0, 12, 0],
                       "locators": {"muzzle": {"offset": [0, 2, 4], "rotation": [0, 90, 0]}},
                       "cubes": [
                         {"origin": [-2, 10, -2], "size": [4, 4, 4], "uv": [0, 0]},
                         {"origin": [-2, 10, -2], "size": [4, 4, 4],
                          "uv": {"north": {"uv": [0, 0], "uv_size": [4, 4]}}}
                       ]}
                    ]
                  }]
                }
                """;

        GeometryAsset geometry = loader.readGeometry(new StringReader(json));

        assertEquals("geometry.test", geometry.identifier());
        assertEquals(64.0, geometry.textureWidth(), 0.000001);
        assertEquals(2, geometry.bones().size());
        assertEquals("root", geometry.bones().get(1).parent());
        assertEquals(2, geometry.bones().get(1).cubes().size());
        GeometryAsset.Locator muzzle = geometry.bones().get(1).locators().get("muzzle");
        assertEquals(new GeometryAsset.Vector3(0, 2, 4), muzzle.offset());
        assertEquals(new GeometryAsset.Vector3(0, 90, 0), muzzle.rotation());
        assertEquals(0, geometry.bones().get(1).cubes().get(1).faceUvs().get("north").u());
        assertEquals(4, geometry.bones().get(1).cubes().get(1).faceUvs().get("north").width());
    }

    @Test
    void readsEveryGeometryEntryAndKeepsSingleGeometryCompatibility() {
        String json = """
                {"minecraft:geometry":[
                  {"description":{"identifier":"geometry.first","texture_width":64},
                   "bones":[{"name":"root"}]},
                  {"description":{"identifier":"geometry.second","texture_width":128,"texture_height":32},
                   "bones":[{"name":"body","parent":"root"}]}
                ]}
                """;

        java.util.List<GeometryAsset> geometries = loader.readGeometries(new StringReader(json));

        assertEquals(2, geometries.size());
        assertEquals("geometry.first", geometries.get(0).identifier());
        assertEquals("geometry.second", geometries.get(1).identifier());
        assertEquals(128.0, geometries.get(1).textureWidth(), 0.000001);
        assertEquals("root", loader.readGeometry(new StringReader(json)).bones().isEmpty()
                ? null : geometries.get(0).bones().get(0).name());
    }

    @Test
    void rejectsUnknownBoneParents() {
        String json = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.bad"},
                "bones":[{"name":"child","parent":"missing"}]}]}
                """;
        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(json)));
    }

    @Test
    void rejectsCyclicBoneParents() {
        String json = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.cycle"},
                "bones":[{"name":"first","parent":"second"},{"name":"second","parent":"first"}]}]}
                """;
        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(json)));
    }


    @Test
    void readsAndOrdersServerTimelineEvents() {
        String json = """
                {"animations":{"animation.events":{"animation_length":2,
                "sound_effects":{"0.5":{"effect":"test:shot","locator":"muzzle"}},
                "particle_effects":{"1.0":{"effect":"minecraft:smoke","locator":"barrel"}},
                "timeline":{"0.25":"reload_start","1.5":["reload_end","shell_eject"]}}}}
                """;
        AnimationAsset.Clip clip = loader.readAnimations(new StringReader(json)).clips().get("animation.events");
        assertEquals(5, clip.events().size());
        assertEquals(AnimationAsset.EventType.CUSTOM_INSTRUCTION, clip.events().get(0).type());
        assertEquals("reload_start", clip.events().get(0).value());
        assertEquals(0.5, clip.events().get(1).time(), 0.000001);
        assertEquals("muzzle", clip.events().get(1).locator());
        assertEquals(AnimationAsset.EventType.PARTICLE, clip.events().get(2).type());
        assertEquals("reload_end", clip.events().get(3).value());
        assertEquals("shell_eject", clip.events().get(4).value());
    }

    @Test
    void readsAnimationChannelsAndLoopMode() {
        String json = """
                {"animations":{"animation.test":{"animation_length":2.5,
                "loop":"hold_on_last_frame","bones":{"body":{
                "position":{"0.0":[0,0,0],"1.0":[0,2,0]},
                "rotation":{"0.0":[0,0,0]} }}}}}
                """;

        AnimationAsset asset = loader.readAnimations(new StringReader(json));
        AnimationAsset.Clip clip = asset.clips().get("animation.test");

        assertEquals(2.5, clip.lengthSeconds(), 0.000001);
        assertEquals(AnimationAsset.LoopMode.HOLD, clip.loopMode());
        assertEquals("body", clip.bones().keySet().iterator().next());
    }

    @Test
    void rejectsInvalidGeometryDimensionsAndCubeSizes() {
        String zeroTextureWidth = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.bad","texture_width":0}}]}
                """;
        String negativeCubeSize = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.bad"},
                "bones":[{"name":"root","cubes":[{"origin":[0,0,0],"size":[1,-1,1]}]}]}]}
                """;

        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(zeroTextureWidth)));
        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(negativeCubeSize)));
    }

    @Test
    void rejectsNonFiniteGeometryMetadataAndVectors() {
        String infiniteTextureWidth = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.bad","texture_width":1e309}}]}
                """;
        String infiniteBonePivot = """
                {"minecraft:geometry":[{"description":{"identifier":"geometry.bad"},
                "bones":[{"name":"root","pivot":[0,1e309,0]}]}]}
                """;

        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(infiniteTextureWidth)));
        assertThrows(IllegalArgumentException.class,
                () -> loader.readGeometry(new StringReader(infiniteBonePivot)));
    }

    @Test
    void rejectsTimelineEventsBeyondAnimationLength() {
        String json = """
                {"animations":{"animation.bad":{"animation_length":1,
                "timeline":{"1.5":"too_late"}}}}
                """;

        assertThrows(IllegalArgumentException.class,
                () -> loader.readAnimations(new StringReader(json)));
    }

    @Test
    void acceptsTimelineEventsAtAnimationEnd() {
        String json = """
                {"animations":{"animation.end":{"animation_length":1,
                "timeline":{"1.0":"end_marker"}}}}
                """;

        AnimationAsset.Clip clip = loader.readAnimations(new StringReader(json)).clips().get("animation.end");
        assertEquals(1.0, clip.events().get(0).time(), 0.000001);
        assertEquals("end_marker", clip.events().get(0).value());
    }

    @Test
    void rejectsNegativeAndNonFiniteAnimationLengths() {
        String negativeLength = """
                {"animations":{"animation.bad":{"animation_length":-1}}}
                """;
        String infiniteLength = """
                {"animations":{"animation.bad":{"animation_length":1e309}}}
                """;

        assertThrows(IllegalArgumentException.class,
                () -> loader.readAnimations(new StringReader(negativeLength)));
        assertThrows(IllegalArgumentException.class,
                () -> loader.readAnimations(new StringReader(infiniteLength)));
    }
}
