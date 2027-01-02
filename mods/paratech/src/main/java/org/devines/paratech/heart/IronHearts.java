package org.devines.paratech.heart;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.jetbrains.annotations.Nullable;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * All Iron Heart Cores that are loaded, in any world, players' games included. What a running one is made of can't be broken: mixins ask {@link #holds} wherever vanilla is about to.
 * This class registers nothing, as vanilla code runs it even while the mod is switched off. Nothing about it is kept anywhere else, so the blocks are ordinary again the moment the core is gone or stops.
 */
public final class IronHearts {
	private static final List<WeakReference<IronHeartCoreBlockEntity>> LOADED = new CopyOnWriteArrayList<>();

	static void add(IronHeartCoreBlockEntity core) {
		LOADED.removeIf(r -> { IronHeartCoreBlockEntity other = r.get(); return other == null || other == core || other.isRemoved(); });
		LOADED.add(new WeakReference<>(core));
	}

	/** Whether this block is part of a running Iron Heart. */
	public static boolean holds(BlockView view, BlockPos pos) {
		if (LOADED.isEmpty()) return false;
		for (WeakReference<IronHeartCoreBlockEntity> r : LOADED) if (r.get() instanceof IronHeartCoreBlockEntity core && core.getWorld() == view && !core.isRemoved() && core.active() && core.covers(pos)) return true;
		return false;
	}

	/** The core of an unfinished or idle structure that this block is a part of. */
	@Nullable
	public static IronHeartCoreBlockEntity behind(World world, BlockPos pos) {
		if (LOADED.isEmpty()) return null;
		BlockState state = world.getBlockState(pos);
		if (!state.isOf(ModBlocks.IRON_SHEET_FRAME) && !state.isOf(ModBlocks.IRON_GEARBOX_FRAME) && !state.isOf(Blocks.IRON_BARS)) return null;
		for (WeakReference<IronHeartCoreBlockEntity> r : LOADED) {
			if (!(r.get() instanceof IronHeartCoreBlockEntity core) || core.getWorld() != world || core.isRemoved() || core.active()) continue;
			BlockPos d = pos.subtract(core.getPos());
			if (Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) > IronHeartStructure.REACH) continue;
			var part = IronHeartStructure.part(IronHeartStructure.nearest(world, core.getPos(), Direction.Axis.X), d.getX(), d.getY(), d.getZ());
			if (part != null && part != IronHeartStructure.Part.AIR && part.stands(state)) return core;
		}
		return null;
	}

	private IronHearts() {}
}
