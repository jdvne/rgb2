package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.ArrayList;
import java.util.List;

/** Parent pair -> offspring type with its per-hatchling chance. */
final class BreedingCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_breeding");

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.breeding"); }
	@Override public Renderer getIcon() { return TurtleEntries.of(TurtleTypes.COPPER); }
	@Override public int getDisplayHeight() { return 52; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return 166; }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		PackCore.signal("cheloniculture:rei_breeding");
		TurtleTypes.Route r = display.route();
		List<Widget> out = new ArrayList<>();
		out.add(Widgets.createRecipeBase(bounds));
		Draw.route(out, bounds.x + 10, bounds.y + 6, r);
		out.add(Draw.centered(bounds.getCenterX(), bounds.y + 28, Draw.tr(r.mutation() ? "mutation" : "cross")));
		out.add(Draw.centered(bounds.getCenterX(), bounds.y + 39, Draw.modified(r.chance())));
		return out;
	}
}
