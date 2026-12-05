package org.devines.devinemod.recipe;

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
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.devines.devinemod.Spu;

/**
 * A burr mill recipe: one item in, a stack out.
 * <pre>{ "type": "devinemod:grinding", "ingredient": "minecraft:iron_ingot", "result": {"id": "devinemod:iron_dust"}, "grind_time": 100 }</pre>
 * {@code grind_time} (ticks) is optional.
 */
public record GrindingRecipe(Ingredient ingredient, ItemStack result, int grindTime) implements Recipe<SingleStackRecipeInput> {
	public static final MapCodec<GrindingRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Ingredient.CODEC.fieldOf("ingredient").forGetter(GrindingRecipe::ingredient),
		ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(GrindingRecipe::result),
		Codec.intRange(1, 72000).optionalFieldOf("grind_time", Spu.MILL_DEFAULT_TICKS).forGetter(GrindingRecipe::grindTime)
	).apply(i, GrindingRecipe::new));

	public static final PacketCodec<RegistryByteBuf, GrindingRecipe> PACKET_CODEC = PacketCodec.tuple(
		Ingredient.PACKET_CODEC, GrindingRecipe::ingredient,
		ItemStack.PACKET_CODEC, GrindingRecipe::result,
		PacketCodecs.VAR_INT, GrindingRecipe::grindTime,
		GrindingRecipe::new);

	@Override public boolean matches(SingleStackRecipeInput input, World world) { return ingredient.test(input.item()); }
	@Override public ItemStack craft(SingleStackRecipeInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<GrindingRecipe> getSerializer() { return ModRecipes.GRINDING_SERIALIZER; }
	@Override public RecipeType<GrindingRecipe> getType() { return ModRecipes.GRINDING; }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
