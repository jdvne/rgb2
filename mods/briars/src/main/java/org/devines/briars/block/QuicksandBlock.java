package org.devines.briars.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ai.pathing.NavigationType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.briars.Quicksand;

/** Quicksand: looks like a block of wet sand, holds nothing up. What it does to whoever is in it is in {@link Quicksand}. */
public class QuicksandBlock extends Block {
	public static final MapCodec<QuicksandBlock> CODEC = createCodec(QuicksandBlock::new);

	public QuicksandBlock(Settings settings) { super(settings); }

	@Override
	protected MapCodec<QuicksandBlock> getCodec() { return CODEC; }

	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) { return VoxelShapes.empty(); }

	@Override
	protected void onEntityCollision(BlockState state, World world, BlockPos pos, Entity entity) { Quicksand.hold(state, world, pos, entity); }

	@Override
	protected boolean canPathfindThrough(BlockState state, NavigationType type) { return false; }

	/** The other tell besides its look: a bubble now and then. */
	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {
		if (random.nextInt(24) == 0 && world.getBlockState(pos.up()).isAir())
			world.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + random.nextDouble(), pos.getY() + 1.02, pos.getZ() + random.nextDouble(), 0, 0.01, 0);
	}
}
