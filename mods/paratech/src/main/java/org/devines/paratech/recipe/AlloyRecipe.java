package org.devines.paratech.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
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
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;

import java.util.ArrayList;
import java.util.List;

/** One to three ingredients in any order: {@code {"type": "paratech:alloying", "ingredients": [...], "result": {...}, "time": 200}}. */
public record AlloyRecipe(List<Ingredient> ingredients, ItemStack result, int time) implements Recipe<GridInput> {
	public static final MapCodec<AlloyRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Ingredient.CODEC.listOf(1, 3).fieldOf("ingredients").forGetter(AlloyRecipe::ingredients),
		ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(AlloyRecipe::result),
		Codec.intRange(1, 32_000).optionalFieldOf("time", 200).forGetter(AlloyRecipe::time)
	).apply(i, AlloyRecipe::new));
	public static final PacketCodec<RegistryByteBuf, AlloyRecipe> PACKET_CODEC = PacketCodec.tuple(
		Ingredient.PACKET_CODEC.collect(PacketCodecs.toList()), AlloyRecipe::ingredients, ItemStack.PACKET_CODEC, AlloyRecipe::result,
		PacketCodecs.VAR_INT, AlloyRecipe::time, AlloyRecipe::new);

	@Override
	public boolean matches(GridInput input, World world) {
		List<ItemStack> in = new ArrayList<>(input.stacks());
		in.removeIf(ItemStack::isEmpty);
		return in.size() == ingredients.size() && match(in, 0);
	}

	private boolean match(List<ItemStack> left, int from) {
		if (from == ingredients.size()) return true;
		for (int i = 0; i < left.size(); i++) if (ingredients.get(from).test(left.get(i))) {
			List<ItemStack> rest = new ArrayList<>(left);
			rest.remove(i);
			if (match(rest, from + 1)) return true;
		}
		return false;
	}

	@Override public ItemStack craft(GridInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<AlloyRecipe> getSerializer() { return ModRecipes.ALLOYING_SERIALIZER; }
	@Override public RecipeType<AlloyRecipe> getType() { return ModRecipes.ALLOYING; }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
