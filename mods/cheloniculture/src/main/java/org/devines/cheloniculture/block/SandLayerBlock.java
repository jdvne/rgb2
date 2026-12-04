package org.devines.cheloniculture.block;

import com.mojang.serialization.MapCodec;
import net.minecraft.block.BlockState;
import net.minecraft.block.SnowBlock;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;

/**
 * Sand in layers, like snow layers: right-click with more to build it up (8 layers = a full block). Used for the gentle
 * slopes of turtle nest mounds, and craftable for building. Unlike snow it never melts.
 */
public class SandLayerBlock extends SnowBlock {
	public static final MapCodec<SandLayerBlock> CODEC = createCodec(SandLayerBlock::new);

	public SandLayerBlock(Settings settings) { super(settings); }

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public MapCodec<SnowBlock> getCodec() { return (MapCodec) CODEC; }

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {} // no melting

	@Override
	protected boolean hasRandomTicks(BlockState state) { return false; }
}
