package org.devines.eateverything.block;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Fertilizable;
import net.minecraft.block.VineBlock;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.StateManager;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.util.ActionResult;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.event.GameEvent;
import org.devines.eateverything.ModFoods;

/**
 * A vine that spreads exactly like vanilla vines (it is one) and, every so often, fruits: a ripe vine shows red
 * peppercorns. Use it to pick 1-2 peppercorns (it goes back to unripe); breaking a ripe one drops 1-3. Bone meal ripens it.
 */
public class PeppercornVineBlock extends VineBlock implements Fertilizable {
	public static final BooleanProperty RIPE = BooleanProperty.of("ripe");
	/** On a random tick, an unripe vine ripens with 1 in this chance (vanilla vines get a random tick about every 68 s). */
	public static final int RIPEN_CHANCE = 8;

	public PeppercornVineBlock(Settings settings) {
		super(settings);
		setDefaultState(getDefaultState().with(RIPE, false));
	}

	@Override
	protected void appendProperties(StateManager.Builder<Block, BlockState> builder) {
		super.appendProperties(builder);
		builder.add(RIPE);
	}

	@Override
	protected void randomTick(BlockState state, ServerWorld world, BlockPos pos, Random random) {
		if (!state.get(RIPE) && random.nextInt(RIPEN_CHANCE) == 0) {
			world.setBlockState(pos, state.with(RIPE, true), Block.NOTIFY_LISTENERS);
			return;
		}
		super.randomTick(state, world, pos, random);
	}

	@Override
	protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
		if (!state.get(RIPE)) return super.onUse(state, world, pos, player, hit);
		if (world instanceof ServerWorld) pick(world, pos, state, player);
		return ActionResult.SUCCESS;
	}

	/** Drops 1-2 peppercorns from a ripe vine and makes it unripe. */
	public static void pick(World world, BlockPos pos, BlockState state, PlayerEntity player) {
		dropStack(world, pos, new ItemStack(ModFoods.PEPPERCORNS, 1 + world.random.nextInt(2)));
		world.playSound(null, pos, SoundEvents.BLOCK_SWEET_BERRY_BUSH_PICK_BERRIES, SoundCategory.BLOCKS, 1f, 0.8f + world.random.nextFloat() * 0.4f);
		BlockState picked = state.with(RIPE, false);
		world.setBlockState(pos, picked, Block.NOTIFY_LISTENERS);
		world.emitGameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Emitter.of(player, picked));
	}

	@Override public boolean isFertilizable(WorldView world, BlockPos pos, BlockState state) { return !state.get(RIPE); }

	@Override public boolean canGrow(World world, Random random, BlockPos pos, BlockState state) { return true; }

	@Override
	public void grow(ServerWorld world, Random random, BlockPos pos, BlockState state) {
		world.setBlockState(pos, state.with(RIPE, true), Block.NOTIFY_LISTENERS);
	}
}
