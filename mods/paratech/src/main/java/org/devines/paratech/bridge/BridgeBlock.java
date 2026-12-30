package org.devines.paratech.bridge;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.paratech.ModItems;
import org.devines.paratech.machine.PoweredBlock;

import java.util.function.Supplier;

/** Either end of a bridge. It keeps {@link Bridges} up to date and leaves clicks with a Linking Tool to the tool. */
public class BridgeBlock extends PoweredBlock {
	public final BridgeKind kind;

	public BridgeBlock(Settings settings, Supplier<BlockEntityType<?>> type, BridgeKind kind) {
		super(settings, type);
		this.kind = kind;
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		return stack.isOf(ModItems.LINKING_TOOL) ? ActionResult.PASS : super.onUseWithItem(stack, state, world, pos, player, hand, hit);
	}

	@Override
	protected void onBlockAdded(BlockState state, World world, BlockPos pos, BlockState oldState, boolean notify) {
		super.onBlockAdded(state, world, pos, oldState, notify);
		if (world instanceof ServerWorld w && !oldState.isOf(this)) Bridges.of(w).placed(pos, kind);
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (world instanceof ServerWorld w && !newState.isOf(this)) Bridges.of(w).broken(pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
