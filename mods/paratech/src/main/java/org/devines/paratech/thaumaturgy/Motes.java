package org.devines.paratech.thaumaturgy;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.PersistentState;
import org.devines.paratech.Tuning;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Where a world's orange motes are and when each goes, saved with the world. The clouds of a crater ask it whether theirs is still there, and it knows without the mote's chunk
 * being loaded. A mote enters itself and strikes itself out; one from before there was this list does so as soon as it is loaded.
 */
public final class Motes extends PersistentState {
	private static final Type<Motes> TYPE = new Type<>(Motes::new, Motes::read, null);
	private static final String ID = "paratech_motes";

	private record Mote(BlockPos at, long until) {}

	private final Map<UUID, Mote> all = new HashMap<>();

	private static Motes of(ServerWorld world) { return world.getPersistentStateManager().getOrCreate(TYPE, ID); }

	static void add(ServerWorld world, UUID id, BlockPos at, long until) {
		Motes motes = of(world);
		if (motes.all.containsKey(id)) return;
		motes.all.values().removeIf(m -> m.until <= world.getTime());
		motes.all.put(id, new Mote(at.toImmutable(), until));
		motes.markDirty();
	}

	static void remove(ServerWorld world, UUID id) {
		Motes motes = of(world);
		if (motes.all.remove(id) != null) motes.markDirty();
	}

	/** Whether a mote is left in the middle of the crater this place is in. */
	public static boolean near(ServerWorld world, BlockPos pos) {
		for (Mote m : of(world).all.values()) if (m.until > world.getTime() && m.at.getSquaredDistance(pos) <= (Tuning.BLAST_RADIUS + 1) * (Tuning.BLAST_RADIUS + 1)) return true;
		return false;
	}

	/** For testing: as if the world had been saved and loaded. */
	public static void reload(ServerWorld world) { world.getPersistentStateManager().set(ID, read(of(world).writeNbt(new NbtCompound(), world.getRegistryManager()), world.getRegistryManager())); }

	private static Motes read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		Motes motes = new Motes();
		for (NbtElement e : nbt.getList("Motes", NbtElement.COMPOUND_TYPE)) {
			NbtCompound one = (NbtCompound) e;
			motes.all.put(one.getUuid("Id"), new Mote(BlockPos.fromLong(one.getLong("At")), one.getLong("Until")));
		}
		return motes;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		NbtList list = new NbtList();
		all.forEach((id, mote) -> {
			NbtCompound one = new NbtCompound();
			one.putUuid("Id", id);
			one.putLong("At", mote.at.asLong());
			one.putLong("Until", mote.until);
			list.add(one);
		});
		nbt.put("Motes", list);
		return nbt;
	}
}
