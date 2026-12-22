package org.devines.paratech.tube;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.devines.paratech.ModComponents;
import org.devines.paratech.screen.FilterScreenHandler;

import java.util.List;

/** A list of up to nine items; only they get through. Blank, it lets everything through. Use it in hand to set it. */
public class TubeFilterItem extends Item {
	public static final int SIZE = 9;

	public TubeFilterItem(Settings settings) { super(settings); }

	public static List<Item> list(ItemStack filter) { return filter.getOrDefault(ModComponents.FILTER, List.of()); }

	/** Whether the filter (or no filter) lets the item through. */
	public static boolean passes(ItemStack filter, Item item) { return list(filter).isEmpty() || list(filter).contains(item); }

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (!world.isClient) player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, inv, p) -> new FilterScreenHandler(id, inv, stack, () -> p.getStackInHand(hand) == stack), stack.getName()));
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		if (list(stack).isEmpty()) tooltip.add(Text.translatable("tooltip.paratech.filter_blank").formatted(Formatting.GRAY));
		for (Item i : list(stack)) tooltip.add(i.getName().copy().formatted(Formatting.BLUE));
	}
}
