package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.briars.Thorns;
import org.devines.packcore.PackCore;

/**
 * A thistle: the commonest briar, all over the overworld's grass. No berries, nothing to gain. It grows through four
 * looks (a spiny rosette, bolting, flowering, gone to seed) but hurts the same at each: it slows and scratches whatever
 * walks through, pricks you if you break it without shears, an axe or a sword, and only shears get it back as an item.
 */
public class ThistleBlock extends PlantBlock {
	public static final MapCodec<ThistleBlock> CODEC = createCodec(ThistleBlock::new);
	public static final IntProperty AGE = Properties.AGE_3;
	public static final int MAX_AGE = 3;
	private static final VoxelShape ROSETTE = Block.createCuboidShape(2, 0, 2, 14, 5, 14);
	private static final VoxelShape TALL = Block.createCuboidShape(3, 0, 3, 13, 14, 13);

	public ThistleBlock(Settings settings) {
		super(settings);
		setDefaultState(getStateManager().getDefaultState().with(AGE, 0));
	}

	@Override
	protected MapCodec<ThistleBlock> getCodec() { return CODEC; }

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(AGE); }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		Vec3d offset = state.getModelOffset(pos);
		return (state.get(AGE) == 0 ? ROSETTE : TALL).offset(offset.x, offset.y, offset.z);
	}

	@Override
	protected boolean hasRandomTicks(BlockState state) { return state.get(AGE) < MAX_AGE; }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (state.get(AGE) < MAX_AGE && random.nextInt(Thorns.THISTLE_GROW_CHANCE) == 0 && world.getBaseLightLevel(pos.up(), 0) >= 9)
			world.setBlockState(pos, state.cycle(AGE), Block.NOTIFY_LISTENERS);
	}

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) {
		BriarBushBlock.scratch(state, world, entity, Thorns.THISTLE_SLOW, Thorns.THISTLE_SLOW, Thorns.THISTLE_DAMAGE);
	}

	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		if (world instanceof ServerWorld server && !BriarBushBlock.isSafeTool(player.getMainHandStack())) {
			BriarBushBlock.prick(server, player);
			PackCore.signal("briars:bare_handed");
		}
		return super.onBreak(world, pos, state, player);
	}
}
