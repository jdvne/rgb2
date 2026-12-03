package org.devines.cheloniculture.item;

import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.Saddles;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Holds one turtle as an item (unstackable, stats in the tooltip). Right-click a turtle to scoop it, a block to set it down. */
public class TurtleCarrierItem extends Item {
	public TurtleCarrierItem(Settings settings) { super(settings); }

	@Nullable
	public static StoredTurtle turtle(ItemStack stack) { return stack.get(ModComponents.TURTLE); }

	public static void set(ItemStack stack, @Nullable StoredTurtle turtle) {
		if (turtle == null) stack.remove(ModComponents.TURTLE);
		else stack.set(ModComponents.TURTLE, turtle);
	}

	@Override
	public ActionResult useOnEntity(ItemStack stack, PlayerEntity user, LivingEntity entity, Hand hand) {
		if (!(entity instanceof TurtleEntity t) || turtle(stack) != null || !t.isAlive() || t.isLeashed() || t.hasPassengers()) return ActionResult.PASS;
		if (user.getWorld().isClient) return ActionResult.SUCCESS;
		// in creative mode `stack` is a throwaway copy: writing to it would delete the turtle
		Saddles.drop((ServerWorld) user.getWorld(), t); // a packed turtle carries no saddle
		set(user.getStackInHand(hand), StoredTurtle.from(t));
		t.playSound(SoundEvents.ENTITY_ITEM_PICKUP, 1f, 1f);
		t.discard();
		return ActionResult.SUCCESS;
	}

	@Override
	public ActionResult useOnBlock(ItemUsageContext context) {
		StoredTurtle held = turtle(context.getStack());
		if (held == null) return ActionResult.PASS;
		if (!(context.getWorld() instanceof ServerWorld world)) return ActionResult.SUCCESS;
		BlockPos p = context.getBlockPos().offset(context.getSide());
		if (held.spawn(world, p.getX() + 0.5, p.getY(), p.getZ() + 0.5) == null) return ActionResult.FAIL;
		set(context.getStack(), null);
		world.playSound(null, p, SoundEvents.ENTITY_ITEM_PICKUP, net.minecraft.sound.SoundCategory.NEUTRAL, 1f, 1f);
		return ActionResult.SUCCESS;
	}

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		StoredTurtle t = turtle(stack);
		if (t == null) tooltip.add(Text.translatable("item.cheloniculture.turtle_carrier.empty").formatted(Formatting.GRAY));
		else t.describe(tooltip);
	}
}
