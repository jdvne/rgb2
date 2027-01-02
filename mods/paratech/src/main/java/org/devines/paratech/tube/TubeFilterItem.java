package org.devines.paratech.tube;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.world.World;
import org.devines.paratech.ModComponents;
import org.devines.paratech.screen.FilterScreenHandler;

import java.util.ArrayList;
import java.util.List;

/** A list of up to nine items; only they get through. Blank, it lets everything through. Use it in hand to set it. */
public class TubeFilterItem extends Item {
	public static final int SIZE = 9;

	public TubeFilterItem(Settings settings) { super(settings); }

	public static List<Item> list(ItemStack filter) { return filter.getOrDefault(ModComponents.FILTER, List.of()); }

	/** Whether the filter (or no filter) lets the item through. */
	public static boolean passes(ItemStack filter, Item item) { return list(filter).isEmpty() || list(filter).contains(item); }

	/** Put an item in place {@code at} of the list, or at its end if that is further; {@code AIR} takes out what is there. Nothing is in it twice. */
	public static void set(ItemStack filter, int at, Item item) {
		List<Item> items = new ArrayList<>(list(filter));
		if (item == Items.AIR) { if (at < items.size()) items.remove(at); }
		else if (items.contains(item)) return;
		else if (at < items.size()) items.set(at, item);
		else if (items.size() < SIZE) items.add(item);
		if (items.isEmpty()) filter.remove(ModComponents.FILTER); else filter.set(ModComponents.FILTER, List.copyOf(items));
	}

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (!world.isClient) player.openHandledScreen(new SimpleNamedScreenHandlerFactory((id, inv, p) -> new FilterScreenHandler(id, inv, stack, () -> p.getStackInHand(hand) == stack), stack.getName()));
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		for (Item i : list(stack)) tooltip.add(i.getName().copy().formatted(Formatting.BLUE));
	}
}
