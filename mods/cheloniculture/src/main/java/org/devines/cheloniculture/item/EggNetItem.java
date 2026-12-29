package org.devines.cheloniculture.item;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TurtleEggBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.Items;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.Clutch;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.world.NestEggs;

import java.util.List;

/**
 * Scoops a turtle egg block up whole, without cracking it: every egg in the block comes back as a turtle egg item, and a
 * clutch (laid here, or a placed nest egg) rides along as the item's parents, so placing or incubating it hatches the same
 * genomes. Uses one point of durability per scoop. That is all it does.
 */
public class EggNetItem extends Item {
	public EggNetItem(Settings settings) { super(settings); }

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		BlockPos pos = context.getBlockPos();
		BlockState state = context.getWorld().getBlockState(pos);
		if (!state.isOf(Blocks.TURTLE_EGG)) return ActionResult.PASS;
		if (!(context.getWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
		ItemStack eggs = scoop(world, pos);
		PlayerEntity player = context.getPlayer();
		if (player != null) player.getInventory().offerOrDrop(eggs);
		else net.minecraft.block.Block.dropStack(world, pos, eggs);
		world.playSound(null, pos, SoundEvents.ITEM_BUNDLE_INSERT, SoundCategory.PLAYERS, 1f, 1.2f);
		if (player != null) context.getStack().damage(1, player, LivingEntity.getSlotForHand(context.getHand()));
		return ActionResult.SUCCESS;
	}

	/** Take the egg block at {@code pos} away and return it as items (with its clutch's parents, if it has one). */
	public static ItemStack scoop(ServerWorld world, BlockPos pos) {
		BlockState state = world.getBlockState(pos);
		int n = state.get(TurtleEggBlock.EGGS);
		Clutch c = TurtleHooks.findClutch(world, pos);
		ItemStack eggs = c == null ? new ItemStack(Items.TURTLE_EGG, n) : c.mystery() ? NestEggs.egg(c.parents(), n) : NestEggs.bredEgg(c.parents(), n);
		TurtleHooks.forgetClutch(world, pos);
		world.removeBlock(pos, false);
		return eggs;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		tooltip.add(Text.translatable("item.cheloniculture.egg_net.tooltip").formatted(Formatting.GRAY));
	}
}
