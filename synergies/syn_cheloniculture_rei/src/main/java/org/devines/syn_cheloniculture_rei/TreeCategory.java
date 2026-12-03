package org.devines.syn_cheloniculture_rei;

import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.Renderer;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.packcore.PackCore;

import java.util.List;

/** The whole breeding tree on one page: one line into each type from its trunk parent, the other parent as a small "+" turtle. */
final class TreeCategory implements DisplayCategory<TurtleDisplay> {
	static final CategoryIdentifier<TurtleDisplay> ID = CategoryIdentifier.of("cheloniculture", "turtle_tree");

	private final TreeCanvas.View view = new TreeCanvas.View();

	@Override public CategoryIdentifier<TurtleDisplay> getCategoryIdentifier() { return ID; }
	@Override public Text getTitle() { return Draw.tr("category.tree"); }
	@Override public Renderer getIcon() { return TurtleEntries.of(TurtleTypes.NATURE); }
	@Override public int getMaximumDisplaysPerPage() { return 1; }
	@Override public int getDisplayWidth(TurtleDisplay display) { return pageWidth(); }
	@Override public int getDisplayHeight() { return pageHeight(); }

	@Override
	public List<Widget> setupDisplay(TurtleDisplay display, Rectangle bounds) {
		PackCore.signal("cheloniculture:rei_tree");
		return List.of(Widgets.createRecipeBase(bounds), new TreeCanvas(bounds, TreeLayout.get(), view, null));
	}

	static int pageWidth() { return Math.clamp(MinecraftClient.getInstance().getWindow().getScaledWidth() - 120, 300, 460); }

	static int pageHeight() { return Math.clamp(MinecraftClient.getInstance().getWindow().getScaledHeight() - 100, 160, 280); }
}
