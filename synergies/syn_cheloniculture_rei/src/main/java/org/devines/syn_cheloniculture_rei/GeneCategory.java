package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.text.Text;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** Every slot gene with its symbol and effect, half of them per page. */
final class GeneCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_genes");
	static final int PER_PAGE = 9;
	private static final int ROW = 22;

	static int pages() { return Math.ceilDiv(Trait.values().length, PER_PAGE); }

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("slot_genes"); }
	@Override public Renderer getIcon() { return EntryStacks.of(ModItems.GENOME_SCANNER); }
	@Override public int getDisplayHeight() { return 10 + PER_PAGE * ROW; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return 230; }
	@Override public int getMaximumDisplaysPerPage() { return 1; }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		PackCore.signal("cheloniculture:rei_genes");
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));
		Trait[] all = Trait.values();
		int x = bounds.x + 8, y = bounds.y + 6;
		for (int i = display.page() * PER_PAGE; i < Math.min(all.length, (display.page() + 1) * PER_PAGE); i++, y += ROW) {
			Trait t = all[i];
			out.add(Draw.left(x, y, t.symbol()));
			out.add(Draw.left(x + 13, y, Text.translatable(t.langKey())));
			out.add(Draw.left(x + 13, y + 10, Text.translatable(t.descKey())));
		}
		return out;
	}
}
