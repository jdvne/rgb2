package org.devines.eateverything.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.CropBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.item.ItemConvertible;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

import java.util.function.Supplier;

/**
 * A crop with four stages, like beetroots (age 0-3). {@code slowness} n skips n-1 of every n growth ticks and divides
 * bone meal's growth the same way (1 grows like wheat; 3 like beetroots).
 */
public class FourStageCropBlock extends CropBlock {
	public static final IntProperty AGE = Properties.AGE_3;
	public static final int MAX_AGE = 3;
	private static final VoxelShape[] SHAPES = {
		Block.createCuboidShape(0, 0, 0, 16, 2, 16), Block.createCuboidShape(0, 0, 0, 16, 5, 16),
		Block.createCuboidShape(0, 0, 0, 16, 9, 16), Block.createCuboidShape(0, 0, 0, 16, 13, 16)};

	private final Supplier<ItemConvertible> seeds;
	private final int slowness;

	public FourStageCropBlock(Settings settings, Supplier<ItemConvertible> seeds, int slowness) {
		super(settings);
		this.seeds = seeds;
		this.slowness = slowness;
	}

	@Override
	public MapCodec<? extends CropBlock> getCodec() {
		return createCodec(s -> new FourStageCropBlock(s, seeds, slowness));
	}

	@Override protected IntProperty getAgeProperty() { return AGE; }

	@Override public int getMaxAge() { return MAX_AGE; }

	@Override protected ItemConvertible getSeedsItem() { return seeds.get(); }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (random.nextInt(slowness) == 0) super.randomTick(state, world, pos, random);
	}

	@Override
	protected int getGrowthAmount(World world) { return Math.max(1, super.getGrowthAmount(world) / slowness); }

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(AGE); }

	@Override
	protected VoxelShape getOutlineShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return SHAPES[getAge(state)];
	}
}
