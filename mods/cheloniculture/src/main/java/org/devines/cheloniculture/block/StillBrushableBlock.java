package org.devines.cheloniculture.block;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.BrushableBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.block.SoulSandBlock;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;

/**
 * A suspicious block that never falls, as the block it looks like doesn't: suspicious soul sand and suspicious crushed end stone. The block
 * entity, brushing and loot are vanilla's.
 */
public class StillBrushableBlock extends BrushableBlock {
	public static final MapCodec<StillBrushableBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
		Registries.BLOCK.getCodec().fieldOf("turns_into").forGetter(BrushableBlock::getBaseBlock),
		Registries.SOUND_EVENT.getCodec().fieldOf("brush_sound").forGetter(BrushableBlock::getBrushingSound),
		Registries.SOUND_EVENT.getCodec().fieldOf("brush_completed_sound").forGetter(BrushableBlock::getBrushingCompleteSound),
		com.mojang.serialization.Codec.BOOL.optionalFieldOf("finds_float", false).forGetter(b -> b.findsFloat),
		createSettingsCodec()
	).apply(i, StillBrushableBlock::new));
	private static final VoxelShape SUNKEN = Block.createCuboidShape(0, 0, 0, 16, 14, 16);

	/** What is brushed out hangs in the air where it came out ({@code mixin/BrushableBlockEntityMixin}): under an End island it would drop into the void. */
	public final boolean findsFloat;

	public StillBrushableBlock(Block turnsInto, SoundEvent brushing, SoundEvent completed, boolean findsFloat, Settings settings) {
		super(turnsInto, brushing, completed, settings);
		this.findsFloat = findsFloat;
	}

	@Override
	@SuppressWarnings({"unchecked", "rawtypes"})
	public MapCodec<BrushableBlock> getCodec() { return (MapCodec) CODEC; }

	/** Vanilla's without the fall: only the dust settling again. */
	@Override
	public void scheduledTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (world.getBlockEntity(pos) instanceof BrushableBlockEntity be) be.scheduledTick(world);
	}

	@Override
	public void randomDisplayTick(BlockState state, World world, BlockPos pos, Random random) {} // no trickle: it isn't about to fall

	/** You sink into it as far as into the soul sand around it, which would give it away. */
	@Override
	protected VoxelShape getCollisionShape(BlockState state, BlockView world, BlockPos pos, ShapeContext context) {
		return getBaseBlock() instanceof SoulSandBlock ? SUNKEN : super.getCollisionShape(state, world, pos, context);
	}

	@Override
	protected VoxelShape getSidesShape(BlockState state, BlockView world, BlockPos pos) { return net.minecraft.util.shape.VoxelShapes.fullCube(); }
}
