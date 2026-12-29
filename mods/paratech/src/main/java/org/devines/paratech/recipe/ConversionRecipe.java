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
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.devines.paratech.Rf;

/**
 * One material into one item, in the hyper-compression or the material encoding machine:
 * <pre>{"type": "paratech:compression" or "paratech:encoding", "ingredient": "...", "result": {...}}</pre>
 * {@code count} (how many of the ingredient) and {@code time} (ticks) are optional; {@link Rf} has what they are otherwise.
 * A recipe matches whatever the count, so the machine can say that it needs more.
 */
public record ConversionRecipe(Kind kind, Ingredient ingredient, int count, ItemStack result, int time) implements Recipe<SingleStackRecipeInput> {
	public enum Kind {
		COMPRESSION(Rf.COMPRESS_COUNT, Rf.COMPRESS_TICKS, Rf.COMPRESS_PER_TICK, Rf.COMPRESS_MAX), ENCODING(Rf.ENCODE_COUNT, Rf.ENCODE_TICKS, Rf.ENCODE_PER_TICK, Rf.ENCODE_MAX);

		private final int count, time;
		/** RF the machine uses in a tick, and how much it holds. */
		public final int perTick, maxEnergy;

		Kind(int count, int time, int perTick, int maxEnergy) { this.count = count; this.time = time; this.perTick = perTick; this.maxEnergy = maxEnergy; }

		public RecipeType<ConversionRecipe> type() { return this == COMPRESSION ? ModRecipes.COMPRESSION : ModRecipes.ENCODING; }
		RecipeSerializer<ConversionRecipe> serializer() { return this == COMPRESSION ? ModRecipes.COMPRESSION_SERIALIZER : ModRecipes.ENCODING_SERIALIZER; }

		MapCodec<ConversionRecipe> codec() {
			return RecordCodecBuilder.mapCodec(i -> i.group(
				Ingredient.CODEC.fieldOf("ingredient").forGetter(ConversionRecipe::ingredient),
				Codec.intRange(1, 64).optionalFieldOf("count", count).forGetter(ConversionRecipe::count),
				ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(ConversionRecipe::result),
				Codec.intRange(1, 32_000).optionalFieldOf("time", time).forGetter(ConversionRecipe::time)
			).apply(i, (in, n, out, t) -> new ConversionRecipe(this, in, n, out, t)));
		}

		PacketCodec<RegistryByteBuf, ConversionRecipe> packetCodec() {
			return PacketCodec.tuple(Ingredient.PACKET_CODEC, ConversionRecipe::ingredient, PacketCodecs.VAR_INT, ConversionRecipe::count,
				ItemStack.PACKET_CODEC, ConversionRecipe::result, PacketCodecs.VAR_INT, ConversionRecipe::time, (in, n, out, t) -> new ConversionRecipe(this, in, n, out, t));
		}
	}

	@Override public boolean matches(SingleStackRecipeInput input, World world) { return ingredient.test(input.item()); }
	@Override public ItemStack craft(SingleStackRecipeInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<ConversionRecipe> getSerializer() { return kind.serializer(); }
	@Override public RecipeType<ConversionRecipe> getType() { return kind.type(); }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
