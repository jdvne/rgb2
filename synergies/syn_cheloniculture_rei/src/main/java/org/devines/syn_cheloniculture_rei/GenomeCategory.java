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
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** One page per type: where it comes from, what it leads to, gene caps and product. Every turtle slot is clickable. */
final class GenomeCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_genome");
	private static final int ROW = 18;

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.genome"); }
	@Override public Renderer getIcon() { return EntryStacks.of(ModItems.GENOME_SCANNER); }
	@Override public int getDisplayHeight() { return 138; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return 160; }
	@Override public int getMaximumDisplaysPerPage() { return 1; }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		TurtleType type = display.type();
		PackCore.signal("cheloniculture:rei_genome:" + type.id());
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));
		int x = bounds.x + 8, y = bounds.y + 5;

		out.add(Draw.turtle(x + 1, y + 2, type));
		out.add(Draw.left(x + 24, y + 1, TurtleEntries.name(type)));
		String flag = type.harmful() ? "harmful" : type.productive() ? "productive" : "plain";
		out.add(Draw.left(x + 24, y + 11, Draw.tr(flag, TurtleTypes.generation(type))));
		// What it also drops sits in the header's right corner.
		if (TurtleHooks.dropItem(type) != null) out.add(Draw.slot(bounds.getMaxX() - 24, y + 2, EntryStacks.of(TurtleHooks.dropItem(type))).markOutput());
		y += 23;

		List<TurtleTypes.Route> from = TurtleTypes.routes().stream().filter(r -> r.result() == type).toList();
		List<TurtleTypes.Route> to = TurtleTypes.routes().stream().filter(r -> r.uses(type)).toList();
		y = section(out, x, y, "comes_from", from, type == TurtleTypes.GREEN ? "wild" : "no_route");
		y = section(out, x, y, "leads_to", to, "dead_end");

		List<Text> caps = new ArrayList<>();
		for (Gene gene : Gene.values()) {
			if (type.cap(gene) < Gene.MAX_LEVEL) caps.add(Draw.tr("cap", Text.translatable(gene.langKey()), (int) type.cap(gene)));
		}
		if (caps.isEmpty()) caps.add(Draw.tr("no_caps", (int) Gene.MAX_LEVEL));
		for (Text line : caps) { out.add(Draw.left(x, y, line)); y += 9; }
		return out;
	}

	private static int section(List<Widget> out, int x, int y, String title, List<TurtleTypes.Route> routes, String emptyKey) {
		out.add(Draw.left(x, y, Draw.tr(title)));
		y += 9;
		if (routes.isEmpty()) {
			out.add(Draw.left(x + 4, y, Draw.tr(emptyKey)));
			return y + 12;
		}
		for (TurtleTypes.Route r : routes) { Draw.route(out, x, y, r); y += ROW; }
		return y + 1;
	}
}
