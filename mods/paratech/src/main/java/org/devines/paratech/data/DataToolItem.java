package org.devines.paratech.data;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;

import java.util.ArrayList;
import java.util.List;

/** Records anomalies: sneak + use on a source. With a second tool in the off hand, use copies its data into this one. */
public class DataToolItem extends Item {
	public DataToolItem(Settings settings) { super(settings.maxCount(1)); }

	public static List<AnomalyData> data(ItemStack stack) { return stack.getOrDefault(ModComponents.DATA, List.of()); }

	public static boolean has(ItemStack stack, AnomalyData data) { return stack.getItem() instanceof DataToolItem && data(stack).contains(data); }

	/** Adds data the tool lacks; false if it had it all. */
	public static boolean record(ItemStack stack, List<AnomalyData> more) {
		List<AnomalyData> all = new ArrayList<>(data(stack));
		for (AnomalyData d : more) if (!all.contains(d)) all.add(d);
		if (all.size() == data(stack).size()) return false;
		all.sort(null);
		stack.set(ModComponents.DATA, List.copyOf(all));
		return true;
	}

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (player.isSneaking()) {
			BlockHitResult hit = raycast(world, player, RaycastContext.FluidHandling.ANY);
			AnomalyData found = hit.getType() == HitResult.Type.BLOCK ? AnomalyData.of(world.getBlockState(hit.getBlockPos())) : null;
			if (found == null) return ActionResult.PASS;
			if (!world.isClient) {
				boolean fresh = record(stack, List.of(found));
				player.sendMessage(Text.translatable(fresh ? "message.paratech.captured" : "message.paratech.already", found.text()).formatted(fresh ? Formatting.GREEN : Formatting.GRAY), true);
				if (fresh) {
					world.playSound(null, hit.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.6f, 1.8f);
					PackCore.signal("paratech:captured_" + found.asString());
				}
			}
			return ActionResult.SUCCESS;
		}
		ItemStack other = player.getOffHandStack();
		if (hand != Hand.MAIN_HAND || !(other.getItem() instanceof DataToolItem)) return ActionResult.PASS;
		if (!world.isClient) {
			boolean copied = record(stack, data(other));
			player.sendMessage(Text.translatable(copied ? "message.paratech.copied" : "message.paratech.nothing_to_copy").formatted(copied ? Formatting.GREEN : Formatting.GRAY), true);
		}
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		if (data(stack).isEmpty()) tooltip.add(Text.translatable("tooltip.paratech.no_data").formatted(Formatting.GRAY));
		for (AnomalyData d : data(stack)) tooltip.add(d.text().formatted(Formatting.AQUA));
	}
}
