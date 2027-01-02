package org.devines.syn_rei_rubies;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import org.devines.rubies.recipe.GrindingRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.List;

/** One burr mill recipe, or several that grind into the same. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class GrindingDisplay extends VariantDisplay {
	static final CategoryIdentifier<GrindingDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "grinding");

	static final DisplaySerializer<GrindingDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(GrindingDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(GrindingDisplay::getOutputEntries),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks)
		).apply(i, GrindingDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, GrindingDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), GrindingDisplay::getOutputEntries,
			PacketCodecs.VAR_INT, d -> d.ticks,
			GrindingDisplay::new));

	final int ticks;

	GrindingDisplay(RecipeEntry<GrindingRecipe> recipe) {
		this(List.of(new Variant(recipe.id().getValue(), List.of(EntryIngredients.ofIngredient(recipe.value().ingredient())))), List.of(EntryIngredients.of(recipe.value().result())),
			recipe.value().grindTime());
	}

	private GrindingDisplay(List<Variant> variants, List<EntryIngredient> outputs, int ticks) {
		super(variants, outputs);
		this.ticks = ticks;
	}

	@Override protected Object terms() { return ticks; }
	@Override protected VariantDisplay with(List<Variant> variants) { return new GrindingDisplay(variants, getOutputEntries(), ticks); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
