package com.ecolera.ecera.kinetic;

import com.ecolera.ecera.common.kinetic.EceraRotorDefinition;
import com.ecolera.ecera.common.kinetic.EceraRotorRegistry;
import com.ecolera.ecera.common.kinetic.RotorSpec;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Shared 3D rotor geometry, extended bounding-box calculation, and frame-rate-independent smooth
 * angular motion for all Advanced Wind &amp; Water Kinetic Generators.
 *
 * <p>Lazily bakes and caches 4-blade pitched hub meshes for any {@link EceraRotorDefinition}
 * registered in {@link EceraRotorRegistry}, without closed {@code EnumMap} coupling.
 */
public final class AdvancedRotorModel {

    public record Parts(ModelPart shaft, ModelPart wheel) {}

    private static final double HUB_OFFSET = 0.875;

    private final Map<String, Parts> partsCache = new ConcurrentHashMap<>();
    private final WeakHashMap<AdvancedKineticBlockEntity, Motion> motions = new WeakHashMap<>();

    public AdvancedRotorModel() {
        for (EceraRotorDefinition def : EceraRotorRegistry.DEFAULT.all()) {
            parts(false, def);
            parts(true, def);
        }
    }

    /** Returns (lazily baking if needed) the 3D shaft/wheel mesh parts for any rotor definition. */
    public Parts parts(boolean waterType, EceraRotorDefinition def) {
        Objects.requireNonNull(def, "def");
        int diameter = def.diameter(waterType);
        String key = def.bladeWidth() + "x" + diameter;
        return partsCache.computeIfAbsent(key, ignored -> bake(def.bladeWidth(), diameter));
    }

    /** Backward-compatible overload for built-in {@link RotorSpec}. */
    public Parts parts(boolean waterType, RotorSpec spec) {
        return parts(waterType, EceraRotorRegistry.DEFAULT.forLegacySpec(spec));
    }

    /** Returns the legacy Machinera texture path (relative to {@code mhera:}) for {@code spec}. */
    public static String ic2TexturePath(RotorSpec spec) {
        return EceraRotorRegistry.DEFAULT.forLegacySpec(spec).texturePath();
    }

    /** Translates {@code pose} from block origin to the rotor hub offset along {@code face}. */
    public static void translateToHub(PoseStack pose, Direction face) {
        pose.translate(
                0.5 + face.getStepX() * HUB_OFFSET,
                0.5 + face.getStepY() * HUB_OFFSET,
                0.5 + face.getStepZ() * HUB_OFFSET);
    }

    /** Computes the extended render bounding box covering the full swept rotor blades. */
    public static AABB renderBounds(AdvancedKineticBlockEntity be) {
        BlockPos pos = be.getBlockPos();
        AABB base = new AABB(pos);
        EceraRotorDefinition def = be.getVisualRotorDefinition();
        if (def == null) {
            return base;
        }
        Direction face = be.getRotorFace();
        Vec3 hub =
                Vec3.atCenterOf(pos)
                        .add(
                                face.getStepX() * HUB_OFFSET,
                                face.getStepY() * HUB_OFFSET,
                                face.getStepZ() * HUB_OFFSET);
        double diameter = def.diameter(be.isWaterType());
        Direction.Axis axis = face.getAxis();
        AABB disk =
                AABB.ofSize(
                        hub,
                        axis == Direction.Axis.X ? 1.0 : diameter,
                        axis == Direction.Axis.Y ? 1.0 : diameter,
                        axis == Direction.Axis.Z ? 1.0 : diameter);
        return base.minmax(disk);
    }

    /** Advances and returns the smooth spin angle in degrees for {@code be} and any rotor definition. */
    public float angle(
            AdvancedKineticBlockEntity be,
            EceraRotorDefinition def,
            float partialTick,
            boolean animate) {
        var level = be.getLevel();
        if (def == null || level == null) {
            motions.remove(be);
            return 0.0f;
        }
        if (!animate) {
            return 0.0f;
        }
        Motion motion = motions.get(be);
        if (motion == null || !def.id().equals(motion.rotorId)) {
            motion = new Motion(def.id(), level.getGameTime(), partialTick);
            motions.put(be, motion);
        }
        return motion.advance(level.getGameTime(), partialTick, be.getVisualSpeedKu());
    }

    /** Backward-compatible overload accepting {@link RotorSpec}. */
    public float angle(
            AdvancedKineticBlockEntity be,
            RotorSpec spec,
            float partialTick,
            boolean animate) {
        return angle(
                be,
                spec == null ? null : EceraRotorRegistry.DEFAULT.forLegacySpec(spec),
                partialTick,
                animate);
    }

    private static Parts bake(int bladeWidth, int diameter) {
        var mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();

        root.addOrReplaceChild(
                "shaft",
                CubeListBuilder.create()
                        .texOffs(0, 192)
                        .addBox(-2.5f, -2.5f, -7.0f, 5.0f, 5.0f, 7.0f),
                PartPose.ZERO);

        PartDefinition wheel =
                root.addOrReplaceChild(
                        "wheel",
                        CubeListBuilder.create()
                                .texOffs(0, 208)
                                .addBox(-4.0f, -4.0f, -2.5f, 8.0f, 8.0f, 5.0f)
                                .texOffs(0, 232)
                                .addBox(-2.5f, -2.5f, 2.5f, 5.0f, 5.0f, 2.0f),
                        PartPose.ZERO);

        float width = Math.max(4, bladeWidth);
        float radiusPx = diameter * 8.0f - 0.5f;
        float length = (float) Math.sqrt(Math.max(1.0, radiusPx * radiusPx - width * width * 0.25f));
        for (int i = 0; i < 4; i++) {
            wheel.addOrReplaceChild(
                    "blade_" + i,
                    CubeListBuilder.create()
                            .texOffs(0, 0)
                            .addBox(-width / 2.0f, -length, -1.0f, width, length - 8.0f, 2.0f)
                            .texOffs(0, 176)
                            .addBox(-2.5f, -8.0f, -1.5f, 5.0f, 8.0f, 3.0f),
                    PartPose.offsetAndRotation(
                            0.0f, 0.0f, 0.0f, 0.0f, 0.24f, (float) (i * Math.PI / 2.0)));
        }

        ModelPart baked = LayerDefinition.create(mesh, 32, 256).bakeRoot();
        return new Parts(baked.getChild("shaft"), baked.getChild("wheel"));
    }

    private static final class Motion {
        final String rotorId;
        long lastTick;
        float lastPartial;
        float angle;
        float degreesPerTick;

        Motion(String rotorId, long tick, float partial) {
            this.rotorId = rotorId;
            this.lastTick = tick;
            this.lastPartial = partial;
        }

        float advance(long tick, float partial, int speedKu) {
            double delta = Math.max(0.0, (tick - lastTick) + (partial - lastPartial));
            angle = (float) ((angle + delta * degreesPerTick) % 360.0);
            lastTick = tick;
            lastPartial = partial;
            degreesPerTick = speedKu <= 0 ? 0.0f : Math.min(18.0f, 0.65f + speedKu / 24.0f);
            return angle;
        }
    }
}
