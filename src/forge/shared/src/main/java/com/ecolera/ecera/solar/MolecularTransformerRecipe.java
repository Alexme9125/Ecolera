package com.ecolera.ecera.solar;

import com.ecolera.ecera.bridge.EceraBridgePlatform;
import com.ecolera.ecera.bridge.ForgeRecipeCompat;
import com.ecolera.ecera.common.solar.MolecularTransformerRecipeDefinition;
import com.ecolera.ecera.common.solar.MolecularTransformerRegistry;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonSyntaxException;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Datapack JSON recipe for the Molecular Transformer ({@code ecera:molecular_transformer}).
 *
 * <p>Supports direct item or tag inputs, direct item or tag-resolved outputs (for conditional
 * cross-mod recipes), custom input stack counts, and strictly positive FE costs.
 */
public final class MolecularTransformerRecipe implements ForgeRecipeCompat<Container> {

    private final ResourceLocation id;
    private final Ingredient input;
    private final int inputCount;
    private final ItemStack fixedOutput;
    @Nullable private final TagKey<Item> outputTag;
    private final int outputCount;
    private final long energy;

    public MolecularTransformerRecipe(
            ResourceLocation id,
            Ingredient input,
            int inputCount,
            ItemStack fixedOutput,
            @Nullable TagKey<Item> outputTag,
            int outputCount,
            long energy) {
        this.id = id;
        this.input = input;
        this.inputCount = Math.max(1, inputCount);
        this.fixedOutput = fixedOutput;
        this.outputTag = outputTag;
        this.outputCount = Math.max(1, outputCount);
        this.energy = Math.max(1L, energy);
    }

    public Ingredient input() {
        return input;
    }

    public int inputCount() {
        return inputCount;
    }

    public long energy() {
        return energy;
    }

    /**
     * Resolves all programmatic addon recipes registered via
     * {@link MolecularTransformerRegistry#registerAddon(MolecularTransformerRecipeDefinition)} that
     * satisfy their optional {@code requiredMod} predicate.
     */
    public static List<MolecularTransformerRecipe> allAddonRecipes() {
        List<MolecularTransformerRecipeDefinition> defs =
                MolecularTransformerRegistry.DEFAULT.addonRecipes();
        if (defs.isEmpty()) {
            return List.of();
        }
        var out = new ArrayList<MolecularTransformerRecipe>(defs.size());
        for (MolecularTransformerRecipeDefinition def : defs) {
            if (def.hasRequiredMod() && !ModList.get().isLoaded(def.requiredMod())) {
                continue;
            }
            MolecularTransformerRecipe converted = fromDefinition(def);
            if (converted != null && converted.isAvailable()) {
                out.add(converted);
            }
        }
        return out;
    }

    private static @Nullable MolecularTransformerRecipe fromDefinition(
            MolecularTransformerRecipeDefinition def) {
        ResourceLocation id = ResourceLocation.tryParse(def.id());
        if (id == null) {
            id = EceraBridgePlatform.rl("addon_mt/" + def.id().replaceAll("[^a-z0-9/._-]", "_"));
        }
        List<Ingredient> parts = new ArrayList<>(def.inputItemsOrTags().size());
        for (String spec : def.inputItemsOrTags()) {
            if (spec.startsWith("#")) {
                ResourceLocation tagRl = ResourceLocation.tryParse(spec.substring(1));
                if (tagRl != null) {
                    parts.add(Ingredient.of(ItemTags.create(tagRl)));
                }
            } else {
                Item item = EceraBridgePlatform.findItem(spec);
                if (item != null) {
                    parts.add(Ingredient.of(item));
                }
            }
        }
        if (parts.isEmpty()) {
            return null;
        }
        Ingredient combined =
                parts.size() == 1
                        ? parts.get(0)
                        : Ingredient.merge(parts);
        if (def.isOutputTag()) {
            ResourceLocation outTagRl = ResourceLocation.tryParse(def.outputTagId());
            if (outTagRl == null) {
                return null;
            }
            return new MolecularTransformerRecipe(
                    id,
                    combined,
                    def.inputCount(),
                    ItemStack.EMPTY,
                    ItemTags.create(outTagRl),
                    def.outputCount(),
                    def.energyFe());
        }
        Item outItem = EceraBridgePlatform.findItem(def.outputItemOrTag());
        if (outItem == null) {
            return null;
        }
        return new MolecularTransformerRecipe(
                id,
                combined,
                def.inputCount(),
                new ItemStack(outItem, def.outputCount()),
                null,
                def.outputCount(),
                def.energyFe());
    }

    /** Resolves the output {@link ItemStack}, querying the output tag lazily when tag-based. */
    public ItemStack resolveOutput() {
        if (!fixedOutput.isEmpty()) {
            return fixedOutput.copy();
        }
        if (outputTag != null) {
            var tags = ForgeRegistries.ITEMS.tags();
            if (tags != null) {
                var tag = tags.getTag(outputTag);
                var iterator = tag.iterator();
                if (iterator.hasNext()) {
                    return new ItemStack(iterator.next(), outputCount);
                }
            }
        }
        return ItemStack.EMPTY;
    }

    public boolean isAvailable() {
        return input != null
                && !input.isEmpty()
                && input.getItems().length > 0
                && !resolveOutput().isEmpty()
                && energy > 0L;
    }

    @Override
    public boolean matches(Container container, Level level) {
        ItemStack stack = container.getItem(0);
        return !stack.isEmpty()
                && stack.getCount() >= inputCount
                && input.test(stack)
                && isAvailable();
    }

    @Override
    public ItemStack eceraAssemble(Container container, @Nullable RegistryAccess registryAccess) {
        return resolveOutput();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack eceraResultItem(@Nullable RegistryAccess registryAccess) {
        return resolveOutput();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        list.add(input);
        return list;
    }

    @Override
    public ResourceLocation getId() {
        return id;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SolarKineticRegistry.MT_RECIPE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return SolarKineticRegistry.MT_RECIPE_TYPE.get();
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    /** JSON and network serializer for {@link MolecularTransformerRecipe}. */
    public static final class Serializer implements RecipeSerializer<MolecularTransformerRecipe> {

        @Override
        public MolecularTransformerRecipe fromJson(ResourceLocation id, JsonObject json) {
            JsonElement inputEl = json.get("input");
            if (inputEl == null) {
                throw new JsonSyntaxException("Missing 'input' in Molecular Transformer recipe " + id);
            }
            Ingredient input = Ingredient.fromJson(inputEl);
            int inputCount = GsonHelper.getAsInt(json, "input_count", 1);
            if (inputCount <= 0) {
                throw new JsonSyntaxException("Molecular Transformer input_count must be > 0");
            }
            if (json.has("energy")) throw new JsonSyntaxException("Legacy energy field in " + id + ", convert to fe_cost");
            long energy = GsonHelper.getAsLong(json, "fe_cost");
            if (energy <= 0L) {
                throw new JsonSyntaxException("Molecular Transformer energy must be > 0");
            }
            JsonObject outputObj = GsonHelper.getAsJsonObject(json, "output");
            int outputCount = GsonHelper.getAsInt(outputObj, "count", 1);
            if (outputCount <= 0) {
                throw new JsonSyntaxException("Molecular Transformer output count must be > 0");
            }
            if (outputObj.has("tag")) {
                ResourceLocation tagId =
                        ResourceLocation.tryParse(GsonHelper.getAsString(outputObj, "tag"));
                if (tagId == null) {
                    throw new JsonSyntaxException("Invalid output tag in " + id);
                }
                TagKey<Item> tagKey = ItemTags.create(tagId);
                return new MolecularTransformerRecipe(
                        id, input, inputCount, ItemStack.EMPTY, tagKey, outputCount, energy);
            }
            String itemId =
                    outputObj.has("item")
                            ? GsonHelper.getAsString(outputObj, "item")
                            : GsonHelper.getAsString(outputObj, "id");
            Item outItem = EceraBridgePlatform.findItem(itemId);
            ItemStack fixed =
                    outItem == null ? ItemStack.EMPTY : new ItemStack(outItem, outputCount);
            return new MolecularTransformerRecipe(
                    id, input, inputCount, fixed, null, outputCount, energy);
        }

        @Override
        public @Nullable MolecularTransformerRecipe fromNetwork(
                ResourceLocation id, FriendlyByteBuf buf) {
            Ingredient input = Ingredient.fromNetwork(buf);
            int inputCount = buf.readVarInt();
            long energy = buf.readVarLong();
            boolean isTag = buf.readBoolean();
            int outputCount = buf.readVarInt();
            if (isTag) {
                ResourceLocation tagId = buf.readResourceLocation();
                TagKey<Item> tagKey = ItemTags.create(tagId);
                return new MolecularTransformerRecipe(
                        id, input, inputCount, ItemStack.EMPTY, tagKey, outputCount, energy);
            }
            ItemStack out = buf.readItem();
            return new MolecularTransformerRecipe(
                    id, input, inputCount, out, null, outputCount, energy);
        }

        @Override
        public void toNetwork(FriendlyByteBuf buf, MolecularTransformerRecipe recipe) {
            recipe.input.toNetwork(buf);
            buf.writeVarInt(recipe.inputCount);
            buf.writeVarLong(recipe.energy);
            boolean isTag = recipe.outputTag != null;
            buf.writeBoolean(isTag);
            buf.writeVarInt(recipe.outputCount);
            if (isTag) {
                buf.writeResourceLocation(recipe.outputTag.location());
            } else {
                buf.writeItem(recipe.fixedOutput);
            }
        }
    }
}
