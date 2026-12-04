package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import org.devines.cheloniculture.Bridge;
import org.devines.cheloniculture.TurtleHooks;

import java.util.List;

/** Creative only (no recipe): right-click a turtle to edit its gene values and slot genes. The server checks creative + op. */
public class GeneEditorItem extends Item {
	public GeneEditorItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity turtle)) return ActionResult.PASS;
		if (!user.isInCreativeMode()) return ActionResult.PASS;
		if (user.getWorld().isClient) {
			if (Bridge.openGeneEditor != null) Bridge.openGeneEditor.accept(turtle);
		} else {
			TurtleHooks.ensureGenome(turtle);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.cheloniculture.gene_editor.tooltip").formatted(Formatting.GRAY));
	}
}
