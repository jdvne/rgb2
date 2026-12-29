package org.devines.paratech.data;

import net.minecraft.entity.Entity;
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
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.Nullable;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModComponents;
import org.devines.paratech.Rf;

import java.util.ArrayList;
import java.util.List;

/** Records anomalies: sneak + use on a source, a monster close by, or straight down into the void. With a second tool in the off hand, use copies its data into this one. */
public class DataToolItem extends Item {
	public DataToolItem(Settings settings) { super(settings.maxCount(1)); }

	/** What it holds, without the tiers a higher one stands in for. */
	public static List<AnomalyData> data(ItemStack stack) { return best(stack.getOrDefault(ModComponents.DATA, List.of())); }

	private static List<AnomalyData> best(List<AnomalyData> all) { return all.stream().filter(d -> all.stream().noneMatch(o -> o != d && o.covers(d))).toList(); }

	public static boolean has(ItemStack stack, AnomalyData data) { return stack.getItem() instanceof DataToolItem && data(stack).stream().anyMatch(d -> d.covers(data)); }

	/** Adds data the tool lacks; false if it had it all. */
	public static boolean record(ItemStack stack, List<AnomalyData> more) {
		List<AnomalyData> all = new ArrayList<>(data(stack));
		for (AnomalyData d : more) if (all.stream().noneMatch(o -> o.covers(d))) all.add(d);
		if (all.size() == data(stack).size()) return false;
		all.sort(null);
		stack.set(ModComponents.DATA, best(all));
		return true;
	}

	/** Whether a creature is close enough to record: any part of it within {@link Rf#CAPTURE_RANGE} of the eyes. The highlights use this too. */
	public static boolean inRange(PlayerEntity player, Entity entity) { return entity.getBoundingBox().squaredMagnitude(player.getEyePos()) <= Rf.CAPTURE_RANGE * Rf.CAPTURE_RANGE; }

	/** The data in the player's crosshairs: a monster or a gateway's residue in range and plain sight, a block in reach, or the void. */
	@Nullable
	public static AnomalyData aimedAt(World world, PlayerEntity player) {
		Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
		HitResult wall = world.raycast(new RaycastContext(eye, eye.add(look.multiply(Rf.CAPTURE_RANGE)), RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		EntityHitResult mob = ProjectileUtil.raycast(player, eye, wall.getPos(), player.getBoundingBox().expand(Rf.CAPTURE_RANGE), e -> AnomalyData.of(e) != null, eye.squaredDistanceTo(wall.getPos()));
		BlockHitResult hit = raycast(world, player, RaycastContext.FluidHandling.ANY);
		AnomalyData block = hit.getType() == HitResult.Type.BLOCK ? AnomalyData.of(world.getBlockState(hit.getBlockPos())) : null;
		if (mob != null && (block == null || eye.squaredDistanceTo(mob.getPos()) < eye.squaredDistanceTo(hit.getPos()))) return AnomalyData.of(mob.getEntity());
		return block == null && seesVoid(world, player) ? AnomalyData.NULL_1 : block;
	}

	/** Already in the void, or looking steeply down with nothing in between. */
	public static boolean seesVoid(World world, PlayerEntity player) {
		Vec3d eye = player.getEyePos(), look = player.getRotationVec(1);
		if (eye.y < world.getBottomY()) return true;
		if (look.y > -0.9) return false; // a shallow look would search chunks far away
		Vec3d floor = eye.add(look.multiply((world.getBottomY() - eye.y) / look.y));
		return world.raycast(new RaycastContext(eye, floor, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.ANY, player)).getType() == HitResult.Type.MISS;
	}

	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		ItemStack stack = player.getStackInHand(hand);
		if (player.isSneaking()) {
			AnomalyData found = aimedAt(world, player);
			if (found == null) return ActionResult.PASS;
			if (!world.isClient) {
				boolean fresh = record(stack, List.of(found));
				player.sendMessage(Text.translatable(fresh ? "message.paratech.captured" : "message.paratech.already", found.text()).formatted(fresh ? Formatting.GREEN : Formatting.GRAY), true);
				if (fresh) {
					world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_BEACON_ACTIVATE, SoundCategory.PLAYERS, 0.6f, 1.8f);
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
