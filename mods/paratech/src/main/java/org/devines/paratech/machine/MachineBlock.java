package org.devines.paratech.machine;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.screen.NamedScreenHandlerFactory;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.function.Supplier;

/** A block around a block entity: opens its screen, ticks it on the server, drops what it holds. */
public class MachineBlock extends BlockWithEntity {
	protected final Supplier<BlockEntityType<?>> type;

	public MachineBlock(Settings settings, Supplier<BlockEntityType<?>> type) {
		super(settings);
		this.type = type;
	}

	@Override protected MapCodec<? extends BlockWithEntity> getCodec() { return createCodec(s -> new MachineBlock(s, type)); }
	@Override protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }
	@Nullable @Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return type.get().instantiate(pos, state); }

	@Nullable
	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> given) {
		return world.isClient ? null : (w, p, s, be) -> { if (be instanceof Ticking t) t.serverTick((ServerWorld) w); };
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof NamedScreenHandlerFactory factory) player.openHandledScreen(factory);
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof MachineBlockEntity be && !be.dropsItems()) be.clear();
		ItemScatterer.onStateReplaced(state, newState, world, pos);
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
