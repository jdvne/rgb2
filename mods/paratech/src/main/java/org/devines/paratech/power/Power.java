package org.devines.paratech.power;

import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.paratech.machine.MachineBlockEntity;

import java.util.ArrayList;
import java.util.List;

/**
 * How RF moves. Sources hand their power to the machines touching them, then to every {@link Carrier} (the Rubies synergy
 * adds copper dust). Banks never feed banks, so power can't bounce between two of them.
 */
public final class Power {
	/** Something that takes power further than the next block. */
	public interface Carrier {
		/** Hand out up to {@code budget} RF from the source at {@code from}; returns how much was taken. */
		int carry(ServerWorld world, BlockPos from, int budget, boolean fromBuffer);

		/** Whether its limit is per tick, not per push: a source that never runs out then pushes every tick, not once a second. */
		default boolean everyTick() { return false; }

		/** The source at {@code pos} went live or dead. */
		void changed(World world, BlockPos pos);
	}

	public static final List<Carrier> CARRIERS = new ArrayList<>();

	/** Push up to {@code budget} RF out of the block at {@code from}; returns how much left it. */
	public static int push(ServerWorld world, BlockPos from, int budget, boolean fromBuffer) { return push(world, from, budget, fromBuffer, true); }

	/** The same; without {@code pulse}, only through carriers that work {@link Carrier#everyTick every tick}. */
	public static int push(ServerWorld world, BlockPos from, int budget, boolean fromBuffer, boolean pulse) {
		int given = 0;
		for (Direction dir : Direction.values()) {
			if (given >= budget) return given;
			BlockPos to = from.offset(dir);
			if (world.isPosLoaded(to) && world.getBlockEntity(to) instanceof MachineBlockEntity m && m.accepts(fromBuffer)) given += m.receive(budget - given);
		}
		for (Carrier c : CARRIERS) if (given < budget && (pulse || c.everyTick())) given += c.carry(world, from, budget - given, fromBuffer);
		return given;
	}

	public static void changed(World world, BlockPos pos) { for (Carrier c : CARRIERS) c.changed(world, pos); }

	private Power() {}
}
