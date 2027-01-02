package org.devines.syn_rei_rubies;

import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.util.Identifier;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/** One layout of a machining table recipe. The inputs are the whole grid, row by row, empty cells included, with the pattern in the top left corner. */
public class MachiningDisplay extends BasicDisplay {
	static final CategoryIdentifier<MachiningDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "machining");

	static final DisplaySerializer<MachiningDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(MachiningDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(MachiningDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(MachiningDisplay::getDisplayLocation)
		).apply(i, MachiningDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), MachiningDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), MachiningDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), MachiningDisplay::getDisplayLocation,
			MachiningDisplay::new));

	private MachiningDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location) {
		super(inputs, outputs, location);
	}

	/** The recipe as written and, if its mirror image is another layout, that one too: without the recipe's id, which only one display may have. */
	static List<MachiningDisplay> of(RecipeEntry<MachiningRecipe> entry) {
		MachiningRecipe recipe = entry.value();
		List<Map<Integer, Ingredient>> layouts = recipe.layouts(); // at each place on the grid, the pattern and then its mirror image if that differs
		int places = (MachiningInput.WIDTH - recipe.width() + 1) * (MachiningInput.HEIGHT - recipe.height() + 1);
		List<EntryIngredient> result = List.of(EntryIngredients.of(recipe.result()));
		MachiningDisplay written = new MachiningDisplay(grid(layouts.getFirst()), result, Optional.of(entry.id().getValue()));
		return layouts.size() > places ? List.of(written, new MachiningDisplay(grid(layouts.get(1)), result, Optional.empty())) : List.of(written);
	}

	/** What to lay out on the grid, cell by cell. */
	List<EntryIngredient> grid() { return getInputEntries(); }

	private static List<EntryIngredient> grid(Map<Integer, Ingredient> layout) {
		return IntStream.range(0, MachiningInput.WIDTH * MachiningInput.HEIGHT)
			.mapToObj(slot -> layout.containsKey(slot) ? EntryIngredients.ofIngredient(layout.get(slot)) : EntryIngredient.empty()).toList();
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
