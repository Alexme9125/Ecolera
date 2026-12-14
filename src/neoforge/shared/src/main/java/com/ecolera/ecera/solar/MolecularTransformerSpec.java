package com.ecolera.ecera.solar;

import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Version-independent data payload for {@code ecera:molecular_transformer} JSON and programmatic
 * recipes.
 *
 * <p>Accepts both a single {@code "input"} object ({@code { "item": "..." }} / {@code { "tag": "..." }})
 * and a multi-entry JSON array of {@code "input"} objects (matching Forge 1.19.2 multi-entry
 * {@code Ingredient} semantics).
 */
public final class MolecularTransformerSpec {

    /** Reference to either an explicit item ID or an item tag (with optional count). */
    public record EntryRef(Optional<String> itemId, Optional<String> tagId, int count) {

        public static final Codec<EntryRef> INPUT_CODEC =
                RecordCodecBuilder.<EntryRef>create(
                                instance ->
                                        instance.group(
                                                        Codec.STRING
                                                                .optionalFieldOf("item")
                                                                .forGetter(EntryRef::itemId),
                                                        Codec.STRING
                                                                .optionalFieldOf("tag")
                                                                .forGetter(EntryRef::tagId),
                                                        Codec.INT
                                                                .optionalFieldOf("count", 1)
                                                                .forGetter(EntryRef::count))
                                                .apply(instance, EntryRef::new))
                        .validate(EntryRef::validate);

        public static final Codec<List<EntryRef>> MULTI_INPUT_CODEC =
                Codec.either(INPUT_CODEC.listOf(), INPUT_CODEC)
                        .flatComapMap(
                                either -> either.map(list -> list, List::of),
                                list -> {
                                    if (list == null || list.isEmpty()) {
                                        return DataResult.error(
                                                () -> "Molecular Transformer input list must not be empty");
                                    }
                                    return DataResult.success(
                                            list.size() == 1
                                                    ? Either.right(list.get(0))
                                                    : Either.left(list));
                                })
                        .validate(
                                list ->
                                        (list == null || list.isEmpty())
                                                ? DataResult.error(
                                                        () ->
                                                                "Molecular Transformer input must contain at least one entry")
                                                : DataResult.success(List.copyOf(list)));

        public static final Codec<EntryRef> OUTPUT_CODEC =
                RecordCodecBuilder.<EntryRef>create(
                                instance ->
                                        instance.group(
                                                        Codec.STRING
                                                                .optionalFieldOf("id")
                                                                .forGetter(EntryRef::itemId),
                                                        Codec.STRING
                                                                .optionalFieldOf("item")
                                                                .forGetter(ignored -> Optional.empty()),
                                                        Codec.STRING
                                                                .optionalFieldOf("tag")
                                                                .forGetter(EntryRef::tagId),
                                                        Codec.INT
                                                                .optionalFieldOf("count", 1)
                                                                .forGetter(EntryRef::count))
                                                .apply(
                                                        instance,
                                                        (idOpt, itemOpt, tagOpt, cnt) ->
                                                                new EntryRef(
                                                                        idOpt.isPresent()
                                                                                ? idOpt
                                                                                : itemOpt,
                                                                        tagOpt,
                                                                        cnt)))
                        .validate(EntryRef::validate);

        public static final StreamCodec<RegistryFriendlyByteBuf, EntryRef> STREAM_CODEC =
                StreamCodec.of(
                        (buf, ref) -> {
                            buf.writeBoolean(ref.itemId().isPresent());
                            ref.itemId().ifPresent(buf::writeUtf);
                            buf.writeBoolean(ref.tagId().isPresent());
                            ref.tagId().ifPresent(buf::writeUtf);
                            buf.writeVarInt(ref.count());
                        },
                        buf -> {
                            Optional<String> item =
                                    buf.readBoolean() ? Optional.of(buf.readUtf()) : Optional.empty();
                            Optional<String> tag =
                                    buf.readBoolean() ? Optional.of(buf.readUtf()) : Optional.empty();
                            int count = buf.readVarInt();
                            return new EntryRef(item, tag, Math.max(1, count));
                        });

        public static EntryRef fromSpecString(String spec, int count) {
            if (spec != null && spec.startsWith("#")) {
                return new EntryRef(
                        Optional.empty(), Optional.of(spec.substring(1).trim()), Math.max(1, count));
            }
            return new EntryRef(
                    Optional.of(spec == null ? "" : spec.trim()), Optional.empty(), Math.max(1, count));
        }

        private static DataResult<EntryRef> validate(EntryRef ref) {
            if (ref.itemId().isEmpty() && ref.tagId().isEmpty()) {
                return DataResult.error(
                        () -> "Molecular Transformer entry must specify 'item'/'id' or 'tag'");
            }
            if (ref.count() <= 0) {
                return DataResult.error(() -> "Molecular Transformer entry count must be > 0");
            }
            return DataResult.success(ref);
        }

        public boolean matches(ItemStack stack) {
            if (stack == null || stack.isEmpty()) {
                return false;
            }
            if (itemId.isPresent()) {
                Item target = SolarPlatform.findItem(itemId.get());
                return target != null && target != Items.AIR && stack.is(target);
            }
            return tagId.isPresent() && SolarPlatform.isInItemTag(stack, tagId.get());
        }

        public ItemStack resolveSingleStack(int overrideCount) {
            int qty = Math.max(1, overrideCount);
            if (itemId.isPresent()) {
                Item target = SolarPlatform.findItem(itemId.get());
                return target != null && target != Items.AIR
                        ? new ItemStack(target, qty)
                        : ItemStack.EMPTY;
            }
            if (tagId.isPresent()) {
                return SolarPlatform.firstItemInTag(tagId.get(), qty);
            }
            return ItemStack.EMPTY;
        }

        public List<ItemStack> resolveExamples(int overrideCount) {
            int qty = Math.max(1, overrideCount);
            if (itemId.isPresent()) {
                ItemStack stack = resolveSingleStack(qty);
                return stack.isEmpty() ? List.of() : List.of(stack);
            }
            if (tagId.isPresent()) {
                return SolarPlatform.allItemsInTag(tagId.get(), qty);
            }
            return List.of();
        }
    }

    public static final MapCodec<MolecularTransformerSpec> MAP_CODEC =
            RecordCodecBuilder.mapCodec(
                    instance ->
                            instance.group(
                                            EntryRef.MULTI_INPUT_CODEC
                                                    .fieldOf("input")
                                                    .forGetter(MolecularTransformerSpec::inputs),
                                            Codec.INT
                                                    .optionalFieldOf("input_count", 1)
                                                    .forGetter(MolecularTransformerSpec::inputCount),
                                            EntryRef.OUTPUT_CODEC
                                                    .fieldOf("output")
                                                    .forGetter(MolecularTransformerSpec::output),
                                            Codec.LONG
                                                    .fieldOf("fe_cost")
                                                    .forGetter(MolecularTransformerSpec::energy))
                                    .apply(instance, MolecularTransformerSpec::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MolecularTransformerSpec>
            STREAM_CODEC =
                    StreamCodec.composite(
                            EntryRef.STREAM_CODEC.apply(ByteBufCodecs.list()),
                            MolecularTransformerSpec::inputs,
                            ByteBufCodecs.VAR_INT,
                            MolecularTransformerSpec::inputCount,
                            EntryRef.STREAM_CODEC,
                            MolecularTransformerSpec::output,
                            ByteBufCodecs.VAR_LONG,
                            MolecularTransformerSpec::energy,
                            MolecularTransformerSpec::new);

    private final List<EntryRef> inputs;
    private final int inputCount;
    private final EntryRef output;
    private final long energy;

    /** Backward-compatible single-input constructor. */
    public MolecularTransformerSpec(EntryRef input, int inputCount, EntryRef output, long energy) {
        this(List.of(Objects.requireNonNull(input, "input")), inputCount, output, energy);
    }

    /** Multi-entry input constructor supporting single items, tags, or lists of alternatives. */
    public MolecularTransformerSpec(
            List<EntryRef> inputs, int inputCount, EntryRef output, long energy) {
        Objects.requireNonNull(inputs, "inputs");
        if (inputs.isEmpty()) {
            throw new IllegalArgumentException("inputs must not be empty");
        }
        this.inputs = List.copyOf(inputs);
        this.inputCount = Math.max(1, inputCount);
        this.output = Objects.requireNonNull(output, "output");
        this.energy = energy;
    }

    /** Converts a programmatic {@link MolecularTransformerRecipeDefinition} into a runtime spec. */
    public static MolecularTransformerSpec fromDefinition(
            MolecularTransformerRecipeDefinition def) {
        Objects.requireNonNull(def, "def");
        List<EntryRef> inputRefs = new ArrayList<>(def.inputItemsOrTags().size());
        for (String entry : def.inputItemsOrTags()) {
            inputRefs.add(EntryRef.fromSpecString(entry, def.inputCount()));
        }
        EntryRef outRef = EntryRef.fromSpecString(def.outputItemOrTag(), def.outputCount());
        return new MolecularTransformerSpec(inputRefs, def.inputCount(), outRef, def.energyFe());
    }

    /** Returns the primary (first) input reference for backward compatibility. */
    public EntryRef input() {
        return inputs.get(0);
    }

    /** Returns all alternative input references accepted by this recipe. */
    public List<EntryRef> inputs() {
        return inputs;
    }

    public int inputCount() {
        return inputCount;
    }

    public EntryRef output() {
        return output;
    }

    public long energy() {
        return energy;
    }

    /** Returns {@code true} if at least one input and the output resolve to live items and {@code energy > 0}. */
    public boolean isAvailable() {
        return energy > 0L
                && !resolveOutput().isEmpty()
                && !resolveInputExamples().isEmpty();
    }

    /** Returns {@code true} if {@code stack} satisfies any input alternative and required count. */
    public boolean matchesStack(ItemStack stack) {
        if (energy <= 0L || stack == null || stack.isEmpty() || stack.getCount() < inputCount) {
            return false;
        }
        boolean matched = false;
        for (EntryRef ref : inputs) {
            if (ref.matches(stack)) {
                matched = true;
                break;
            }
        }
        return matched && !resolveOutput().isEmpty();
    }

    /** Resolves the concrete output stack, or {@link ItemStack#EMPTY} if unavailable. */
    public ItemStack resolveOutput() {
        return output.resolveSingleStack(output.count());
    }

    /** Resolves all matching unique input example stacks across all alternatives for JEI/EMI. */
    public List<ItemStack> resolveInputExamples() {
        if (inputs.size() == 1) {
            return inputs.get(0).resolveExamples(inputCount);
        }
        Map<Item, ItemStack> unique = new LinkedHashMap<>();
        for (EntryRef ref : inputs) {
            for (ItemStack example : ref.resolveExamples(inputCount)) {
                if (!example.isEmpty()) {
                    unique.putIfAbsent(example.getItem(), example);
                }
            }
        }
        return new ArrayList<>(unique.values());
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MolecularTransformerSpec other)) {
            return false;
        }
        return inputCount == other.inputCount
                && energy == other.energy
                && inputs.equals(other.inputs)
                && output.equals(other.output);
    }

    @Override
    public int hashCode() {
        return Objects.hash(inputs, inputCount, output, energy);
    }
}
