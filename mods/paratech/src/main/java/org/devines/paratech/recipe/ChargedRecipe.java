package org.devines.paratech.recipe;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.RawShapedRecipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.ShapedRecipe;
import net.minecraft.recipe.book.CraftingRecipeCategory;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.RegistryWrapper;
import org.devines.paratech.ModComponents;

/** An ordinary shaped recipe whose result holds the power that was in what went into it ({@code paratech:charged}). The result must have room for all of it. */
public class ChargedRecipe extends ShapedRecipe {
	public static final MapCodec<ChargedRecipe> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		RawShapedRecipe.CODEC.forGetter(r -> r.shape), ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(r -> r.made)).apply(i, ChargedRecipe::new));
	public static final PacketCodec<RegistryByteBuf, ChargedRecipe> PACKET_CODEC = PacketCodec.tuple(RawShapedRecipe.PACKET_CODEC, r -> r.shape, ItemStack.PACKET_CODEC, r -> r.made, ChargedRecipe::new);

	private final RawShapedRecipe shape;
	private final ItemStack made;

	private ChargedRecipe(RawShapedRecipe shape, ItemStack made) {
		super("", CraftingRecipeCategory.MISC, shape, made);
		this.shape = shape;
		this.made = made;
	}

	@Override
	public ItemStack craft(CraftingRecipeInput in, RegistryWrapper.WrapperLookup registries) {
		ItemStack out = super.craft(in, registries);
		int charge = in.getStacks().stream().mapToInt(s -> s.getOrDefault(ModComponents.ENERGY, 0)).sum();   // one of each cell is used
		if (charge > 0) out.set(ModComponents.ENERGY, charge);
		return out;
	}

	@Override public RecipeSerializer<ChargedRecipe> getSerializer() { return ModRecipes.CHARGED; }
}
