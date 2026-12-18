package com.ecolera.ecera.giant;

import com.ecolera.ecera.common.config.EceraIds;
import com.ecolera.ecera.common.giant.GiantMachineKind;
import com.ecolera.ecera.common.giant.GiantMachineRegistry;
import com.ecolera.ecera.common.giant.GiantMachineSpec;
import com.ecolera.ecera.common.giant.GiantStructureValidator;
import com.ecolera.ecera.config.EceraConfig;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.jetbrains.annotations.Nullable;

/**
 * Extensible Forge 1.19.2 Giant Machine type binding a pure-Java {@link GiantMachineSpec} to its
 * runtime {@link GiantRecipeAdapter}, optional heterogeneous {@link GiantStructureValidator}, and
 * localization key — aligned with NeoForge's {@code GiantMachineType}.
 */
public final class GiantMachineType {

    private static final Map<String, GiantMachineType> BY_ID = new LinkedHashMap<>();
    private static final Map<String, GiantMachineType> BY_UNIT_PATH = new LinkedHashMap<>();

    public static final GiantMachineType MACERATOR =
            registerBuiltIn(
                    GiantMachineKind.MACERATOR,
                    GiantRecipeAdapter.processing("macerator", false));

    public static final GiantMachineType COMPRESSOR =
            registerBuiltIn(
                    GiantMachineKind.COMPRESSOR,
                    GiantRecipeAdapter.processing("compressor", true));

    public static final GiantMachineType RECYCLER =
            registerBuiltIn(GiantMachineKind.RECYCLER, GiantRecipeAdapter.recycler());

    public static final GiantMachineType EXTRACTOR =
            registerBuiltIn(
                    GiantMachineKind.EXTRACTOR,
                    GiantRecipeAdapter.processing("extractor", false));

    public static final GiantMachineType ORE_WASHER =
            registerBuiltIn(GiantMachineKind.ORE_WASHER, GiantRecipeAdapter.oreWasher());

    public static final GiantMachineType FLUID_RECYCLER =
            registerBuiltIn(GiantMachineKind.FLUID_RECYCLER, GiantRecipeAdapter.fluidRecycler());

    private final GiantMachineSpec spec;
    private final GiantRecipeAdapter recipeAdapter;
    private final String containerTitleKey;
    private final GiantStructureValidator structureValidator;
    private final boolean builtIn;
    private final @Nullable GiantMachineKind legacyKind;

    public GiantMachineType(
            GiantMachineSpec spec, GiantRecipeAdapter recipeAdapter, String containerTitleKey) {
        this(spec, recipeAdapter, containerTitleKey, defaultValidatorFor(spec), false, null);
    }

    public GiantMachineType(
            GiantMachineSpec spec,
            GiantRecipeAdapter recipeAdapter,
            String containerTitleKey,
            @Nullable GiantStructureValidator structureValidator) {
        this(
                spec,
                recipeAdapter,
                containerTitleKey,
                structureValidator == null ? defaultValidatorFor(spec) : structureValidator,
                false,
                null);
    }

    private GiantMachineType(
            GiantMachineSpec spec,
            GiantRecipeAdapter recipeAdapter,
            String containerTitleKey,
            GiantStructureValidator structureValidator,
            boolean builtIn,
            @Nullable GiantMachineKind legacyKind) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.recipeAdapter = Objects.requireNonNull(recipeAdapter, "recipeAdapter");
        this.containerTitleKey = Objects.requireNonNull(containerTitleKey, "containerTitleKey");
        this.structureValidator = Objects.requireNonNull(structureValidator, "structureValidator");
        this.builtIn = builtIn;
        this.legacyKind = legacyKind;
    }

    private static GiantStructureValidator defaultValidatorFor(GiantMachineSpec spec) {
        Objects.requireNonNull(spec, "spec");
        return GiantMachineRegistry.DEFAULT
                .validatorFor(spec.id())
                .orElseGet(
                        () -> {
                            String blockId =
                                    spec.unitBlockPath().contains(":")
                                            ? spec.unitBlockPath()
                                            : EceraIds.MOD_ID + ":" + spec.unitBlockPath();
                            return GiantStructureValidator.homogeneous(blockId);
                        });
    }

    private static GiantMachineType registerBuiltIn(
            GiantMachineKind kind, GiantRecipeAdapter adapter) {
        GiantMachineSpec spec = kind.spec();
        var type =
                new GiantMachineType(
                        spec,
                        adapter,
                        "container.ecera.giant_" + spec.id(),
                        defaultValidatorFor(spec),
                        true,
                        kind);
        BY_ID.put(spec.id(), type);
        BY_UNIT_PATH.put(spec.unitBlockPath(), type);
        return type;
    }

    /**
     * Registers a custom addon {@link GiantMachineType} into both the Forge runtime registry and
     * {@link GiantMachineRegistry#DEFAULT}.
     */
    public static synchronized GiantMachineType register(GiantMachineType type) {
        Objects.requireNonNull(type, "type");
        if (BY_ID.containsKey(type.id())) {
            throw new IllegalArgumentException("Duplicate GiantMachineType id: " + type.id());
        }
        if (BY_UNIT_PATH.containsKey(type.unitBlockPath())) {
            throw new IllegalArgumentException(
                    "Duplicate GiantMachineType unitBlockPath: " + type.unitBlockPath());
        }
        if (GiantMachineRegistry.DEFAULT.byId(type.id()).isEmpty()) {
            GiantMachineRegistry.DEFAULT.register(type.spec(), type.structureValidator());
        }
        BY_ID.put(type.id(), type);
        BY_UNIT_PATH.put(type.unitBlockPath(), type);
        return type;
    }

    /**
     * Convenience overload creating and registering a custom addon {@link GiantMachineType} with an
     * optional heterogeneous {@link GiantStructureValidator}.
     */
    public static synchronized GiantMachineType register(
            GiantMachineSpec spec,
            String containerTitleKey,
            GiantRecipeAdapter recipeAdapter,
            @Nullable GiantStructureValidator validator) {
        return register(new GiantMachineType(spec, recipeAdapter, containerTitleKey, validator));
    }

    public static synchronized Optional<GiantMachineType> byId(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(BY_ID.get(id));
    }

    public static synchronized Optional<GiantMachineType> byUnitBlockPath(String path) {
        return path == null ? Optional.empty() : Optional.ofNullable(BY_UNIT_PATH.get(path));
    }

    /** Maps a built-in {@link GiantMachineKind} to its corresponding {@link GiantMachineType}. */
    public static GiantMachineType byKind(GiantMachineKind kind) {
        Objects.requireNonNull(kind, "kind");
        return byId(kind.id()).orElse(MACERATOR);
    }

    public static synchronized Collection<GiantMachineType> all() {
        return Collections.unmodifiableList(new ArrayList<>(BY_ID.values()));
    }

    public GiantMachineSpec spec() {
        return spec;
    }

    /**
     * Returns a {@link GiantMachineSpec} applying live {@link EceraConfig} overrides only for
     * Ecolera's built-in types; external addon specs are preserved untouched.
     */
    public GiantMachineSpec effectiveSpec() {
        if (!builtIn) {
            return spec;
        }
        int baseTier = Math.max(1, EceraConfig.giantBaseTier());
        int waterCap =
                spec.usesWater()
                        ? Math.max(spec.waterPerOperationMb(), EceraConfig.giantWasherWaterCapacity())
                        : spec.waterTankCapacityMb();
        int fluidRecyclerCap =
                spec.isFluidRecycler()
                        ? Math.max(
                                spec.waterPerOperationMb(),
                                EceraConfig.giantFluidRecyclerTankCapacity())
                        : spec.waterTankCapacityMb();
        int expectedCap = spec.isFluidRecycler() ? fluidRecyclerCap : waterCap;
        if (baseTier == spec.baseTier() && expectedCap == spec.waterTankCapacityMb()) {
            return spec;
        }
        return spec.withBuiltInConfigOverrides(baseTier, waterCap, fluidRecyclerCap);
    }

    public GiantRecipeAdapter recipeAdapter() {
        return recipeAdapter;
    }

    public String id() {
        return spec.id();
    }

    public String unitBlockPath() {
        return spec.unitBlockPath();
    }

    public String containerTitleKey() {
        return containerTitleKey;
    }

    public GiantStructureValidator structureValidator() {
        return structureValidator;
    }

    public boolean isHomogeneousStructure() {
        return structureValidator.isHomogeneous();
    }

    public boolean isBuiltIn() {
        return builtIn;
    }

    public @Nullable GiantMachineKind legacyKind() {
        return legacyKind;
    }
}
