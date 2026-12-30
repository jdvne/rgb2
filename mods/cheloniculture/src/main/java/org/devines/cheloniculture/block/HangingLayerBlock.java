package org.devines.cheloniculture.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.SnowBlock;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.WorldView;

/**
 * Layers like the {@link SandLayerBlock}'s that can also hang from the block above: put against a ceiling they build up downward. Crushed end
 * stone, which doesn't fall, for the nests under the End's islands.
 */
public class HangingLayerBlock extends SandLayerBlock {
	public static final MapCodec<HangingLayerBlock> CODEC = createCodec(HangingLayerBlock::new);
	public static final BooleanProperty HANGING = net.minecraft.state.property.Properties.HANGING;

	private static final VoxelShape[] HUNG = new VoxelShape[MAX_LAYERS + 1];
	static {
		HUNG[0] = VoxelShapes.empty();
		for (int i = 1; i <= MAX_LAYERS; i++) HUNG[i] = Block.createCuboidShape(0, 16 - 2 * i, 0, 16, 16, 16);
	}

	public HangingLayerBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(HANGING, false));
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public MapCodec<SnowBlock> getCodec() { return (MapCodec) CODEC; }

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(HANGING);
	}

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(HANGING) ? HUNG[state.get(LAYERS)] : super.getOutlineShape(state, world, pos, context);
	}

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		// one layer less, as on the floor, except that hanging ones have no step to soften: what you see is what your head meets
		return state.get(HANGING) ? HUNG[state.get(LAYERS)] : super.getCollisionShape(state, world, pos, context);
	}

	@Override
	protected VoxelShape getSidesShape(BlockState state, BlockView world, BlockPos pos) {
		return state.get(HANGING) ? HUNG[state.get(LAYERS)] : super.getSidesShape(state, world, pos);
	}

	@Override
	protected VoxelShape getCameraCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return state.get(HANGING) ? HUNG[state.get(LAYERS)] : super.getCameraCollisionShape(state, world, pos, context);
	}

	@Override
	protected boolean canPlaceAt(BlockState state, WorldView world, BlockPos pos) {
		if (!state.get(HANGING)) {
			BlockState below = world.getBlockState(pos.down());
			return super.canPlaceAt(state, world, pos) && !(below.isOf(this) && below.get(HANGING) && below.get(LAYERS) < MAX_LAYERS);
		}
		BlockState above = world.getBlockState(pos.up());
		return Block.isFaceFullSquare(above.getCollisionShape(world, pos.up()), Direction.DOWN) && !(above.isOf(this) && above.get(LAYERS) < MAX_LAYERS);
	}

	@Override
	protected boolean canReplace(BlockState state, ItemPlacementContext context) {
		if (state.get(HANGING) && context.getStack().isOf(asItem()) && state.get(LAYERS) < MAX_LAYERS)
			return !context.canReplaceExisting() || context.getSide() == Direction.DOWN;
		return super.canReplace(state, context);
	}

	/** On the ceiling when put against one, or where there is no floor; more on what is there builds that up. */
	@Override
	public BlockState getPlacementState(ItemPlacementContext ctx) {
		BlockState state = super.getPlacementState(ctx);
		if (state == null || ctx.getWorld().getBlockState(ctx.getBlockPos()).isOf(this)) return state;
		BlockState hung = state.with(HANGING, true);
		boolean ceiling = ctx.getSide() == Direction.DOWN || !state.canPlaceAt(ctx.getWorld(), ctx.getBlockPos());
		return ceiling && hung.canPlaceAt(ctx.getWorld(), ctx.getBlockPos()) ? hung : state;
	}
}
