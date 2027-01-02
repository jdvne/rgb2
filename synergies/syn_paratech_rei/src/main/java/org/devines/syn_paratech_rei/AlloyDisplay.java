package org.devines.syn_paratech_rei;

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
import org.devines.paratech.recipe.AlloyRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.List;

/** One alloy. 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class AlloyDisplay extends VariantDisplay {
	static final CategoryIdentifier<AlloyDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "alloying");

	static final DisplaySerializer<AlloyDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(AlloyDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(AlloyDisplay::getOutputEntries),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks)
		).apply(i, AlloyDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, AlloyDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), AlloyDisplay::getOutputEntries,
			PacketCodecs.VAR_INT, d -> d.ticks,
			AlloyDisplay::new));

	final int ticks;

	AlloyDisplay(RecipeEntry<AlloyRecipe> recipe) {
		this(List.of(new Variant(recipe.id().getValue(), recipe.value().ingredients().stream().map(EntryIngredients::ofIngredient).toList())), List.of(EntryIngredients.of(recipe.value().result())),
			recipe.value().time());
	}

	private AlloyDisplay(List<Variant> variants, List<EntryIngredient> outputs, int ticks) {
		super(variants, outputs);
		this.ticks = ticks;
	}

	@Override protected Object terms() { return ticks; }
	@Override protected VariantDisplay with(List<Variant> variants) { return new AlloyDisplay(variants, getOutputEntries(), ticks); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
