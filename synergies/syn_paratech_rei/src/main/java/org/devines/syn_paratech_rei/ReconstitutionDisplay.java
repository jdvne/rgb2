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
import org.devines.paratech.ModItems;
import org.devines.paratech.recipe.ReconstitutionRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** One Reconstitution Table recipe: 13 cells (empty ones too), then the data tool (empty if it needs none). 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class ReconstitutionDisplay extends BasicDisplay {
	static final CategoryIdentifier<ReconstitutionDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "reconstitution");

	static final DisplaySerializer<ReconstitutionDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(ReconstitutionDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(ReconstitutionDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(ReconstitutionDisplay::getDisplayLocation),
			Codec.INT.fieldOf("data").forGetter(d -> d.data)
		).apply(i, ReconstitutionDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ReconstitutionDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ReconstitutionDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), ReconstitutionDisplay::getDisplayLocation,
			PacketCodecs.VAR_INT, d -> d.data,
			ReconstitutionDisplay::new));

	/** Ordinal of the {@link org.devines.paratech.data.AnomalyData} it needs, or -1 for none. */
	final int data;

	ReconstitutionDisplay(RecipeEntry<ReconstitutionRecipe> recipe) {
		this(inputs(recipe.value()), List.of(EntryIngredients.of(recipe.value().result())),
			Optional.of(recipe.id().getValue()), recipe.value().data().map(Enum::ordinal).orElse(-1));
	}

	private static List<EntryIngredient> inputs(ReconstitutionRecipe recipe) {
		List<EntryIngredient> in = new ArrayList<>();
		for (int i = 0; i < 13; i++) in.add(recipe.cell(i).map(EntryIngredients::ofIngredient).orElse(EntryIngredient.empty()));
		in.add(recipe.data().map(d -> EntryIngredients.of(ModItems.tool(d))).orElse(EntryIngredient.empty()));
		return in;
	}

	private ReconstitutionDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location, int data) {
		super(inputs, outputs, location);
		this.data = data;
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
