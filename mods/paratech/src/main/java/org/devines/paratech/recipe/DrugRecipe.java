package org.devines.paratech.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.IngredientPlacement;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.book.RecipeBookCategories;
import net.minecraft.recipe.book.RecipeBookCategory;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;

import java.util.List;
import java.util.Optional;

/**
 * What the drug machine makes, a bottle at a time:
 * <pre>{"type": "paratech:drug", "ingredients": [{"ingredient": "...", "count": 3}], "fluid": "minecraft:water", "data": "memetics_1", "result": {...}}</pre>
 * One to three ingredients, each another item. {@code count} is 1 otherwise, {@code fluid} water, {@code droplets} (a bucket is 81,000) and {@code time} (ticks) as in {@link Rf},
 * and no {@code data} means it needs none. A recipe matches whatever the counts, so the machine can say what is missing.
 */
public record DrugRecipe(List<Part> parts, Fluid fluid, int droplets, Optional<AnomalyData> data, int time, ItemStack result) implements Recipe<GridInput> {
	public static final int PARTS = 3;

	public record Part(Ingredient ingredient, int count) {
		static final Codec<Part> CODEC = RecordCodecBuilder.create(i -> i.group(Ingredient.CODEC.fieldOf("ingredient").forGetter(Part::ingredient), Codec.intRange(1, 64).optionalFieldOf("count", 1).forGetter(Part::count)).apply(i, Part::new));
		static final PacketCodec<RegistryByteBuf, Part> PACKET_CODEC = PacketCodec.tuple(Ingredient.PACKET_CODEC, Part::ingredient, PacketCodecs.VAR_INT, Part::count, Part::new);
	}

	public static final MapCodec<DrugRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Part.CODEC.listOf(1, PARTS).fieldOf("ingredients").forGetter(DrugRecipe::parts),
		Registries.FLUID.getCodec().optionalFieldOf("fluid", Fluids.WATER).forGetter(DrugRecipe::fluid),
		Codec.intRange(1, Rf.DRUG_TANK).optionalFieldOf("droplets", Rf.DRUG_FLUID).forGetter(DrugRecipe::droplets),
		AnomalyData.CODEC.optionalFieldOf("data").forGetter(DrugRecipe::data),
		Codec.intRange(1, 32_000).optionalFieldOf("time", Rf.DRUG_TICKS).forGetter(DrugRecipe::time),
		ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(DrugRecipe::result)
	).apply(i, DrugRecipe::new));
	public static final PacketCodec<RegistryByteBuf, DrugRecipe> PACKET_CODEC = PacketCodec.tuple(
		Part.PACKET_CODEC.collect(PacketCodecs.toList()), DrugRecipe::parts, PacketCodecs.registryValue(RegistryKeys.FLUID), DrugRecipe::fluid, PacketCodecs.VAR_INT, DrugRecipe::droplets,
		PacketCodecs.optional(AnomalyData.PACKET_CODEC), DrugRecipe::data, PacketCodecs.VAR_INT, DrugRecipe::time, ItemStack.PACKET_CODEC, DrugRecipe::result, DrugRecipe::new);

	/** Every ingredient is there, however few, and nothing else, and so is the data. */
	@Override
	public boolean matches(GridInput input, World world) {
		if (data.isPresent() && input.data().stream().noneMatch(d -> d.covers(data.get()))) return false;
		for (int i = 0; i < input.size(); i++) {
			ItemStack stack = input.getStackInSlot(i);
			if (!stack.isEmpty() && parts.stream().noneMatch(p -> p.ingredient.test(stack))) return false;
		}
		return parts.stream().allMatch(p -> held(p, input) > 0);
	}

	/** How many of an ingredient there are, over all slots. */
	private static int held(Part part, GridInput input) {
		int n = 0;
		for (int i = 0; i < input.size(); i++) if (part.ingredient.test(input.getStackInSlot(i))) n += input.getStackInSlot(i).getCount();
		return n;
	}

	public boolean enough(GridInput input) { return parts.stream().allMatch(p -> held(p, input) >= p.count); }

	@Override public ItemStack craft(GridInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<DrugRecipe> getSerializer() { return ModRecipes.DRUG_SERIALIZER; }
	@Override public RecipeType<DrugRecipe> getType() { return ModRecipes.DRUG; }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
