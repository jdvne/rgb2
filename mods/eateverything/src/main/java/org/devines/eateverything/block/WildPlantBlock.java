package org.devines.eateverything.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.PlantBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;

/** Wild mustard and wild cabbage: plants on grass that drop their crop's seeds (or themselves, with shears). */
public class WildPlantBlock extends PlantBlock {
	public static final MapCodec<WildPlantBlock> CODEC = createCodec(WildPlantBlock::new);
	private static final VoxelShape SHAPE = Block.createCuboidShape(3, 0, 3, 13, 14, 13);

	public WildPlantBlock(Settings settings) { super(settings); }

	@Override
	protected MapCodec<WildPlantBlock> getCodec() { return CODEC; }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		Vec3d offset = state.getModelOffset(pos);
		return SHAPE.offset(offset.x, offset.y, offset.z);
	}
}
