package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.gui.drag.component.DraggableComponent;
import me.shedaniel.rei.api.client.gui.drag.component.DraggableComponentProviderWidget;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.view.ViewSearchBuilder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import org.devines.cheloniculture.client.TurtlePortrait;
import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * A pannable, zoomable drawing of a {@link TreeLayout}, left to right. Drag or scroll to move, buttons jump around or zoom
 * out. Hovering a turtle boxes its parents (orange) and children (blue); clicking it opens its genome page.
 */
final class TreeCanvas extends Widget implements DraggableComponentProviderWidget<Object> {
	private static final int PARENT = 0xFFFF7A00, CHILD = 0xFF1E90FF, TOP = 16, FOOT = 13;
	private static final float ZOOM_OUT = 0.5f;

	/** A jump button along the top: centers the view on {@code target}, or toggles zoom when it is null. */
	private record Jump(String key, TurtleType target, boolean goal) {
		Jump(String key, TurtleType target) { this(key, target, false); }
	}

	private static final List<Jump> JUMPS = List.of(
		new Jump("jump.start", TurtleTypes.GREEN), new Jump("jump.colors", TurtleTypes.BLACK), new Jump("jump.blocks", TurtleTypes.STONE),
		new Jump("jump.fighters", TurtleTypes.WARRIOR), new Jump("jump.mobs", TurtleTypes.MONSTER), new Jump("jump.world", TurtleTypes.WORLD),
		new Jump("jump.zoom", null));
	private static final List<Jump> PATH_JUMPS = List.of(
		new Jump("jump.start", TurtleTypes.GREEN), new Jump("jump.goal", TurtleTypes.GREEN, true), new Jump("jump.zoom", null));

	/** Where a canvas is looking; the category keeps it so reopening a page does not jump. */
	static final class View {
		double panX = Double.NaN, panY;
		float zoom = 1;
	}

	private final TreeLayout tree;
	private final View state;
	private final TurtleType goal;
	/** The path to one turtle (both parents of every cross), as opposed to the whole tree (trunk lines). */
	private final boolean path;
	private final Rectangle bounds, view;
	private boolean pressed;
	private double lastX, lastY, moved;
	private TurtleType hovered;

	TreeCanvas(Rectangle bounds, TreeLayout tree, View state, TurtleType goal) {
		this.tree = tree;
		this.state = state;
		this.goal = goal;
		this.path = goal != null;
		this.bounds = bounds;
		this.view = new Rectangle(bounds.x + 4, bounds.y + TOP, bounds.width - 8, bounds.height - TOP - FOOT);
		if (Double.isNaN(state.panX)) center(path ? goal : TurtleTypes.GREEN);
		else clamp();
	}

	@Override public List<? extends Element> children() { return List.of(); }

	@Override public boolean containsMouse(double mouseX, double mouseY) { return bounds.contains(mouseX, mouseY); }

	/**
	 * REI lets you drag a whole recipe page into its favorites panel. Claim any drag on this page with an invisible,
	 * unacceptable component, so dragging only pans the tree.
	 */
	@Override
	public DraggableComponent<Object> getHovered(DraggingContext<Screen> context, double mouseX, double mouseY) {
		if (!bounds.contains(mouseX, mouseY)) return null;
		return new DraggableComponent<>() {
			@Override public int getWidth() { return 1; }
			@Override public int getHeight() { return 1; }
			@Override public Object get() { return TreeCanvas.this; }
		};
	}

	private void center(TurtleType type) {
		TreeLayout.Node n = tree.nodes.get(type);
		state.panX = n.x() + 9 - view.width / 2.0 / state.zoom;
		state.panY = n.y() + 9 - view.height / 2.0 / state.zoom;
		clamp();
	}

	/** Keep the tree on screen; an axis that fits entirely is centered instead. */
	private void clamp() {
		state.panX = clampAxis(state.panX, tree.width, view.width / state.zoom);
		state.panY = clampAxis(state.panY, tree.height, view.height / state.zoom);
	}

	private static double clampAxis(double pan, double content, double shown) {
		return content <= shown ? (content - shown) / 2 : Math.max(0, Math.min(pan, content - shown));
	}

	private double canvasX(double screenX) { return state.panX + (screenX - view.x) / state.zoom; }

	private double canvasY(double screenY) { return state.panY + (screenY - view.y) / state.zoom; }

	/** The turtle under the mouse: a node, or (simple view) a node's small partner icon. */
	private TurtleType at(double mouseX, double mouseY) {
		if (!view.contains(mouseX, mouseY)) return null;
		double x = canvasX(mouseX), y = canvasY(mouseY);
		for (var e : tree.nodes.entrySet()) {
			TreeLayout.Node n = e.getValue();
			if (x >= n.x() - 1 && x < n.x() + 19 && y >= n.y() - 1 && y < n.y() + 19) return e.getKey();
			if (!path && n.partner() != null && x >= n.x() - 13 && x < n.x() - 1 && y >= n.y() + 11 && y < n.y() + 23) return n.partner();
		}
		return null;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		drag(mouseX, mouseY);
		hovered = at(mouseX, mouseY);
		if (hovered != null) PackCore.signal("cheloniculture:rei_tree_hover");
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		buttons(ctx, font, mouseX, mouseY);

		ctx.fill(view.x, view.y, view.getMaxX(), view.getMaxY(), 0x18000000);
		ctx.draw();
		ctx.enableScissor(view.x, view.y, view.getMaxX(), view.getMaxY());
		ctx.getMatrices().push();
		ctx.getMatrices().translate(view.x, view.y, 0);
		ctx.getMatrices().scale(state.zoom, state.zoom, 1);
		ctx.getMatrices().translate(-state.panX, -state.panY, 0);
		if (path) pathLines(ctx);
		else trunkLines(ctx);
		tree.nodes.forEach((type, n) -> { if (visible(n)) node(ctx, font, type, n); });
		if (hovered != null) highlight(ctx);
		ctx.getMatrices().pop();
		ctx.draw();
		ctx.disableScissor();

		footer(ctx, font);
	}

	private boolean visible(TreeLayout.Node n) {
		return n.x() + 40 > state.panX && n.x() - 30 < state.panX + view.width / state.zoom && n.y() + 30 > state.panY && n.y() - 10 < state.panY + view.height / state.zoom;
	}

	private void node(DrawContext ctx, TextRenderer font, TurtleType type, TreeLayout.Node n) {
		TurtlePortrait.draw(ctx, type, n.x(), n.y(), 18, 18);
		// Key letters above the portrait, name below it.
		int mx = n.x() + 9 - type.markers().size() * 2;
		for (Marker m : type.markers()) {
			small(ctx, font, Text.literal(String.valueOf(m.letter)), mx, n.y() - 6, m.color, false);
			mx += 5;
		}
		small(ctx, font, Text.literal(shortName(type)), n.x() + 9, n.y() + 19, 0xFF202020, true);
		if (n.route() == null) return;
		small(ctx, font, Text.literal(Draw.percent(n.route().chance())), n.x() - 12, n.y() + 1, 0xFF404040, true);
		if (!path && n.partner() != null) {
			small(ctx, font, Text.literal("+"), n.x() - 16, n.y() + 14, 0xFF404040, true);
			TurtlePortrait.draw(ctx, n.partner(), n.x() - 13, n.y() + 11, 12, 12);
		}
	}

	private void trunkLines(DrawContext ctx) {
		tree.nodes.forEach((type, n) -> {
			if (n.trunk() == null) return;
			TreeLayout.Node from = tree.nodes.get(n.trunk());
			link(ctx, from, n, from.x() + 23, shade(n.trunk().tint(), 0xFF));
		});
	}

	/** Both parents of every cross on the path, colored by child; hovering fades the unrelated ones. */
	private void pathLines(DrawContext ctx) {
		for (boolean front : new boolean[] {false, true}) {
			tree.nodes.forEach((type, to) -> {
				TurtleTypes.Route r = to.route();
				if (r == null) return;
				boolean related = hovered != null && (type == hovered || r.uses(hovered));
				if (related != front) return;
				int color = shade(type.tint(), related ? 0xFF : hovered != null ? 0x30 : 0xC0);
				// Stagger the vertical run by child so neighboring children's lines stay apart.
				int bend = to.x() - 16 - Math.floorMod(to.y() / 8 + type.id().length(), 12);
				for (TurtleType parent : r.b() == null || r.b() == r.a() ? List.of(r.a()) : List.of(r.a(), r.b())) {
					link(ctx, tree.nodes.get(parent), to, bend, color);
				}
			});
		}
	}

	private void link(DrawContext ctx, TreeLayout.Node from, TreeLayout.Node to, int bend, int color) {
		int x1 = from.x() + 19, y1 = from.y() + 8, x2 = to.x() - 1, y2 = to.y() + 8;
		ctx.fill(x1, y1, bend + 1, y1 + 1, color);
		ctx.fill(bend, Math.min(y1, y2), bend + 1, Math.max(y1, y2) + 1, color);
		ctx.fill(bend, y2, x2, y2 + 1, color);
	}

	private void highlight(DrawContext ctx) {
		box(ctx, tree.nodes.get(hovered), 0xFF000000);
		for (TurtleTypes.Route r : shownRoutes()) {
			if (r.result() == hovered) {
				box(ctx, tree.nodes.get(r.a()), PARENT);
				if (r.b() != null) box(ctx, tree.nodes.get(r.b()), PARENT);
			}
			if (r.uses(hovered)) box(ctx, tree.nodes.get(r.result()), CHILD);
		}
	}

	/** The path view only boxes the crosses it draws. */
	private List<TurtleTypes.Route> shownRoutes() {
		if (!path) return TurtleTypes.routes().stream().filter(r -> tree.nodes.containsKey(r.result())).toList();
		return tree.nodes.values().stream().map(TreeLayout.Node::route).filter(java.util.Objects::nonNull).toList();
	}

	private void box(DrawContext ctx, TreeLayout.Node n, int color) {
		ctx.getMatrices().push();
		ctx.getMatrices().translate(0, 0, 200); // above the 3D portraits
		ctx.drawBorder(n.x() - 2, n.y() - 1, 22, 20, color);
		ctx.drawBorder(n.x() - 1, n.y(), 20, 18, color);
		ctx.getMatrices().pop();
	}

	private List<Jump> jumps() { return path ? PATH_JUMPS : JUMPS; }

	private int buttonX(TextRenderer font, int index) {
		int x = bounds.x + 5;
		for (int i = 0; i < index; i++) x += font.getWidth(Draw.tr(jumps().get(i).key())) + 9;
		return x;
	}

	private Jump buttonAt(double mouseX, double mouseY) {
		if (mouseY < bounds.y + 3 || mouseY >= bounds.y + TOP - 2) return null;
		TextRenderer font = MinecraftClient.getInstance().textRenderer;
		for (int i = 0; i < jumps().size(); i++) {
			int x = buttonX(font, i);
			if (mouseX >= x && mouseX < x + font.getWidth(Draw.tr(jumps().get(i).key())) + 6) return jumps().get(i);
		}
		return null;
	}

	private void buttons(DrawContext ctx, TextRenderer font, int mouseX, int mouseY) {
		Jump over = buttonAt(mouseX, mouseY);
		for (int i = 0; i < jumps().size(); i++) {
			Text label = Draw.tr(jumps().get(i).key());
			int x = buttonX(font, i);
			ctx.fill(x, bounds.y + 3, x + font.getWidth(label) + 6, bounds.y + TOP - 2, jumps().get(i) == over ? 0xFF6A7FB0 : 0xFF505050);
			ctx.drawText(font, label, x + 3, bounds.y + 5, 0xFFFFFFFF, false);
		}
	}

	/** Hovering: the turtle's recipe. Otherwise: how to move and what the key letters mean. */
	private void footer(DrawContext ctx, TextRenderer font) {
		Text line;
		if (hovered == null && path) {
			line = Draw.tr("path_summary", TurtleEntries.name(goal), tree.nodes.size() - 1);
		} else if (hovered == null) {
			MutableText key = Draw.tr("tree_help").copy();
			for (Marker m : Marker.values()) {
				key.append(" ").append(Text.literal(String.valueOf(m.letter)).withColor(m.color & 0xFFFFFF))
					.append("=").append(Text.translatable(m.langKey() + ".short"));
			}
			line = key;
		} else {
			TreeLayout.Node n = tree.nodes.get(hovered);
			TurtleTypes.Route r = n.route();
			if (r == null) line = TurtleEntries.name(hovered);
			else line = Draw.tr("tree_recipe", TurtleEntries.name(hovered), TurtleEntries.name(r.a()),
				r.b() == null ? Draw.tr("any") : TurtleEntries.name(r.b()), Draw.percent(r.chance()));
			if (n.recipes() > 1 && !path) line = line.copy().append(" ").append(Draw.tr("tree_more", n.recipes() - 1));
		}
		float scale = Math.min(1f, (bounds.width - 8f) / font.getWidth(line));
		ctx.getMatrices().push();
		ctx.getMatrices().translate(bounds.getCenterX() - font.getWidth(line) * scale / 2, bounds.getMaxY() - 11, 0);
		ctx.getMatrices().scale(scale, scale, 1);
		ctx.drawText(font, line, 0, 0, 0xFF202020, false);
		ctx.getMatrices().pop();
	}

	private void small(DrawContext ctx, TextRenderer font, Text text, int x, int y, int color, boolean centered) {
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x - (centered ? font.getWidth(text) * 0.3f : 0), y, 0);
		ctx.getMatrices().scale(0.6f, 0.6f, 1);
		ctx.drawText(font, text, 0, 0, color, false);
		ctx.getMatrices().pop();
	}

	// ---- input: press + move = drag, press + release in place = click ----------------------------------------------

	/**
	 * Polled from render rather than relying on REI to forward drag and release events to a category widget. A press and
	 * release between two frames still counts as a click.
	 */
	private void drag(int mouseX, int mouseY) {
		if (!pressed) return;
		boolean down = GLFW.glfwGetMouseButton(MinecraftClient.getInstance().getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
		if (down) {
			state.panX -= (mouseX - lastX) / state.zoom;
			state.panY -= (mouseY - lastY) / state.zoom;
			moved += Math.abs(mouseX - lastX) + Math.abs(mouseY - lastY);
			lastX = mouseX;
			lastY = mouseY;
			clamp();
			return;
		}
		pressed = false;
		TurtleType type = moved < 4 ? at(lastX, lastY) : null;
		if (type == null) return;
		MinecraftClient.getInstance().send(() -> open(type, false));
	}

	private boolean open(TurtleType type, boolean uses) {
		Widgets.produceClickSound();
		ViewSearchBuilder search = ViewSearchBuilder.builder();
		if (uses) search.addUsagesFor(TurtleEntries.of(type));
		else search.addRecipesFor(TurtleEntries.of(type)).setPreferredOpenedCategory(GenomeCategory.ID);
		return search.open();
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button != 0) return false;
		Jump jump = buttonAt(mouseX, mouseY);
		if (jump != null) {
			Widgets.produceClickSound();
			if (jump.target() != null) center(jump.goal() ? goal : jump.target());
			else {
				double cx = canvasX(view.getCenterX()), cy = canvasY(view.getCenterY());
				state.zoom = state.zoom == 1 ? ZOOM_OUT : 1;
				state.panX = cx - view.width / 2.0 / state.zoom;
				state.panY = cy - view.height / 2.0 / state.zoom;
				clamp();
			}
			return true;
		}
		if (!view.contains(mouseX, mouseY)) return false;
		pressed = true;
		lastX = mouseX;
		lastY = mouseY;
		moved = 0;
		return true;
	}

	/** Wheel scrolls up/down; with shift (or a sideways trackpad swipe) left/right. */
	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
		if (!view.contains(mouseX, mouseY)) return false;
		boolean sideways = Screen.hasShiftDown();
		state.panX -= (horizontal + (sideways ? vertical : 0)) * 24 / state.zoom;
		if (!sideways) state.panY -= vertical * 24 / state.zoom;
		clamp();
		return true;
	}

	/** R / U on a hovered turtle, like on any REI entry. */
	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (hovered == null || (keyCode != GLFW.GLFW_KEY_R && keyCode != GLFW.GLFW_KEY_U)) return false;
		return open(hovered, keyCode == GLFW.GLFW_KEY_U);
	}

	private static String shortName(TurtleType type) {
		return Text.translatable(type.langKey()).getString().replace(" Turtle", "");
	}

	/** The type's tint darkened enough to read as a line on the light panel. */
	private static int shade(int tint, int alpha) {
		return alpha << 24 | ((tint >> 16 & 255) * 2 / 3) << 16 | ((tint >> 8 & 255) * 2 / 3) << 8 | (tint & 255) * 2 / 3;
	}
}
