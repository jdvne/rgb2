package org.devines.syn_cheloniculture_rei;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

/**
 * One display for all our categories: {@code inputs}/{@code outputs} drive REI's R / U lookups, {@code route} (breeding)
 * or {@code type} (genome, production) drive the drawing. Built client-side from static data, so never serialized.
 */
record TurtleDisplay(CategoryIdentifier<TurtleDisplay> category, List<EntryIngredient> inputs, List<EntryIngredient> outputs,
					 @Nullable TurtleType type, @Nullable TurtleTypes.Route route, int page) implements Display {
	TurtleDisplay(CategoryIdentifier<TurtleDisplay> category, List<EntryIngredient> inputs, List<EntryIngredient> outputs,
				  @Nullable TurtleType type, @Nullable TurtleTypes.Route route) {
		this(category, inputs, outputs, type, route, 0);
	}

	@Override public List<EntryIngredient> getInputEntries() { return inputs; }
	@Override public List<EntryIngredient> getOutputEntries() { return outputs; }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return category; }
	@Override public Optional<Identifier> getDisplayLocation() { return Optional.empty(); }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return null; }
}
