package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Ticking;

import java.util.ArrayList;
import java.util.List;

/** Builds setups relative to an origin and a facing: {@code at(f, r, u)} is f blocks forward, r to the right and u up. Fronts face back. */
public final class Rig {
	public final ServerWorld world;
	public final BlockPos origin;
	public final Direction forward, right;

	public Rig(ServerWorld world, BlockPos origin, Direction forward) {
		this.world = world;
		this.origin = origin;
		this.forward = forward;
		this.right = forward.rotateYClockwise();
	}

	public BlockPos at(int f, int r, int u) { return origin.offset(forward, f).offset(right, r).up(u); }

	/** Smooth stone floor at u = -1 and air above it. */
	void clear(int f0, int f1, int r0, int r1, int height) {
		fill(f0, f1, r0, r1, -1, -1, Blocks.SMOOTH_STONE);
		fill(f0, f1, r0, r1, 0, height - 1, Blocks.AIR);
	}

	public void fill(int f0, int f1, int r0, int r1, int u0, int u1, Block block) {
		for (int f = f0; f <= f1; f++) for (int r = r0; r <= r1; r++) for (int u = u0; u <= u1; u++) world.setBlockState(at(f, r, u), block.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	public void set(int f, int r, int u, BlockState state) {
		if (state.contains(Properties.HORIZONTAL_FACING)) state = state.with(Properties.HORIZONTAL_FACING, forward.getOpposite());
		world.setBlockState(at(f, r, u), state, Block.NOTIFY_ALL);
	}

	public void set(int f, int r, int u, Block block) { set(f, r, u, block.getDefaultState()); }

	public BlockState get(int f, int r, int u) { return world.getBlockState(at(f, r, u)); }

	public <T extends BlockEntity> T be(int f, int r, int u, Class<T> type) { return type.cast(world.getBlockEntity(at(f, r, u))); }

	/** A machine with some RF, and items in its first slots. */
	public MachineBlockEntity machine(int f, int r, int u, Block block, int energy, ItemStack... stacks) {
		set(f, r, u, block);
		MachineBlockEntity be = be(f, r, u, MachineBlockEntity.class);
		be.setEnergy(energy);
		for (int i = 0; i < stacks.length; i++) if (!stacks[i].isEmpty()) be.setStack(i, stacks[i]);
		return be;
	}

	/** Run everything of ours in reach forward, tick by tick together. Returns how many machines ran. */
	public static int fastForward(ServerWorld world, BlockPos middle, int radius, int ticks) {
		List<BlockPos> found = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(middle.add(-radius, -6, -radius), middle.add(radius, 6, radius)))
			if (world.isPosLoaded(p) && world.getBlockEntity(p) instanceof Ticking) found.add(p.toImmutable());
		for (int t = 0; t < ticks; t++) for (BlockPos p : found) if (world.getBlockEntity(p) instanceof Ticking m) m.serverTick(world);
		return found.size();
	}
}
