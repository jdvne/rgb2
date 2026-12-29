package org.devines.syn_paratech_rei;

import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.item.Item;
import org.devines.paratech.ModItems;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataSources;

import java.util.Arrays;
import java.util.List;

/** How to get one tier of data: whatever holds it goes in, a tool with it comes out. Made on the client, so there is nothing to send. */
public class DataDisplay extends BasicDisplay {
	static final CategoryIdentifier<DataDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "data");

	final AnomalyData data;

	private DataDisplay(AnomalyData data, List<Item> sources) {
		super(sources.stream().map(EntryIngredients::of).toList(), List.of(EntryIngredients.of(ModItems.tool(data))));
		this.data = data;
	}

	/** One for every kind and tier there is. */
	static List<DataDisplay> all() {
		var sources = DataSources.items();
		return Arrays.stream(AnomalyData.values()).map(d -> new DataDisplay(d, sources.get(d))).toList();
	}

	/** The sources dealt out over at most {@code slots} slots, which take turns showing theirs. */
	List<EntryIngredient> dealt(int slots) {
		List<EntryIngredient> in = getInputEntries();
		return java.util.stream.IntStream.range(0, Math.min(slots, in.size()))
			.mapToObj(s -> EntryIngredient.of(java.util.stream.IntStream.range(0, in.size()).filter(i -> i % slots == s).mapToObj(in::get).flatMap(List::stream).toList())).toList();
	}

	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return null; }
}
