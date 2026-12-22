package org.devines.syn_rei_rubies;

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
import org.devines.rubies.recipe.GrindingRecipe;

import java.util.List;
import java.util.Optional;

/** One burr mill recipe. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class GrindingDisplay extends BasicDisplay {
	static final CategoryIdentifier<GrindingDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "grinding");

	static final DisplaySerializer<GrindingDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(GrindingDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(GrindingDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(GrindingDisplay::getDisplayLocation),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks)
		).apply(i, GrindingDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), GrindingDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), GrindingDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), GrindingDisplay::getDisplayLocation,
			PacketCodecs.VAR_INT, d -> d.ticks,
			GrindingDisplay::new));

	final int ticks;

	GrindingDisplay(RecipeEntry<GrindingRecipe> recipe) {
		this(List.of(EntryIngredients.ofIngredient(recipe.value().ingredient())), List.of(EntryIngredients.of(recipe.value().result())),
			Optional.of(recipe.id().getValue()), recipe.value().grindTime());
	}

	private GrindingDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location, int ticks) {
		super(inputs, outputs, location);
		this.ticks = ticks;
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
