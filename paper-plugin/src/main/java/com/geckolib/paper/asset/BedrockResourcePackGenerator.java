package com.geckolib.paper.asset;

import com.geckolib.paper.asset.GeometryAsset.Bone;
import com.geckolib.paper.asset.GeometryAsset.Cube;
import com.geckolib.paper.asset.GeometryAsset.FaceUv;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.ByteArrayInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.zip.ZipEntry;
import javax.imageio.ImageIO;
import java.util.zip.ZipOutputStream;

/**
 * Builds a Java resource pack containing one centered unit-cube item model per Bedrock cube.
 *
 * <p>The generated item models contain face UVs and reference the supplied PNG texture.
 * Geometry dimensions and animation transforms remain the responsibility of the server
 * display renderer. The caller chooses the pack format because it changes with Minecraft.</p>
 */
public final class BedrockResourcePackGenerator {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a};

    /**
     * Generates a resource-pack ZIP.
     *
     * @param geometry parsed Bedrock geometry
     * @param namespace lowercase resource location namespace
     * @param modelPath resource path prefix, for example "models/robot"
     * @param texturePng PNG bytes used by every generated cube
     * @param packFormat pack_format value matching the target client version
     * @param outputZip destination ZIP path
     * @return generated cube item model identifiers, in geometry order
     */
    public List<GeneratedCubeModel> generate(GeometryAsset geometry, String namespace,
                                             String modelPath, byte[] texturePng,
                                             int packFormat, Path outputZip) throws IOException {
        Objects.requireNonNull(geometry, "geometry");
        Objects.requireNonNull(texturePng, "texturePng");
        Objects.requireNonNull(outputZip, "outputZip");
        validateNamespace(namespace);
        validatePath(modelPath);
        if (packFormat <= 0) throw new IllegalArgumentException("packFormat must be positive");
        if (!Double.isFinite(geometry.textureWidth()) || geometry.textureWidth() <= 0
                || !Double.isFinite(geometry.textureHeight()) || geometry.textureHeight() <= 0) {
            throw new IllegalArgumentException("Geometry texture dimensions must be positive and finite");
        }
        validatePng(texturePng);

        String textureId = namespace + ":entity/" + modelPath;
        Map<String, byte[]> entries = new LinkedHashMap<>();
        JsonObject packMeta = new JsonObject();
        JsonObject pack = new JsonObject();
        pack.addProperty("pack_format", packFormat);
        pack.addProperty("description", "Generated GeckoLib Bedrock model assets");
        packMeta.add("pack", pack);
        entries.put("pack.mcmeta", bytes(GSON.toJson(packMeta)));
        entries.put("assets/" + namespace + "/textures/entity/" + modelPath + ".png", texturePng.clone());

        List<GeneratedCubeModel> generated = new ArrayList<>();
        Set<String> generatedPaths = new HashSet<>();
        for (Bone bone : geometry.bones()) {
            String bonePath = safeSegment(bone.name());
            for (int cubeIndex = 0; cubeIndex < bone.cubes().size(); cubeIndex++) {
                Cube cube = bone.cubes().get(cubeIndex);
                String cubeName = bonePath + "_" + cubeIndex;
                String itemModelPath = modelPath + "/" + cubeName;
                if (!generatedPaths.add(itemModelPath)) {
                    throw new IllegalArgumentException("Bone names produce a duplicate resource path: " + itemModelPath);
                }
                String modelId = namespace + ":item/" + itemModelPath;
                JsonObject model = createCubeModel(geometry, cube, textureId, cube.mirror() || bone.mirror());
                JsonObject itemDefinition = new JsonObject();
                JsonObject modelNode = new JsonObject();
                modelNode.addProperty("type", "minecraft:model");
                modelNode.addProperty("model", modelId);
                itemDefinition.add("model", modelNode);
                entries.put("assets/" + namespace + "/models/item/" + itemModelPath + ".json",
                        bytes(GSON.toJson(model)));
                entries.put("assets/" + namespace + "/items/" + itemModelPath + ".json",
                        bytes(GSON.toJson(itemDefinition)));
                generated.add(new GeneratedCubeModel(bone.name(), cubeIndex, modelId,
                        namespace + ":" + itemModelPath));
            }
        }

        Path parent = outputZip.toAbsolutePath().getParent();
        if (parent != null) Files.createDirectories(parent);
        try (OutputStream file = Files.newOutputStream(outputZip);
             ZipOutputStream zip = new ZipOutputStream(file)) {
            for (Map.Entry<String, byte[]> entry : entries.entrySet()) {
                zip.putNextEntry(new ZipEntry(entry.getKey()));
                zip.write(entry.getValue());
                zip.closeEntry();
            }
        }
        return List.copyOf(generated);
    }

    private static JsonObject createCubeModel(GeometryAsset geometry, Cube cube, String textureId, boolean mirrored) {
        double width = cube.size().x() + cube.inflate() * 2;
        double height = cube.size().y() + cube.inflate() * 2;
        double depth = cube.size().z() + cube.inflate() * 2;
        double u = cube.uvU();
        double v = cube.uvV();
        double tw = geometry.textureWidth();
        double th = geometry.textureHeight();

        JsonObject model = new JsonObject();
        JsonObject textures = new JsonObject();
        textures.addProperty("texture", textureId);
        model.add("textures", textures);
        JsonArray elements = new JsonArray();
        JsonObject element = new JsonObject();
        element.add("from", vector(-8, -8, -8));
        element.add("to", vector(8, 8, 8));
        JsonObject faces = new JsonObject();

        addFace(faces, "north", cube, "north", u + depth, v + depth, width, height, tw, th, mirrored);
        addFace(faces, "south", cube, "south", u + depth + width + depth, v + depth,
                width, height, tw, th, mirrored);
        addFace(faces, "west", cube, "west", u, v + depth, depth, height, tw, th, mirrored);
        addFace(faces, "east", cube, "east", u + depth + width, v + depth,
                depth, height, tw, th, mirrored);
        addFace(faces, "up", cube, "up", u + depth, v, width, depth, tw, th, mirrored);
        addFace(faces, "down", cube, "down", u + depth + width, v, width, depth, tw, th, mirrored);
        element.add("faces", faces);
        elements.add(element);
        model.add("elements", elements);
        return model;
    }

    private static void addFace(JsonObject faces, String direction, Cube cube, String uvName,
                                double defaultU, double defaultV, double defaultWidth,
                                double defaultHeight, double textureWidth, double textureHeight, boolean mirrored) {
        FaceUv explicit = cube.faceUvs().get(uvName);
        if (!cube.faceUvs().isEmpty() && explicit == null) return;
        double u = explicit == null ? defaultU : explicit.u();
        double v = explicit == null ? defaultV : explicit.v();
        double width = explicit == null ? defaultWidth : explicit.width();
        double height = explicit == null ? defaultHeight : explicit.height();
        double u1 = u * 16.0 / textureWidth;
        double u2 = (u + width) * 16.0 / textureWidth;
        double v1 = v * 16.0 / textureHeight;
        double v2 = (v + height) * 16.0 / textureHeight;
        if (mirrored) {
            double swap = u1;
            u1 = u2;
            u2 = swap;
        }
        JsonObject face = new JsonObject();
        JsonArray uv = new JsonArray();
        uv.add(u1);
        uv.add(v1);
        uv.add(u2);
        uv.add(v2);
        face.add("uv", uv);
        face.addProperty("texture", "#texture");
        faces.add(direction, face);
    }

    private static JsonArray vector(double x, double y, double z) {
        JsonArray array = new JsonArray();
        array.add(x);
        array.add(y);
        array.add(z);
        return array;
    }

    private static void validatePng(byte[] bytes) {
        if (bytes.length < PNG_SIGNATURE.length) {
            throw new IllegalArgumentException("Texture must be a valid PNG image");
        }
        for (int i = 0; i < PNG_SIGNATURE.length; i++) {
            if (bytes[i] != PNG_SIGNATURE[i]) {
                throw new IllegalArgumentException("Texture must be a valid PNG image");
            }
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes));
            if (image == null || image.getWidth() <= 0 || image.getHeight() <= 0) {
                throw new IllegalArgumentException("Texture must be a decodable PNG image");
            }
        } catch (IOException exception) {
            throw new IllegalArgumentException("Texture must be a decodable PNG image", exception);
        }
    }

    private static byte[] bytes(String value) {
        return value.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private static void validateNamespace(String namespace) {
        if (namespace == null || !namespace.matches("[a-z0-9_.-]+")) {
            throw new IllegalArgumentException("Invalid resource location namespace: " + namespace);
        }
    }

    private static void validatePath(String path) {
        if (path == null || path.isBlank() || path.startsWith("/") || path.contains("..")
                || !path.matches("[a-z0-9/._-]+")) {
            throw new IllegalArgumentException("Invalid resource path: " + path);
        }
    }

    private static String safeSegment(String value) {
        String safe = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]", "_");
        if (safe.isBlank() || safe.equals(".") || safe.equals("..")) {
            throw new IllegalArgumentException("Bone name cannot be converted to a resource path: " + value);
        }
        return safe.replace("/", "_");
    }

    /** Model and item-model identifiers produced for one geometry cube. */
    public record GeneratedCubeModel(String boneName, int cubeIndex,
                                     String modelId, String itemModelId) {}
}
