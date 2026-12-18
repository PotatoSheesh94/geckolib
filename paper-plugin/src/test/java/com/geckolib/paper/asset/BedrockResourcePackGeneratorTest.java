package com.geckolib.paper.asset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BedrockResourcePackGeneratorTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void generatesItemModelsDefinitionsTextureAndMetadata() throws Exception {
        GeometryAsset.Cube cube = new GeometryAsset.Cube(
                new GeometryAsset.Vector3(-2, 0, -2),
                new GeometryAsset.Vector3(4, 8, 4), 0, false, 0, 0,
                new GeometryAsset.Vector3(0, 4, 0), new GeometryAsset.Vector3(0, 0, 0), java.util.Map.of());
        GeometryAsset geometry = new GeometryAsset("geometry.test", 64, 32, 0, 0,
                List.of(new GeometryAsset.Bone("body", null,
                        new GeometryAsset.Vector3(0, 4, 0), new GeometryAsset.Vector3(0, 0, 0),
                        false, List.of(cube))));
        byte[] pngHeader = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAC0lEQVR4nGNgAAIAAAUAAXpeqz8AAAAASUVORK5CYII=");
        Path output = temporaryDirectory.resolve("generated-pack.zip");

        List<BedrockResourcePackGenerator.GeneratedCubeModel> models =
                new BedrockResourcePackGenerator().generate(
                        geometry, "test", "models/robot", pngHeader, 99, output);

        assertEquals(1, models.size());
        assertEquals("test:item/models/robot/body_0", models.get(0).modelId());
        assertEquals("test:models/robot/body_0", models.get(0).itemModelId());
        assertTrue(Files.size(output) > 0);

        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(Files.readAllBytes(output)))) {
            java.util.Set<String> names = new java.util.HashSet<>();
            java.util.zip.ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) names.add(entry.getName());
            assertTrue(names.contains("pack.mcmeta"));
            assertTrue(names.contains("assets/test/textures/entity/models/robot.png"));
            assertTrue(names.contains("assets/test/models/item/models/robot/body_0.json"));
            assertTrue(names.contains("assets/test/items/models/robot/body_0.json"));
        }
    }

    @Test
    void rejectsBoneNamesThatCollapseToTheSameResourcePath() {
        GeometryAsset.Cube cube = new GeometryAsset.Cube(
                new GeometryAsset.Vector3(0, 0, 0), new GeometryAsset.Vector3(2, 2, 2),
                0, false, 0, 0, null, null, java.util.Map.of());
        GeometryAsset geometry = new GeometryAsset("geometry.collision", 64, 64, 0, 0,
                List.of(
                        new GeometryAsset.Bone("arm!", null, null, null, false, List.of(cube)),
                        new GeometryAsset.Bone("arm?", null, null, null, false, List.of(cube))
                ));
        byte[] pngHeader = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAC0lEQVR4nGNgAAIAAAUAAXpeqz8AAAAASUVORK5CYII=");

        assertThrows(IllegalArgumentException.class, () ->
                new BedrockResourcePackGenerator().generate(geometry, "test", "models/collision",
                        pngHeader, 99, temporaryDirectory.resolve("collision.zip")));
    }

    @Test
    void rejectsPngSignatureWithoutValidImageData() {
        GeometryAsset geometry = new GeometryAsset("geometry.empty", 64, 64, 0, 0, List.of());
        byte[] signatureOnly = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};
        assertThrows(IllegalArgumentException.class, () ->
                new BedrockResourcePackGenerator().generate(geometry, "test", "empty",
                        signatureOnly, 99, temporaryDirectory.resolve("signature-only.zip")));
    }

    @Test
    void rejectsNonPngTexture() {
        GeometryAsset geometry = new GeometryAsset("geometry.empty", 64, 64, 0, 0, List.of());
        assertThrows(IllegalArgumentException.class, () ->
                new BedrockResourcePackGenerator().generate(geometry, "test", "empty",
                        new byte[] {1, 2, 3}, 99, temporaryDirectory.resolve("bad.zip")));
    }

    @Test
    void rejectsUnsafeResourcePath() {
        GeometryAsset geometry = new GeometryAsset("geometry.empty", 64, 64, 0, 0, List.of());
        byte[] pngHeader = java.util.Base64.getDecoder().decode("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAAC0lEQVR4nGNgAAIAAAUAAXpeqz8AAAAASUVORK5CYII=");
        assertThrows(IllegalArgumentException.class, () ->
                new BedrockResourcePackGenerator().generate(geometry, "test", "../escape",
                        pngHeader, 99, temporaryDirectory.resolve("bad.zip")));
    }
}
