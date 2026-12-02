package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The whole breeding tree on one page: a column per generation, lines from parents to child, laid out from the data. */
final class TreeCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_tree");
	private static final int COL = 36, ROW = 34, MUTATION = 0xFF7A7A7A, CROSS = 0xFFD08A1E;

	/** Grid cell (column = generation, row) per type. Lone types in a column sit level with their highest parent. */
	static Map<TurtleType, int[]> layout() {
		Map<Integer, List<TurtleType>> columns = new java.util.TreeMap<>();
		for (TurtleType t : TurtleTypes.all()) columns.computeIfAbsent(TurtleTypes.generation(t), k -> new ArrayList<>()).add(t);
		Map<TurtleType, int[]> cells = new LinkedHashMap<>();
		columns.forEach((col, types) -> {
			for (int i = 0; i < types.size(); i++) {
				TurtleType t = types.get(i);
				int row = i;
				if (types.size() == 1) {
					row = TurtleTypes.routes().stream().filter(r -> r.result() == t && cells.containsKey(r.a()))
						.mapToInt(r -> Math.min(cells.get(r.a())[1], r.b() != null && cells.containsKey(r.b()) ? cells.get(r.b())[1] : Integer.MAX_VALUE))
						.min().orElse(0);
				}
				cells.put(t, new int[] {col, row});
			}
		});
		return cells;
	}

	private static int columns() { return layout().values().stream().mapToInt(c -> c[0]).max().orElse(0) + 1; }

	private static int rows() { return layout().values().stream().mapToInt(c -> c[1]).max().orElse(0) + 1; }

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.tree"); }
	@Override public Renderer getIcon() { return TurtleEntries.of(TurtleTypes.RUBY); }
	@Override public int getDisplayWidth(TurtleDisplay display) { return Math.max(150, columns() * COL + 8); }
	@Override public int getDisplayHeight() { return rows() * ROW + 30; }
	@Override public int getMaximumDisplaysPerPage() { return 1; }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		PackCore.signal("cheloniculture:rei_tree");
		Map<TurtleType, int[]> cells = layout();
		int left = bounds.getCenterX() - columns() * COL / 2 + (COL - 16) / 2, top = bounds.y + 8;
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));

		out.add(Widgets.createDrawableWidget((ctx, mouseX, mouseY, delta) -> {
			// Mutations first so the (rarer, more important) cross lines stay on top.
			for (boolean mutation : new boolean[] {true, false}) {
				for (TurtleTypes.Route r : TurtleTypes.routes()) {
					if (r.mutation() != mutation) continue;
					for (TurtleType parent : r.b() == null ? List.of(r.a()) : List.of(r.a(), r.b())) {
						int[] p = cells.get(parent), c = cells.get(r.result());
						int x1 = left + p[0] * COL + 17, y1 = top + p[1] * ROW + 8;
						int x2 = left + c[0] * COL - 1, y2 = top + c[1] * ROW + 8;
						int bend = x2 - 8, color = mutation ? MUTATION : CROSS;
						ctx.fill(x1, y1, bend + 1, y1 + 1, color);
						ctx.fill(bend, Math.min(y1, y2), bend + 1, Math.max(y1, y2) + 1, color);
						ctx.fill(bend, y2, x2, y2 + 1, color);
					}
				}
			}
		}));

		cells.forEach((type, cell) -> {
			int x = left + cell[0] * COL, y = top + cell[1] * ROW;
			out.add(Draw.turtle(x, y, type));
			TurtleTypes.routes().stream().filter(r -> r.result() == type).findFirst().ifPresent(r ->
				out.add(Draw.centered(x + 8, y + 19, Text.literal(Draw.percent(r.chance())).withColor(r.mutation() ? MUTATION : CROSS))));
		});
		out.add(Draw.centered(bounds.getCenterX(), bounds.getMaxY() - 20, Draw.tr("tree_legend")));
		out.add(Draw.centered(bounds.getCenterX(), bounds.getMaxY() - 11, Draw.tr("entry_hint")));
		return out;
	}
}
