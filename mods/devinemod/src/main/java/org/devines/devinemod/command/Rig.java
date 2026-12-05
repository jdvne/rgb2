package org.devines.devinemod.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.devinemod.ModBlocks;
import org.devines.devinemod.machine.MachineBlockEntity;

/**
 * Builds test setups relative to an origin and a facing: {@code at(f, r, u)} is f blocks forward, r to the right and
 * u up. Machines with a front are turned to face back toward the origin (the player).
 */
final class Rig {
	final ServerWorld world;
	final BlockPos origin;
	final Direction forward, right;

	Rig(ServerWorld world, BlockPos origin, Direction forward) {
		this.world = world;
		this.origin = origin;
		this.forward = forward;
		this.right = forward.rotateYClockwise();
	}

	BlockPos at(int f, int r, int u) { return origin.offset(forward, f).offset(right, r).up(u); }

	/** Smooth stone floor at u = -1 and air up to u = height - 1 over the box. */
	void clear(int f0, int f1, int r0, int r1, int height) {
		for (int f = f0; f <= f1; f++) for (int r = r0; r <= r1; r++) {
			world.setBlockState(at(f, r, -1), Blocks.SMOOTH_STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int u = 0; u < height; u++) world.setBlockState(at(f, r, u), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
	}

	/** Air over the whole box including the floor row (for tearing a scratch rig down). */
	void wipe(int f0, int f1, int r0, int r1, int height) {
		for (int f = f0; f <= f1; f++) for (int r = r0; r <= r1; r++)
			for (int u = -1; u < height; u++) world.setBlockState(at(f, r, u), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	void set(int f, int r, int u, BlockState state) {
		if (state.contains(Properties.HORIZONTAL_FACING)) state = state.with(Properties.HORIZONTAL_FACING, forward.getOpposite());
		world.setBlockState(at(f, r, u), state, Block.NOTIFY_ALL);
	}

	void set(int f, int r, int u, Block block) { set(f, r, u, block.getDefaultState()); }

	/** Copper dust from f0 to f1 (inclusive) along row r at height u. */
	void dust(int f0, int f1, int r, int u) {
		for (int f = f0; f <= f1; f++) set(f, r, u, ModBlocks.COPPER_DUST);
	}

	@SuppressWarnings("unchecked")
	<T extends MachineBlockEntity> T machine(int f, int r, int u) {
		return (T) world.getBlockEntity(at(f, r, u));
	}

	/** Put a machine down with some SPU and items in its slots (slot i gets stacks[i]). */
	<T extends MachineBlockEntity> T machine(int f, int r, int u, Block block, int energy, ItemStack... stacks) {
		set(f, r, u, block);
		T be = machine(f, r, u);
		be.setEnergy(energy);
		for (int i = 0; i < stacks.length; i++) if (!stacks[i].isEmpty()) be.setStack(i, stacks[i]);
		return be;
	}
}
