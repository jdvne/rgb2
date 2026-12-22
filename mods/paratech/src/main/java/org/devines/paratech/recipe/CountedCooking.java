package org.devines.paratech.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.BlastingRecipe;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.SmeltingRecipe;
import net.minecraft.recipe.book.CookingRecipeCategory;

/**
 * Smelting and blasting recipes that make more than one item (drone shells give three nuggets). Vanilla's own format has no
 * count, and its furnace adds one item per smelt; {@code mixin/CountedSmeltingMixin} makes it add the recipe's count.
 */
public final class CountedCooking {
	public static final class Smelting extends SmeltingRecipe {
		Smelting(String group, CookingRecipeCategory category, Ingredient in, ItemStack out, float xp, int time) { super(group, category, in, out, xp, time); }
		@Override public RecipeSerializer<SmeltingRecipe> getSerializer() { return ModRecipes.COUNTED_SMELTING; }
	}

	public static final class Blasting extends BlastingRecipe {
		Blasting(String group, CookingRecipeCategory category, Ingredient in, ItemStack out, float xp, int time) { super(group, category, in, out, xp, time); }
		@Override public RecipeSerializer<BlastingRecipe> getSerializer() { return ModRecipes.COUNTED_BLASTING; }
	}

	static <T extends AbstractCookingRecipe> MapCodec<T> codec(AbstractCookingRecipe.RecipeFactory<T> factory, int defaultTime) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
			Codec.STRING.optionalFieldOf("group", "").forGetter(AbstractCookingRecipe::getGroup),
			CookingRecipeCategory.CODEC.fieldOf("category").orElse(CookingRecipeCategory.MISC).forGetter(AbstractCookingRecipe::getCategory),
			Ingredient.CODEC.fieldOf("ingredient").forGetter(AbstractCookingRecipe::ingredient),
			ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(r -> r.craft(null, null)),
			Codec.FLOAT.fieldOf("experience").orElse(0f).forGetter(AbstractCookingRecipe::getExperience),
			Codec.INT.fieldOf("cookingtime").orElse(defaultTime).forGetter(AbstractCookingRecipe::getCookingTime)
		).apply(i, factory::create));
	}

	private CountedCooking() {}
}
