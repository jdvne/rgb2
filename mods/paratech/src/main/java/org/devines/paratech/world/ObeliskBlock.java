package org.devines.paratech.world;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.Block;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.Blocks;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;

/**
 * Antimemetic stone: solid as ever, but nobody notices it until they are close, or have stared at it for a while, and they
 * forget it when they leave. That is all in the client's head ({@code client/ObeliskMemory}): while {@link #unnoticed}, these
 * blocks are left out when chunks are drawn. They still cast a shadow.
 */
public class ObeliskBlock extends Block {
	/** Set by the client, read by its chunk builder threads. Always false on a server, where it means nothing. */
	public static volatile boolean unnoticed;

	public ObeliskBlock(Settings settings) { super(settings); }

	public static boolean is(BlockState s) { return s.getBlock() instanceof ObeliskBlock || s.getBlock() instanceof Stairs || s.getBlock() instanceof Heart; }

	private static BlockRenderType seen() { return unnoticed ? BlockRenderType.INVISIBLE : BlockRenderType.MODEL; }

	@Override protected BlockRenderType getRenderType(BlockState state) { return seen(); }
	@Override protected int getOpacity(BlockState state) { return 15; }
	@Override protected boolean isSideInvisible(BlockState state, BlockState from, Direction side) { return from.getBlock() instanceof ObeliskBlock || super.isSideInvisible(state, from, side); }

	public static class Stairs extends StairsBlock {
		public Stairs(Settings settings) { super(Blocks.SMOOTH_BASALT.getDefaultState(), settings); }
		@Override protected BlockRenderType getRenderType(BlockState state) { return seen(); }
	}

	/** The block entity is only there for clients to find. */
	public static class Heart extends BlockWithEntity {
		private static final MapCodec<Heart> CODEC = createCodec(Heart::new);

		public Heart(Settings settings) { super(settings); }

		@Override protected MapCodec<Heart> getCodec() { return CODEC; }
		@Override protected BlockRenderType getRenderType(BlockState state) { return seen(); }
		@Override public BlockEntity createBlockEntity(BlockPos pos, BlockState state) { return new HeartEntity(pos, state); }
	}

	public static class HeartEntity extends BlockEntity {
		public HeartEntity(BlockPos pos, BlockState state) { super(ModBlocks.OBELISK_HEART_BE, pos, state); }
	}
}
