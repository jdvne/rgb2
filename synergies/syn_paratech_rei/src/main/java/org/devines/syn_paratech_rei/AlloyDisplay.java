package org.devines.syn_paratech_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.util.Identifier;
import org.devines.paratech.recipe.AlloyRecipe;

import java.util.List;
import java.util.Optional;

/** One alloy. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class AlloyDisplay extends BasicDisplay {
	static final CategoryIdentifier<AlloyDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "alloying");

	static final DisplaySerializer<AlloyDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(AlloyDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(AlloyDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(AlloyDisplay::getDisplayLocation),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks)
		).apply(i, AlloyDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), AlloyDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), AlloyDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), AlloyDisplay::getDisplayLocation,
			PacketCodecs.VAR_INT, d -> d.ticks,
			AlloyDisplay::new));

	final int ticks;

	AlloyDisplay(RecipeEntry<AlloyRecipe> recipe) {
		this(recipe.value().ingredients().stream().map(EntryIngredients::ofIngredient).toList(), List.of(EntryIngredients.of(recipe.value().result())),
			Optional.of(recipe.id().getValue()), recipe.value().time());
	}

	private AlloyDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location, int ticks) {
		super(inputs, outputs, location);
		this.ticks = ticks;
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
