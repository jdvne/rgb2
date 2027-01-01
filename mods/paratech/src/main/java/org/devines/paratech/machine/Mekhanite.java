package org.devines.paratech.machine;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.PersistentState;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;

import java.util.List;
import java.util.Set;

/**
 * Which block a Processing Experiment 2 turns into Mekhanite. It follows from the world's seed and how often that has worked, in all dimensions together;
 * only that count is saved. The server never tells a client or its log: only {@code /paratech mekhanite} does.
 */
public final class Mekhanite extends PersistentState {
	/** One of these at a time; the others become scrap. */
	public static final List<Block> POOL = List.of(Blocks.COAL_BLOCK, Blocks.COPPER_BLOCK, Blocks.IRON_BLOCK, Blocks.GOLD_BLOCK, Blocks.EMERALD_BLOCK, Blocks.REDSTONE_BLOCK, Blocks.LAPIS_BLOCK, Blocks.DIAMOND_BLOCK, Blocks.NETHERITE_BLOCK,
		Blocks.QUARTZ_BLOCK, ModBlocks.ELECTRONUM_BLOCK, ModBlocks.CARBON_STEEL_BLOCK, ModBlocks.BLURITE_BLOCK, ModBlocks.SCRANTONUM_BLOCK, ModBlocks.BALANCE_BLOCK);
	/** All of these are a Block of Copper. */
	private static final Set<Block> COPPER = Set.of(Blocks.COPPER_BLOCK, Blocks.EXPOSED_COPPER, Blocks.WEATHERED_COPPER, Blocks.OXIDIZED_COPPER, Blocks.WAXED_COPPER_BLOCK, Blocks.WAXED_EXPOSED_COPPER, Blocks.WAXED_WEATHERED_COPPER, Blocks.WAXED_OXIDIZED_COPPER);
	private static final Type<Mekhanite> TYPE = new Type<>(Mekhanite::new, Mekhanite::read, null);

	private int made;

	public static Mekhanite of(MinecraftServer server) { return server.getOverworld().getPersistentStateManager().getOrCreate(TYPE, Paratech.MOD_ID + "_mekhanite"); }

	/** How many have been made in this world. */
	public int made() { return made; }

	public void setMade(int made) { this.made = made; markDirty(); }

	/** The place in the pool of the right block after so many successes. Never the same twice running. */
	public static int answer(long seed, int made) {
		int at = Math.floorMod(mix(seed), POOL.size());
		for (int i = 1; i <= made; i++) at = (at + 1 + Math.floorMod(mix(seed + i * 0x9E3779B97F4A7C15L), POOL.size() - 1)) % POOL.size();
		return at;
	}

	private static long mix(long z) {
		z += 0x4D656B68616E65L;
		z = (z ^ z >>> 30) * 0xBF58476D1CE4E5B9L;
		z = (z ^ z >>> 27) * 0x94D049BB133111EBL;
		return z ^ z >>> 31;
	}

	/** The right block now. */
	public Block answer(MinecraftServer server) { return POOL.get(answer(server.getOverworld().getSeed(), made)); }

	/** Where a block is in the pool, or -1. */
	public static int place(BlockState state) { return POOL.indexOf(COPPER.contains(state.getBlock()) ? Blocks.COPPER_BLOCK : state.getBlock()); }

	/** What a block becomes. If that is Mekhanite, the right block is another from now on. */
	Block process(MinecraftServer server, BlockState state) {
		int place = place(state);
		if (place < 0) return Blocks.AIR;
		if (POOL.get(place) != answer(server)) return ModBlocks.ENCODED_SCRAP;
		setMade(made + 1);
		return ModBlocks.MEKHANITE_BLOCK;
	}

	@Override
	public NbtCompound writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		nbt.putInt("Made", made);
		return nbt;
	}

	private static Mekhanite read(NbtCompound nbt, RegistryWrapper.WrapperLookup registries) {
		Mekhanite out = new Mekhanite();
		out.made = Math.max(0, nbt.getInt("Made"));
		return out;
	}
}
