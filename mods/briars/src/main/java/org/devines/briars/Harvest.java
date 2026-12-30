package org.devines.briars;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.event.GameEvent;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.DethornedCactusBlock;
import org.devines.briars.block.ThistleBlock;
import org.devines.packcore.PackCore;

/**
 * Using an axe on something thorny cuts briars off it. A briar bush or thistle is cut down for them (whatever it drops when broken, ripe
 * berries say, still drops); a cactus only loses its thorns ({@link DethornedCactusBlock}).
 */
public final class Harvest {
	static void register() { UseBlockCallback.EVENT.register(Harvest::use); }

	/** Whether an axe gets briars off it. */
	public static boolean isThorny(BlockState state) {
		return state.getBlock() instanceof BriarBushBlock || state.getBlock() instanceof ThistleBlock || state.isOf(Blocks.CACTUS);
	}

	public static ActionResult use(PlayerEntity player, World world, Hand hand, BlockHitResult hit) {
		ItemStack axe = player.getStackInHand(hand);
		BlockPos pos = hit.getBlockPos();
		BlockState state = world.getBlockState(pos);
		if (!axe.isIn(ItemTags.AXES) || !isThorny(state) || player.isSpectator() || !player.canModifyBlocks() || !world.canPlayerModifyAt(player, pos)) return ActionResult.PASS;
		if (world instanceof ServerWorld server) {
			ItemStack briars = new ItemStack(ModBlocks.BRIAR, server.random.nextBetween(Thorns.HARVEST_MIN, Thorns.HARVEST_MAX));
			if (state.isOf(Blocks.CACTUS)) {
				server.setBlockState(pos, ModBlocks.DETHORNED_CACTUS.getDefaultState(), Block.NOTIFY_ALL); // age 0, whatever the cactus had
				server.emitGameEvent(player, GameEvent.SHEAR, pos);
				popOut(server, pos, hit.getSide().getAxis().isHorizontal() ? hit.getSide() : player.getHorizontalFacing().getOpposite(), briars);
				PackCore.signal("briars:dethorned");
			} else {
				server.breakBlock(pos, true, player);
				Block.dropStack(server, pos, briars);
				PackCore.signal("briars:harvested");
			}
			server.playSound(null, pos, SoundEvents.ITEM_AXE_STRIP, SoundCategory.BLOCKS, 1f, 1f);
			axe.damage(1, player, LivingEntity.getSlotForHand(hand));
		}
		return ActionResult.SUCCESS;
	}

	/** Out of the side that was cut and away from it, as a pumpkin's seeds: a cactus above or below that still has its thorns would destroy them. */
	private static void popOut(ServerWorld world, BlockPos pos, Direction side, ItemStack stack) {
		Random random = world.random;
		ItemEntity item = new ItemEntity(world, pos.getX() + 0.5 + side.getOffsetX() * 0.7, pos.getY() + 0.1, pos.getZ() + 0.5 + side.getOffsetZ() * 0.7, stack);
		item.setVelocity(0.08 * side.getOffsetX() + random.nextDouble() * 0.02, 0.05, 0.08 * side.getOffsetZ() + random.nextDouble() * 0.02);
		item.setToDefaultPickupDelay();
		world.spawnEntity(item);
	}

	private Harvest() {}
}
