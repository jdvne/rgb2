package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.FlowerbedBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import org.devines.briars.Thorns;

/**
 * A briar patch: dry, twisted briars strewn on the ground, one to four to a block, as pink petals. On any solid top, not only soil. Hurts
 * whatever walks over it more than any growing briar does, but only where it lies (a quarter of the block for each), and doesn't slow.
 */
public class BriarPatchBlock extends FlowerbedBlock {
	public static final MapCodec<FlowerbedBlock> CODEC = createCodec(BriarPatchBlock::new);

	public BriarPatchBlock(Settings settings) { super(settings); }

	@Override
	public MapCodec<FlowerbedBlock> getCodec() { return CODEC; }

	@Override
	protected boolean canPlantOnTop(BlockState floor, BlockView world, BlockPos pos) { return floor.isSideSolidFullSquare(world, pos, Direction.UP); }

	/** What has to be touched to be hurt: jumping over it, or walking past a lone piece, is safe. */
	@Override
	protected VoxelShape getInsideCollisionShape(BlockState state, World world, BlockPos pos) { return state.getOutlineShape(world, pos); }

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) { BriarBushBlock.hurtMoving(world, entity, Thorns.PATCH_DAMAGE); }

	@Override
	public BlockState onBreak(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		BriarBushBlock.prickBareHands(world, player);
		return super.onBreak(world, pos, state, player);
	}

	/** It is dead: bone meal does nothing. */
	@Override
	public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) { return false; }
}
