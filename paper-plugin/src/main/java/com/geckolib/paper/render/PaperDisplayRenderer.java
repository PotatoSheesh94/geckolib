package com.geckolib.paper.render;

import com.geckolib.paper.animation.BonePose;
import com.geckolib.paper.animation.Quaternion;
import com.geckolib.paper.animation.Vector3;
import com.geckolib.paper.asset.GeometryAsset;
import com.geckolib.paper.asset.BedrockResourcePackGenerator.GeneratedCubeModel;
import io.papermc.paper.datacomponent.DataComponentTypes;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Server-side display-entity renderer for a resource-pack-backed cube model.
 *
 * <p>The supplied item model must render a unit cube centered on its item origin.
 * Geometry dimensions and bone transforms are applied by the display transformation.
 * One ItemDisplay is created for each geometry cube.</p>
 */
public final class PaperDisplayRenderer implements AutoCloseable {
    private static final float PIXELS_PER_BLOCK = 16.0f;

    private final World world;
    private final Location anchor;
    private final List<CubeDisplay> displays = new ArrayList<>();
    private boolean closed;

    /**
     * @param anchor world-space origin of the model, in block coordinates
     * @param geometry parsed Bedrock geometry
     * @param itemModels supplies the resource-pack-backed item model for each cube
     */
    public PaperDisplayRenderer(Location anchor, GeometryAsset geometry,
                                List<GeneratedCubeModel> generatedModels, Material baseMaterial) {
        this(anchor, geometry, generatedItemModels(generatedModels, baseMaterial));
    }

    /**
     * Creates item stacks using Paper's item_model data component for every generated cube.
     * The generated item definition identifier (namespace:path) is applied directly.
     */
    private static Function<CubeReference, ItemStack> generatedItemModels(
            List<GeneratedCubeModel> generatedModels, Material baseMaterial) {
        Objects.requireNonNull(generatedModels, "generatedModels");
        Objects.requireNonNull(baseMaterial, "baseMaterial");
        Map<CubeKey, ItemStack> items = new java.util.HashMap<>();
        for (GeneratedCubeModel generated : generatedModels) {
            NamespacedKey itemModel = NamespacedKey.fromString(generated.itemModelId());
            if (itemModel == null) {
                throw new IllegalArgumentException("Invalid generated item model identifier: "
                        + generated.itemModelId());
            }
            CubeKey key = new CubeKey(generated.boneName(), generated.cubeIndex());
            ItemStack item = ItemStack.of(baseMaterial);
            item.setData(DataComponentTypes.ITEM_MODEL, itemModel);
            if (items.putIfAbsent(key, item) != null) {
                throw new IllegalArgumentException("Duplicate generated model for " + key);
            }
        }
        Map<CubeKey, ItemStack> immutableItems = Map.copyOf(items);
        return cube -> {
            ItemStack item = immutableItems.get(new CubeKey(cube.boneName(), cube.cubeIndex()));
            if (item == null) {
                throw new IllegalArgumentException("Missing generated item model for "
                        + cube.boneName() + " cube " + cube.cubeIndex());
            }
            return item.clone();
        };
    }

    private record CubeKey(String boneName, int cubeIndex) {}

    public PaperDisplayRenderer(Location anchor, GeometryAsset geometry,
                                Function<CubeReference, ItemStack> itemModels) {
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(geometry, "geometry");
        Objects.requireNonNull(itemModels, "itemModels");
        if (anchor.getWorld() == null) throw new IllegalArgumentException("Anchor must belong to a world");
        requireMainThread();
        this.world = anchor.getWorld();
        this.anchor = anchor.clone();

        try {
            for (GeometryAsset.Bone bone : geometry.bones()) {
                for (int cubeIndex = 0; cubeIndex < bone.cubes().size(); cubeIndex++) {
                    CubeReference reference = new CubeReference(bone.name(), cubeIndex, bone.cubes().get(cubeIndex));
                    ItemStack item = Objects.requireNonNull(itemModels.apply(reference),
                            "No item model supplied for " + bone.name() + " cube " + cubeIndex);
                    ItemDisplay display = this.world.spawn(this.anchor, ItemDisplay.class, entity -> {
                        entity.setItemStack(item.clone());
                        entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                        entity.setBillboard(Display.Billboard.FIXED);
                        entity.setInterpolationDuration(0);
                        entity.setTeleportDuration(0);
                        entity.setPersistent(false);
                    });
                    this.displays.add(new CubeDisplay(bone, reference.cube(), display));
                }
            }
        } catch (RuntimeException exception) {
            close();
            throw exception;
        }
    }

    /** Applies a complete server-evaluated pose map. Call on the Paper main thread. */
    public void apply(Map<String, BonePose> poses) {
        ensureOpen();
        requireMainThread();
        for (CubeDisplay cubeDisplay : this.displays) {
            BonePose pose = poses.get(cubeDisplay.bone().name());
            if (pose == null) {
                throw new IllegalArgumentException("Missing evaluated pose for bone " + cubeDisplay.bone().name());
            }
            cubeDisplay.display().setTransformation(transformation(cubeDisplay.bone(), cubeDisplay.cube(), pose));
        }
    }

    /** Returns the number of cube display entities owned by this renderer. */
    public int cubeCount() {
        return this.displays.size();
    }

    /** Removes every display entity created by this renderer. Safe to call more than once. */
    @Override
    public void close() {
        if (this.closed) return;
        requireMainThread();
        this.closed = true;
        for (CubeDisplay cubeDisplay : this.displays) {
            if (cubeDisplay.display().isValid()) cubeDisplay.display().remove();
        }
        this.displays.clear();
    }

    private void ensureOpen() {
        if (this.closed) throw new IllegalStateException("Display renderer is closed");
    }

    private static void requireMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Display entities must be managed on the Paper main thread");
        }
    }

    private static Transformation transformation(GeometryAsset.Bone bone, GeometryAsset.Cube cube,
                                                 BonePose pose) {
        Vector3 bonePivot = vector(bone.pivot());
        Vector3 cubePivot = cube.pivot() == null ? bonePivot : vector(cube.pivot());
        Vector3 inflate = new Vector3(cube.inflate(), cube.inflate(), cube.inflate());
        Vector3 cubeOrigin = subtract(vector(cube.origin()), inflate);
        Vector3 cubeSize = add(vector(cube.size()), multiply(inflate, 2));
        Vector3 cubeCenter = add(cubeOrigin, multiply(cubeSize, 0.5));
        Vector3 cubeLocalOffset = add(subtract(cubePivot, bonePivot),
                cubeRotation(cube).rotate(subtract(cubeCenter, cubePivot)));
        Vector3 scaledOffset = multiply(cubeLocalOffset, pose.worldScale());
        Vector3 worldOffset = add(pose.worldPosition(), pose.worldRotation().rotate(scaledOffset));
        Vector3 translation = multiply(worldOffset, 1.0 / PIXELS_PER_BLOCK);

        Vector3 scale = multiply(multiply(cubeSize, pose.worldScale()), 1.0 / PIXELS_PER_BLOCK);
        Quaternion rotation = pose.worldRotation().multiply(cubeRotation(cube)).normalized();

        return new Transformation(
                new Vector3f((float) translation.x(), (float) translation.y(), (float) translation.z()),
                quaternion(rotation),
                new Vector3f((float) scale.x(), (float) scale.y(), (float) scale.z()),
                new Quaternionf());
    }

    private static Quaternion cubeRotation(GeometryAsset.Cube cube) {
        return cube.rotation() == null ? Quaternion.identity()
                : Quaternion.fromEulerDegrees(vector(cube.rotation()));
    }

    private static Quaternionf quaternion(Quaternion value) {
        return new Quaternionf((float) value.x(), (float) value.y(),
                (float) value.z(), (float) value.w());
    }

    private static Vector3 vector(GeometryAsset.Vector3 value) {
        return value == null ? Vector3.zero() : new Vector3(value.x(), value.y(), value.z());
    }

    private static Vector3 add(Vector3 a, Vector3 b) {
        return new Vector3(a.x() + b.x(), a.y() + b.y(), a.z() + b.z());
    }

    private static Vector3 subtract(Vector3 a, Vector3 b) {
        return new Vector3(a.x() - b.x(), a.y() - b.y(), a.z() - b.z());
    }

    private static Vector3 multiply(Vector3 value, double factor) {
        return new Vector3(value.x() * factor, value.y() * factor, value.z() * factor);
    }

    private static Vector3 multiply(Vector3 a, Vector3 b) {
        return new Vector3(a.x() * b.x(), a.y() * b.y(), a.z() * b.z());
    }

    /** Identifies one cube within a geometry bone. */
    public record CubeReference(String boneName, int cubeIndex, GeometryAsset.Cube cube) {}

    private record CubeDisplay(GeometryAsset.Bone bone, GeometryAsset.Cube cube, ItemDisplay display) {}
}