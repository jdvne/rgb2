package org.devines.cheloniculture.automation;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.util.function.BiFunction;
import java.util.function.Supplier;

/** Shared block behaviour for the tank controller, nursery and tide gate; the block entity does the work. */
public class MachineBlock extends BlockWithEntity {
	private final BiFunction<BlockPos, BlockState, MachineBlockEntity> factory;
	private final Supplier<BlockEntityType<? extends MachineBlockEntity>> type;

	public MachineBlock(Settings settings, BiFunction<BlockPos, BlockState, MachineBlockEntity> factory,
			Supplier<BlockEntityType<? extends MachineBlockEntity>> type) {
		super(settings);
		this.factory = factory;
		this.type = type;
	}

	@Override
	protected MapCodec<MachineBlock> getCodec() { return createCodec(s -> new MachineBlock(s, factory, type)); }

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return factory.apply(pos, state); }

	@Override
	protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

	@Override
	@SuppressWarnings("unchecked")
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> given) {
		if (world.isClient || given != type.get()) return null;
		return (w, p, s, be) -> { if (w instanceof ServerWorld sw) ((MachineBlockEntity) be).serverTick(sw); };
	}

	@Override
	protected ActionResult onUseWithItem(ItemStack stack, BlockState state, World world, BlockPos pos, PlayerEntity player, Hand hand, BlockHitResult hit) {
		if (!(world.getBlockEntity(pos) instanceof MachineBlockEntity be) || !be.handles(stack)) return ActionResult.PASS_TO_DEFAULT_BLOCK_ACTION;
		if (!world.isClient) be.useItem(player, stack);
		return ActionResult.SUCCESS;
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof MachineBlockEntity be) be.use(player);
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world instanceof ServerWorld sw && world.getBlockEntity(pos) instanceof MachineBlockEntity be) {
			be.onBroken(sw);
			ItemScatterer.spawn(world, pos, be);
		}
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
