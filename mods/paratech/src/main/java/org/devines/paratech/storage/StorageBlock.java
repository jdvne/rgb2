package org.devines.paratech.storage;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

public class StorageBlock extends BlockWithEntity {
	public enum Kind {
		/** One stack of one item. */
		SLOT(1, 1, false),
		/** One stack each of 64 items, picked by hand. */
		CATALOG(64, 1, true),
		/** 64 stacks of one item. */
		BARREL(1, 64, false);

		public final int entries, stacks;
		/** Entries only take the item a player set them to, and stay set when empty. */
		public final boolean manual;

		Kind(int entries, int stacks, boolean manual) { this.entries = entries; this.stacks = stacks; this.manual = manual; }
	}

	public final Kind kind;

	public StorageBlock(Settings settings, Kind kind) {
		super(settings);
		this.kind = kind;
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new StorageBlock(s, kind)); }
	@Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
	@Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new StorageBlockEntity(pos, state); }

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof StorageBlockEntity be) player.openHandledScreen(be);
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof StorageBlockEntity be) be.scatter();
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
