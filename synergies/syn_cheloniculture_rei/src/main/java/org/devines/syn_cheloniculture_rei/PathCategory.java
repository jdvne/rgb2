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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Only the breeding needed to get from vanilla turtles to one type (R on that turtle). */
final class PathCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_path");

	private final Map<TurtleType, TreeCanvas.View> views = new HashMap<>();

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.path"); }
	@Override public Renderer getIcon() { return TurtleEntries.of(TurtleTypes.WORLD); }
	@Override public int getMaximumDisplaysPerPage() { return 1; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return TreeCategory.pageWidth(); }
	@Override public int getDisplayHeight() { return TreeCategory.pageHeight(); }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		TurtleType goal = display.type();
		PackCore.signal("cheloniculture:rei_path");
		return List.of(Widgets.createRecipeBase(bounds),
			new TreeCanvas(bounds, TreeLayout.path(goal), views.computeIfAbsent(goal, g -> new TreeCanvas.View()), goal));
	}
}
