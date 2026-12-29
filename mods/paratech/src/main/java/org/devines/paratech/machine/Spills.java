package org.devines.paratech.machine;

import net.minecraft.block.BlockState;
import net.minecraft.block.Block;
import net.minecraft.block.BeehiveBlock;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.CampfireBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldEvents;
import net.minecraft.world.event.GameEvent;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.tube.TubeBlockEntity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Taking a block away and catching what it throws out. Every container spills in its own way as its block goes, always by
 * spawning item entities, so {@code SpillMixin} hands those over here instead of putting them in the world.
 */
public final class Spills {
	@Nullable private static List<ItemStack> caught;

	/** For the mixin: true if the entity was an item and has been caught. */
	public static boolean take(ServerWorld world, Entity entity) {
		if (caught == null || !(entity instanceof ItemEntity item) || !world.getServer().isOnThread()) return false;
		if (!item.getStack().isEmpty()) caught.add(item.getStack().copy());
		return true;
	}

	/** Break the block as {@code World.breakBlock} without drops would, and return what was in it. What its neighbors then drop stays in the world. */
	public static List<ItemStack> breakBlock(ServerWorld world, BlockPos at) {
		BlockState state = world.getBlockState(at), left = world.getFluidState(at).getBlockState();
		if (state.getBlock() instanceof BeehiveBlock && world.getBlockEntity(at) instanceof BeehiveBlockEntity hive)
			hive.angerBees(null, state, BeehiveBlockEntity.BeeState.EMERGENCY); // out they come, as when a player breaks it
		world.syncWorldEvent(WorldEvents.BLOCK_BROKEN, at, Block.getRawIdFromState(state));
		List<ItemStack> spilled = new ArrayList<>();
		caught = spilled;
		try { world.setBlockState(at, left, Block.NOTIFY_LISTENERS | Block.FORCE_STATE); } finally { caught = null; }
		// the rest of what setBlockState does with NOTIFY_ALL
		world.updateNeighbors(at, state.getBlock());
		state.prepare(world, at, Block.NOTIFY_LISTENERS);
		left.updateNeighbors(world, at, Block.NOTIFY_LISTENERS);
		left.prepare(world, at, Block.NOTIFY_LISTENERS);
		world.emitGameEvent(GameEvent.BLOCK_DESTROY, at, GameEvent.Emitter.of(state));
		return spilled;
	}

	/** What a block would throw out, as far as can be told without breaking it. What stays in its item (a shulker box) or is lost isn't counted. */
	static List<ItemStack> contents(@Nullable BlockEntity be) {
		List<ItemStack> in = new ArrayList<>();
		switch (be) {
			case null -> {}
			case StorageBlockEntity s -> in.addAll(s.contents());
			case TubeBlockEntity t -> in.addAll(t.contents());
			case LecternBlockEntity l -> in.add(l.getBook().copy());
			case CampfireBlockEntity c -> c.getItemsBeingCooked().forEach(s -> in.add(s.copy()));
			case MachineBlockEntity m when !m.dropsItems() -> {}
			case Inventory inv when !(be.getCachedState().getBlock() instanceof ShulkerBoxBlock) -> { for (int i = 0; i < inv.size(); i++) in.add(inv.getStack(i).copy()); }
			default -> {}
		}
		in.removeIf(ItemStack::isEmpty);
		return in;
	}

	private Spills() {}
}
