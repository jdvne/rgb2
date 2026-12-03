package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** What a type drops when a baby grows up, and how the yield gene scales it. */
final class ProductionCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_production");

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.production"); }
	@Override public Renderer getIcon() { return EntryStacks.of(Items.DIRT); }
	@Override public int getDisplayHeight() { return 62; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return 180; }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		PackCore.signal("cheloniculture:rei_production");
		TurtleType type = display.type();
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));
		int x = bounds.x + 10, y = bounds.y + 6;
		out.add(Draw.turtle(x + 1, y + 1, type).markInput());
		out.add(Widgets.createArrow(new Point(x + 24, y)).disableAnimation());
		out.add(Widgets.createSlot(new Point(x + 55, y + 1)).entries(drops(type)).markOutput());
		out.add(Draw.slot(x + 75, y + 1, EntryStacks.of(new ItemStack(Items.TURTLE_SCUTE))).markOutput());
		out.add(Draw.left(x + 97, y + 5, Draw.tr("on_grow_up")));
		out.add(Draw.centered(bounds.getCenterX(), bounds.y + 29, Draw.tr("yield_scales", Text.translatable(Gene.YIELD.langKey()))));
		out.add(Draw.centered(bounds.getCenterX(), bounds.y + 40, Text.literal(yieldTable(type))));
		out.add(Draw.centered(bounds.getCenterX(), bounds.y + 51, Draw.tr("yield_cap", (int) type.cap(Gene.YIELD))));
		return out;
	}

	/** Every possible drop; REI cycles through them in the slot (rainbow drops a random one). */
	static EntryIngredient drops(TurtleType type) {
		return EntryIngredient.of(TurtleHooks.dropItems(type).stream().map(EntryStacks::of).toList());
	}

	/** e.g. "0-4: x1  5-7: x2  8-10: x3", read off the same function the game uses (whole levels). */
	static String yieldTable(TurtleType type) {
		StringBuilder sb = new StringBuilder();
		int from = 0, cap = (int) type.cap(Gene.YIELD);
		for (int level = 1; level <= cap + 1; level++) {
			int count = TurtleHooks.dropCountForYield(from);
			if (level <= cap && TurtleHooks.dropCountForYield(level) == count) continue;
			sb.append(sb.isEmpty() ? "" : "   ").append(from).append('-').append(level - 1).append(": x").append(count);
			from = level;
		}
		return sb.toString();
	}
}
