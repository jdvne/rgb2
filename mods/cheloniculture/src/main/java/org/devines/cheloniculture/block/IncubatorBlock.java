package org.devines.cheloniculture.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BlockEntityTicker;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.ItemScatterer;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModBlocks;

public class IncubatorBlock extends BlockWithEntity {
	public static final MapCodec<IncubatorBlock> CODEC = createCodec(IncubatorBlock::new);

	/** Number of clutches inside (0-3); selects how many egg clusters the model shows. */
	public static final IntProperty EGGS = IntProperty.of("eggs", 0, 3);

	public IncubatorBlock(Settings settings) {
		super(settings);
		setDefaultState(getStateManager().getDefaultState().with(EGGS, 0));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(EGGS); }

	@Override
	protected MapCodec<IncubatorBlock> getCodec() { return CODEC; }

	@Override
	public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new IncubatorBlockEntity(pos, state); }

	@Override
	protected BlockRenderType getRenderType(BlockState state) { return BlockRenderType.MODEL; }

	@Override
	public <T extends BlockEntity> BlockEntityTicker<T> getTicker(World world, BlockState state, BlockEntityType<T> type) {
		return world.isClient ? null : validateTicker(type, ModBlocks.INCUBATOR_BE, IncubatorBlockEntity::tick);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!world.isClient && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be) player.openHandledScreen(be);
		return ActionResult.SUCCESS;
	}

	@Override
	protected void onStateReplaced(BlockState state, World world, BlockPos pos, BlockState newState, boolean moved) {
		if (!state.isOf(newState.getBlock()) && world.getBlockEntity(pos) instanceof IncubatorBlockEntity be && be.eggCount() > 0) {
			// the machine's genetics can't be carried around, but give back the eggs as plain turtle eggs
			ItemScatterer.spawn(world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, new ItemStack(Items.TURTLE_EGG, be.eggCount()));
		}
		ItemScatterer.onStateReplaced(state, newState, world, pos); // spills the tag / modifier / fuel slots
		super.onStateReplaced(state, world, pos, newState, moved);
	}
}
