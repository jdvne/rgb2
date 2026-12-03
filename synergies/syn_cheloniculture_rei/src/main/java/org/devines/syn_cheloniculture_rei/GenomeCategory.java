package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** One page per type: where it comes from, what it leads to, gene caps and product. Every turtle slot is clickable. */
final class GenomeCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_genome");
	private static final int ROW = 18, ROUTES_PER_PAGE = 4;

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.genome"); }
	@Override public Renderer getIcon() { return EntryStacks.of(ModItems.GENOME_SCANNER); }
	@Override public int getDisplayHeight() { return 190; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return 200; }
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
		if (type.productive()) out.add(Widgets.createSlot(new Point(bounds.getMaxX() - 24, y + 2)).entries(ProductionCategory.drops(type)).markOutput());
		y += 22;

		// The diagram's key letters, spelled out; hover says what is and isn't implemented.
		if (!type.markers().isEmpty()) {
			MutableText line = Text.empty();
			List<Text> tip = new ArrayList<>();
			for (Marker m : type.markers()) {
				if (!tip.isEmpty()) line.append("  ");
				line.append(Text.literal(m.letter + " ").append(Text.translatable(m.langKey() + ".short")).withColor(m.color & 0xFFFFFF));
				if (m == Marker.SIZE) line.append(Text.literal(" x" + type.size()).withColor(m.color & 0xFFFFFF));
				tip.add(Draw.tr("marker_tip." + m.id()));
			}
			out.add(Draw.left(x, y, line));
			out.add(Widgets.createTooltip(new Rectangle(x, y - 1, bounds.width - 16, 10), tip.toArray(Text[]::new)));
		}
		y += 11;

		List<TurtleTypes.Route> from = from(type), to = to(type);
		if (from.isEmpty() && display.page() == 0) y = section(out, x, y, "comes_from", List.of(), type == TurtleTypes.GREEN ? "wild" : "no_route");
		int start = display.page() * ROUTES_PER_PAGE, end = start + ROUTES_PER_PAGE;
		List<TurtleTypes.Route> fromHere = slice(from, start, end), toHere = slice(to, start - from.size(), end - from.size());
		if (!fromHere.isEmpty()) y = section(out, x, y, "comes_from", fromHere, "no_route");
		if (!toHere.isEmpty()) y = section(out, x, y, "leads_to", toHere, "dead_end");
		else if (to.isEmpty() && display.page() == pages(type) - 1) y = section(out, x, y, "leads_to", List.of(), "dead_end");

		// the type's gene limits, as many as fit on one line each; hover lists them all
		List<Text> limits = limits(type);
		for (int i = 0; i < limits.size(); i += 2) {
			MutableText line = limits.get(i).copy();
			if (i + 1 < limits.size()) line.append(", ").append(limits.get(i + 1));
			out.add(Draw.left(x, y, line));
			y += 9;
		}
		return out;
	}

	private static List<Text> limits(TurtleType type) {
		List<Text> out = new ArrayList<>();
		for (Gene gene : Gene.values()) {
			int min = (int) type.floor(gene), max = (int) type.cap(gene);
			if (min <= 0 && max >= Gene.MAX_LEVEL) continue;
			out.add(Draw.tr("limit", Text.translatable(gene.langKey()), min, max));
		}
		return out;
	}

	private static List<TurtleTypes.Route> from(TurtleType type) { return TurtleTypes.routes().stream().filter(r -> r.result() == type).toList(); }

	private static List<TurtleTypes.Route> to(TurtleType type) { return TurtleTypes.routes().stream().filter(r -> r.uses(type)).toList(); }

	/** Some types (red, magic, industrial) are in more recipes than fit one page. */
	static int pages(TurtleType type) { return Math.max(1, Math.ceilDiv(from(type).size() + to(type).size(), ROUTES_PER_PAGE)); }

	private static <T> List<T> slice(List<T> list, int start, int end) {
		return list.subList(Math.clamp(start, 0, list.size()), Math.clamp(end, 0, list.size()));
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
