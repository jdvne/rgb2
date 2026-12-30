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
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.util.Identifier;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/** One machining table recipe. The inputs are the whole grid, row by row, empty cells included, with the pattern in the top left corner. */
public class MachiningDisplay extends BasicDisplay {
	static final CategoryIdentifier<MachiningDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "machining");

	static final DisplaySerializer<MachiningDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			EntryIngredient.codec().listOf().fieldOf("inputs").forGetter(MachiningDisplay::getInputEntries),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(MachiningDisplay::getOutputEntries),
			Identifier.CODEC.optionalFieldOf("location").forGetter(MachiningDisplay::getDisplayLocation),
			Codec.BOOL.fieldOf("anywhere").forGetter(d -> d.anywhere),
			Codec.BOOL.fieldOf("mirrored").forGetter(d -> d.mirrored)
		).apply(i, MachiningDisplay::new)),
		PacketCodec.tuple(
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), MachiningDisplay::getInputEntries,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), MachiningDisplay::getOutputEntries,
			PacketCodecs.optional(Identifier.PACKET_CODEC), MachiningDisplay::getDisplayLocation,
			PacketCodecs.BOOLEAN, d -> d.anywhere,
			PacketCodecs.BOOLEAN, d -> d.mirrored,
			MachiningDisplay::new));

	/** There is room to move the pattern on the grid, and its mirror image is a layout of its own. */
	final boolean anywhere, mirrored;

	MachiningDisplay(RecipeEntry<MachiningRecipe> recipe) {
		this(grid(recipe.value()), List.of(EntryIngredients.of(recipe.value().result())), Optional.of(recipe.id().getValue()),
			places(recipe.value()) > 1, recipe.value().layouts().size() > places(recipe.value()));
	}

	private MachiningDisplay(List<EntryIngredient> inputs, List<EntryIngredient> outputs, Optional<Identifier> location, boolean anywhere, boolean mirrored) {
		super(inputs, outputs, location);
		this.anywhere = anywhere;
		this.mirrored = mirrored;
	}

	private static List<EntryIngredient> grid(MachiningRecipe recipe) {
		Map<Integer, Ingredient> layout = recipe.layouts().getFirst();
		return IntStream.range(0, MachiningInput.WIDTH * MachiningInput.HEIGHT)
			.mapToObj(slot -> layout.containsKey(slot) ? EntryIngredients.ofIngredient(layout.get(slot)) : EntryIngredient.empty()).toList();
	}

	/** How many places on the grid the pattern fits. */
	private static int places(MachiningRecipe recipe) {
		return (MachiningInput.WIDTH - recipe.width() + 1) * (MachiningInput.HEIGHT - recipe.height() + 1);
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
