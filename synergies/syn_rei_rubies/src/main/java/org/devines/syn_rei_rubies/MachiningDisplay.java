package org.devines.syn_rei_rubies;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeEntry;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** A machining table recipe, flipping between the pattern and its mirror image. A variant is the whole grid, row by row, empty cells included, with the pattern in the top left corner. */
public class MachiningDisplay extends VariantDisplay {
	static final CategoryIdentifier<MachiningDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "machining");

	static final DisplaySerializer<MachiningDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(MachiningDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(MachiningDisplay::getOutputEntries)
		).apply(i, MachiningDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, MachiningDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), MachiningDisplay::getOutputEntries,
			MachiningDisplay::new));

	private MachiningDisplay(List<Variant> variants, List<EntryIngredient> outputs) { super(variants, outputs); }

	/** The recipe as written and, if its mirror image is another layout, that one after it. */
	MachiningDisplay(RecipeEntry<MachiningRecipe> entry) { this(variants(entry), List.of(EntryIngredients.of(entry.value().result()))); }

	private static List<Variant> variants(RecipeEntry<MachiningRecipe> entry) {
		MachiningRecipe recipe = entry.value();
		List<Map<Integer, Ingredient>> layouts = recipe.layouts(); // at each place on the grid, the pattern and then its mirror image if that differs
		int places = (MachiningInput.WIDTH - recipe.width() + 1) * (MachiningInput.HEIGHT - recipe.height() + 1);
		return layouts.subList(0, layouts.size() > places ? 2 : 1).stream().map(l -> new Variant(entry.id().getValue(), grid(l))).toList();
	}

	private static List<EntryIngredient> grid(Map<Integer, Ingredient> layout) {
		return IntStream.range(0, MachiningInput.WIDTH * MachiningInput.HEIGHT)
			.mapToObj(slot -> layout.containsKey(slot) ? EntryIngredients.ofIngredient(layout.get(slot)) : EntryIngredient.empty()).toList();
	}

	@Override protected Object terms() { return List.of(); }
	@Override protected VariantDisplay with(List<Variant> variants) { return new MachiningDisplay(variants, getOutputEntries()); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
