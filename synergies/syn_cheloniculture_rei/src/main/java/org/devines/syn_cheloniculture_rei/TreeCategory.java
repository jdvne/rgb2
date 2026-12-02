package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The whole breeding tree on one page, left to right, in two tabs sharing one layout. Simple: one line into each type from
 * its main parent (so nothing crosses), the second parent as a small "+" turtle. All links: a line from both parents,
 * coloured by child. Hovering a turtle names and boxes its parents; clicking it opens its genome page.
 */
final class TreeCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_tree");
	static final CategoryIdentifier<TurtleDisplay> ALL_LINKS_ID = CategoryIdentifier.of("cheloniculture", "turtle_tree_links");
	private static final int COL = 44, ROW = 44, HOVER = 0xFFFF7A00;

	private final boolean allLinks;

	TreeCategory(boolean allLinks) { this.allLinks = allLinks; }

	/** Where a type sits and which parent its branch grows from. */
	private record Place(int col, int row, String trunk) {}

	/** Hand-laid; a type not listed here is placed under its generation and branches from its first parent. */
	private static final Map<String, Place> PLACES = Map.ofEntries(
		at("green", 0, 1, ""),
		at("red", 1, 0, "green"), at("soft", 2, 0, "red"), at("nature", 3, 0, "soft"), at("dirt", 4, 0, "nature"),
		at("moss", 5, 0, "dirt"), at("gravel", 5, 1, "dirt"), at("stone", 6, 1, "gravel"), at("sand", 6, 2, "gravel"),
		at("yellow", 1, 1, "green"), at("brittle", 2, 1, "yellow"), at("magic", 3, 1, "brittle"),
		at("blue", 1, 2, "green"), at("hard", 2, 2, "blue"), at("industrial", 3, 2, "hard"));

	private static Map.Entry<String, Place> at(String id, int col, int row, String trunk) { return Map.entry(id, new Place(col, row, trunk)); }

	private static Map<TurtleType, Place> layout() {
		Map<TurtleType, Place> out = new LinkedHashMap<>();
		int spare = PLACES.values().stream().mapToInt(Place::row).max().orElse(0) + 1;
		for (TurtleType t : TurtleTypes.all()) {
			Place p = PLACES.get(t.id());
			if (p == null) p = new Place(TurtleTypes.generation(t), spare++,
				TurtleTypes.routes().stream().filter(r -> r.result() == t).map(r -> r.a().id()).findFirst().orElse(""));
			out.put(t, p);
		}
		return out;
	}

	private static int columns() { return layout().values().stream().mapToInt(Place::col).max().orElse(0) + 1; }

	private static int rows() { return layout().values().stream().mapToInt(Place::row).max().orElse(0) + 1; }

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return allLinks ? ALL_LINKS_ID : ID; }
	@Override public Text getTitle() { return Draw.tr(allLinks ? "category.tree_links" : "category.tree"); }
	@Override public Renderer getIcon() { return TurtleEntries.of(allLinks ? TurtleTypes.INDUSTRIAL : TurtleTypes.NATURE); }
	@Override public int getDisplayWidth(TurtleDisplay display) { return Math.max(150, columns() * COL + 8); }
	@Override public int getDisplayHeight() { return rows() * ROW + 24; }
	@Override public int getMaximumDisplaysPerPage() { return 1; }

	/** Branches are coloured by which of the three colour lineages they belong to. */
	private static int branchColor(TurtleType type, Map<TurtleType, Place> places) {
		for (TurtleType t = type; ; ) {
			TurtleType trunk = TurtleTypes.byId(places.get(t).trunk());
			if (trunk == TurtleTypes.GREEN || t == TurtleTypes.GREEN) {
				return t == TurtleTypes.RED ? 0xFFC0302C : t == TurtleTypes.YELLOW ? 0xFFB88A00 : t == TurtleTypes.BLUE ? 0xFF2C48B8 : 0xFF505050;
			}
			t = trunk;
		}
	}

	/** The parent that is not the trunk (the trunk itself for same-type pairs such as green x green). */
	private static TurtleType partner(TurtleTypes.Route r, TurtleType trunk) {
		if (r.b() == null) return null;
		return r.a() == trunk ? r.b() : r.a();
	}

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		if (allLinks) PackCore.signal("cheloniculture:rei_tree_links");
		else PackCore.signal("cheloniculture:rei_tree");
		Map<TurtleType, Place> places = layout();
		int left = bounds.getCenterX() - columns() * COL / 2 + (COL - 16) / 2, top = bounds.y + 7;
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));

		out.add(Widgets.createDrawableWidget((ctx, mouseX, mouseY, delta) -> {
			TurtleType hovered = at(places, left, top, mouseX, mouseY);
			if (allLinks) allLines(ctx, places, left, top, hovered);
			else trunkLines(ctx, places, left, top);

			var font = MinecraftClient.getInstance().textRenderer;
			Text footer = Draw.tr(allLinks ? "tree_legend_links" : "tree_legend");
			var route = TurtleTypes.routes().stream().filter(r -> r.result() == hovered).findFirst().orElse(null);
			if (hovered != null) {
				PackCore.signal("cheloniculture:rei_tree_hover");
				box(ctx, left, top, places.get(hovered));
				footer = TurtleEntries.name(hovered);
				if (route != null) {
					box(ctx, left, top, places.get(route.a()));
					if (route.b() != null) box(ctx, left, top, places.get(route.b()));
					footer = Draw.tr("tree_recipe", TurtleEntries.name(hovered), TurtleEntries.name(route.a()),
						route.b() == null ? Draw.tr("any") : TurtleEntries.name(route.b()), Draw.percent(route.chance()));
				}
			}
			int fx = bounds.getCenterX() - font.getWidth(footer) / 2;
			ctx.drawText(font, footer, fx, bounds.getMaxY() - 12, hovered == null ? 0xFF404040 : 0xFF000000, false);
		}));

		places.forEach((type, place) -> {
			int x = left + place.col() * COL, y = top + place.row() * ROW;
			// Not interactable: REI's own click would reopen the page you are on, so TreeClicks handles it.
			out.add(Draw.turtle(x, y, type).noInteractable());
			TurtleTypes.routes().stream().filter(r -> r.result() == type).findFirst().ifPresent(r -> {
				out.add(Draw.centered(x + 8, y + 19, Text.literal(Draw.percent(r.chance()))));
				TurtleType other = partner(r, TurtleTypes.byId(place.trunk()));
				if (allLinks || other == null) return;
				out.add(Draw.centered(x - 16, y + 13, Text.literal("+")));
				out.add(Widgets.createSlot(new Rectangle(x - 13, y + 11, 12, 12)).entry(TurtleEntries.of(other)).disableBackground().noInteractable());
			});
		});
		out.add(new Clicks(places, left, top, allLinks));
		return out;
	}

	/** The type whose slot (or, in the simple view, small partner icon) is under the mouse. */
	private static TurtleType at(Map<TurtleType, Place> places, int left, int top, double mx, double my) {
		for (var e : places.entrySet()) {
			int x = left + e.getValue().col() * COL, y = top + e.getValue().row() * ROW;
			if (mx >= x - 1 && mx < x + 17 && my >= y - 1 && my < y + 17) return e.getKey();
		}
		return null;
	}

	/** Left-click a turtle (big or small) to open its genome page. */
	private static final class Clicks extends Widget {
		private final Map<TurtleType, Place> places;
		private final int left, top;
		private final boolean allLinks;

		Clicks(Map<TurtleType, Place> places, int left, int top, boolean allLinks) {
			this.places = places;
			this.left = left;
			this.top = top;
			this.allLinks = allLinks;
		}

		@Override public List<? extends Element> children() { return List.of(); }

		@Override public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {}

		@Override
		public boolean mouseClicked(double mouseX, double mouseY, int button) {
			TurtleType type = at(places, left, top, mouseX, mouseY);
			if (type == null && !allLinks) type = partnerAt(mouseX, mouseY);
			if (type == null || button != 0) return false;
			Widgets.produceClickSound();
			return ViewSearchBuilder.builder().addRecipesFor(TurtleEntries.of(type)).setPreferredOpenedCategory(GenomeCategory.ID).open();
		}

		private TurtleType partnerAt(double mx, double my) {
			for (var e : places.entrySet()) {
				int x = left + e.getValue().col() * COL - 13, y = top + e.getValue().row() * ROW + 11;
				if (mx < x || mx >= x + 12 || my < y || my >= y + 12) continue;
				TurtleType trunk = TurtleTypes.byId(e.getValue().trunk());
				return TurtleTypes.routes().stream().filter(r -> r.result() == e.getKey()).findFirst().map(r -> partner(r, trunk)).orElse(null);
			}
			return null;
		}
	}

	private static void trunkLines(DrawContext ctx, Map<TurtleType, Place> places, int left, int top) {
		places.forEach((type, place) -> {
			if (place.trunk().isEmpty()) return;
			Place from = places.get(TurtleTypes.byId(place.trunk()));
			int x1 = left + from.col() * COL + 17, y1 = top + from.row() * ROW + 8;
			int x2 = left + place.col() * COL - 1, y2 = top + place.row() * ROW + 8;
			int bend = x1 + 4, color = branchColor(type, places);
			ctx.fill(x1, y1, bend + 2, y1 + 2, color);
			ctx.fill(bend, Math.min(y1, y2), bend + 2, Math.max(y1, y2) + 2, color);
			ctx.fill(bend, y2, x2, y2 + 2, color);
		});
	}

	/**
	 * Every parent-child link, one colour per child. A link that skips columns runs along its own lane under a row, so it
	 * never passes through a turtle. The hovered turtle's links are drawn last with the others faded.
	 */
	private static void allLines(DrawContext ctx, Map<TurtleType, Place> places, int left, int top, TurtleType hovered) {
		List<TurtleType> skipping = new ArrayList<>();
		for (TurtleTypes.Route r : TurtleTypes.routes()) {
			boolean skips = places.get(r.result()).col() > places.get(r.a()).col() + 1
				|| (r.b() != null && places.get(r.result()).col() > places.get(r.b()).col() + 1);
			if (skips && !skipping.contains(r.result())) skipping.add(r.result());
		}
		for (boolean front : new boolean[] {false, true}) {
			for (TurtleTypes.Route r : TurtleTypes.routes()) {
				if ((r.result() == hovered) != front) continue;
				int tint = r.result().tint();
				int color = 0xFF000000 | ((tint >> 16 & 255) * 3 / 4) << 16 | ((tint >> 8 & 255) * 3 / 4) << 8 | (tint & 255) * 3 / 4;
				if (hovered != null && !front) color &= 0x30FFFFFF;
				Place c = places.get(r.result());
				for (TurtleType parent : r.b() == null || r.b() == r.a() ? List.of(r.a()) : List.of(r.a(), r.b())) {
					Place p = places.get(parent);
					int x1 = left + p.col() * COL + 17, y1 = top + p.row() * ROW + 8;
					int x2 = left + c.col() * COL - 1, y2 = top + c.row() * ROW + 8;
					int bend = x2 - 4 - c.row() * 5;
					if (c.col() == p.col() + 1) {
						across(ctx, x1, bend, y1, color);
						down(ctx, bend, y1, y2, color);
					} else {
						int first = x1 + 1 + p.row() * 3;
						int lane = top + Math.min(p.row(), c.row()) * ROW + 28 + skipping.indexOf(r.result()) % 8 * 2;
						across(ctx, x1, first, y1, color);
						down(ctx, first, y1, lane, color);
						across(ctx, first, bend, lane, color);
						down(ctx, bend, lane, y2, color);
					}
					across(ctx, bend, x2, y2, color);
				}
			}
		}
	}

	private static void across(DrawContext ctx, int xa, int xb, int y, int color) {
		ctx.fill(Math.min(xa, xb), y, Math.max(xa, xb) + 1, y + 1, color);
	}

	private static void down(DrawContext ctx, int x, int ya, int yb, int color) {
		ctx.fill(x, Math.min(ya, yb), x + 1, Math.max(ya, yb) + 1, color);
	}

	private static void box(DrawContext ctx, int left, int top, Place p) {
		int x = left + p.col() * COL, y = top + p.row() * ROW;
		ctx.fill(x - 3, y - 3, x + 19, y - 1, HOVER);
		ctx.fill(x - 3, y + 17, x + 19, y + 19, HOVER);
		ctx.fill(x - 3, y - 1, x - 1, y + 17, HOVER);
		ctx.fill(x + 17, y - 1, x + 19, y + 17, HOVER);
	}
}
