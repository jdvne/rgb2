package org.devines.paratech.bridge;

import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Ticking;
import org.devines.paratech.screen.BridgeScreenHandler;
import org.jetbrains.annotations.Nullable;

/** What both kinds of bridge share: finding the other end without ever loading it, and the numbers for the screen. */
public abstract class BridgeBlockEntity extends MachineBlockEntity implements Ticking {
	/** What it is doing, for the screen. */
	public enum Status { UNLINKED, AWAY, READY, WORKING, POWER, FULL }

	public final BridgeKind kind;

	protected BridgeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slots, int maxEnergy, BridgeKind kind) {
		super(type, pos, state, slots, Role.SINK, maxEnergy);
		this.kind = kind;
	}

	@Nullable public BlockPos linkedTo() { return world instanceof ServerWorld w ? Bridges.of(w).partner(pos) : null; }

	/** The other end, if there is one and its chunk is there. Finding its place empty ends the link. */
	@Nullable
	protected BridgeBlockEntity partner(ServerWorld world) {
		Bridges bridges = Bridges.of(world);
		BlockPos at = bridges.partner(pos);
		// getWorldChunk only gives chunks that are ready, and never loads or waits for one
		if (at == null || !world.isPosLoaded(at) || world.getChunkManager().getWorldChunk(at.getX() >> 4, at.getZ() >> 4) == null) return null;
		if (world.getBlockEntity(at) instanceof BridgeBlockEntity b && b.kind == kind) return b;
		bridges.broken(at);
		return null;
	}

	/** Its own part of {@link #status}, once the other end is there. */
	protected abstract Status working();

	public Status status() {
		if (!(world instanceof ServerWorld w)) return Status.UNLINKED;
		boolean there = partner(w) != null; // first: it may end the link
		return there ? working() : linkedTo() == null ? Status.UNLINKED : Status.AWAY;
	}

	/** 0 energy, 1 status, 2 to 4 where the other end is, 5 how far. */
	@Override protected int guiValues() { return 6; }

	@Override
	protected int guiValue(int i) {
		if (i == 0) return energy;
		if (i == 1) return status().ordinal();
		BlockPos at = linkedTo();
		return at == null ? 0 : i == 2 ? at.getX() : i == 3 ? at.getY() : i == 4 ? at.getZ() : BridgeKind.distance(pos, at);
	}

	@Override public ScreenHandler createMenu(int syncId, PlayerInventory inv, PlayerEntity player) { return new BridgeScreenHandler(syncId, inv, this); }
}
