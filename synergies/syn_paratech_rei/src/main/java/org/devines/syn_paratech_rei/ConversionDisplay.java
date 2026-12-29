package org.devines.syn_paratech_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.item.ItemStack;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.util.Identifier;
import org.devines.paratech.recipe.ConversionRecipe;

import java.util.List;
import java.util.Optional;

/** One hyper-compressed sheet or encoded ingot. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class ConversionDisplay extends BasicDisplay {
	static final CategoryIdentifier<ConversionDisplay> COMPRESSION = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "compression"), ENCODING = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "encoding");

	static final DisplaySerializer<ConversionDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(ConversionDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(ConversionDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(ConversionDisplay::getDisplayLocation),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks),
			Codec.BOOL.fieldOf("compression").forGetter(d -> d.compression)
		).apply(i, ConversionDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ConversionDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ConversionDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), ConversionDisplay::getDisplayLocation,
			PacketCodecs.VAR_INT, d -> d.ticks,
			PacketCodecs.BOOLEAN, d -> d.compression,
			ConversionDisplay::new));

	final int ticks;
	final boolean compression;

	ConversionDisplay(RecipeEntry<ConversionRecipe> recipe) {
		this(List.of(input(recipe.value())), List.of(EntryIngredients.of(recipe.value().result())), Optional.of(recipe.id().getValue()), recipe.value().time(), recipe.value().kind() == ConversionRecipe.Kind.COMPRESSION);
	}

	private static EntryIngredient input(ConversionRecipe recipe) {
		return EntryIngredients.ofItemStacks(recipe.ingredient().getMatchingItems().map(i -> new ItemStack(i, recipe.count())).toList());
	}

	private ConversionDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location, int ticks, boolean compression) {
		super(inputs, outputs, location);
		this.ticks = ticks;
		this.compression = compression;
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return compression ? COMPRESSION : ENCODING; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
