package org.devines.syn_paratech_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import org.devines.paratech.recipe.ConversionRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.List;

/** One hyper-compressed sheet or encoded ingot. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class ConversionDisplay extends VariantDisplay {
	static final CategoryIdentifier<ConversionDisplay> COMPRESSION = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "compression"), ENCODING = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "encoding");

	static final DisplaySerializer<ConversionDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(ConversionDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(ConversionDisplay::getOutputEntries),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks),
			Codec.BOOL.fieldOf("compression").forGetter(d -> d.compression)
		).apply(i, ConversionDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, ConversionDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ConversionDisplay::getOutputEntries,
			PacketCodecs.VAR_INT, d -> d.ticks,
			PacketCodecs.BOOLEAN, d -> d.compression,
			ConversionDisplay::new));

	final int ticks;
	final boolean compression;

	ConversionDisplay(RecipeEntry<ConversionRecipe> recipe) {
		this(List.of(new Variant(recipe.id().getValue(), List.of(input(recipe.value())))), List.of(EntryIngredients.of(recipe.value().result())), recipe.value().time(), recipe.value().kind() == ConversionRecipe.Kind.COMPRESSION);
	}

	private static EntryIngredient input(ConversionRecipe recipe) {
		return EntryIngredients.ofItemStacks(recipe.ingredient().getMatchingItems().map(i -> new ItemStack(i, recipe.count())).toList());
	}

	private ConversionDisplay(List<Variant> variants, List<EntryIngredient> outputs, int ticks, boolean compression) {
		super(variants, outputs);
		this.ticks = ticks;
		this.compression = compression;
	}

	@Override protected Object terms() { return ticks; }
	@Override protected VariantDisplay with(List<Variant> variants) { return new ConversionDisplay(variants, getOutputEntries(), ticks, compression); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return compression ? COMPRESSION : ENCODING; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
