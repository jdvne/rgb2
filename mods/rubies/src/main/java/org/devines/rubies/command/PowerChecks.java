package org.devines.rubies.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.enums.WireConnection;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.packcore.Power;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModItems;
import org.devines.rubies.Spu;
import org.devines.rubies.item.LithiumBatteryItem;
import org.devines.rubies.machine.MachineBlockEntity;
import org.devines.rubies.power.CopperDustBlock;
import org.devines.rubies.power.CopperWire;

import java.util.function.BiConsumer;

/** The self-test's part for what power must never do: appear, vanish, load a chunk, or be converted from old saves twice. */
final class PowerChecks {
	private static final int QUIET = Block.NOTIFY_LISTENERS | Block.FORCE_STATE;

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		numbers(check);
		ledger(r, check);
		oldSaves(r, check);
		staleGlow(r, check);
		bigField(r.world, check);
		chunkEdge(r.world, check);
	}

	private static void numbers(BiConsumer<Boolean, String> check) {
		check.accept(Spu.GENERATOR_PER_TICK * Spu.PULSE == Spu.GENERATOR_PER_SECOND && Spu.GENERATOR_TICKS_PER_SPU * Spu.GENERATOR_PER_TICK == Power.RF_PER_SPU,
			"the generator's rate divides evenly into ticks");
		for (int max : new int[]{Spu.GENERATOR_MAX, Spu.TABLE_MAX, Spu.AUTO_TABLE_MAX, Spu.MILL_MAX, Spu.BUFFER_MAX, Spu.BATTERY_MAX})
			check.accept(max <= Short.MAX_VALUE, "a store of " + max + " RF fits the 16 bits a screen gets");
	}

	/** What leaves a source arrives, to the RF, with machines nearly full and a source nearly empty. */
	private static void ledger(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 12, -3, 3, 3);
		MachineBlockEntity gen = r.machine(2, 0, 0, ModBlocks.SIMPLE_GENERATOR, 500), mill = r.machine(3, 0, 0, ModBlocks.BURR_MILL, Spu.MILL_MAX - 7);
		gen.fastForward(Spu.PULSE);
		check.accept(mill.getEnergy() == Spu.MILL_MAX && gen.getEnergy() == 493, "a mill with room for 7 RF costs the generator 7, it has " + gen.getEnergy() + " of 500");
		mill.setEnergy(0);
		gen.setEnergy(3);
		gen.fastForward(Spu.PULSE);
		check.accept(mill.getEnergy() == 3 && gen.getEnergy() == 0, "a generator gives its last 3 RF, mill got " + mill.getEnergy());

		r.clear(1, 12, -3, 3, 3);
		MachineBlockEntity[] all = {r.machine(2, 0, 0, ModBlocks.BATTERY_BUFFER, 2_345, LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, 333)), r.machine(2, 1, 0, ModBlocks.SIMPLE_GENERATOR, 1_111),
			r.machine(7, 0, 0, ModBlocks.BURR_MILL, 13), r.machine(5, 1, 0, ModBlocks.MACHINING_TABLE, 987), r.machine(5, -1, 0, ModBlocks.BATTERY_BUFFER, Spu.BUFFER_MAX - 9),
			r.machine(6, 1, 0, ModBlocks.AUTO_MACHINING_TABLE, 41)};
		r.dust(3, 6, 0, 0);
		int before = 333;
		for (MachineBlockEntity m : all) before += m.getEnergy();
		for (int t = 0; t < 30 * Spu.PULSE; t++) for (MachineBlockEntity m : all) m.fastForward(1);
		int after = LithiumBatteryItem.getEnergy(all[0].getStack(0));
		for (MachineBlockEntity m : all) after += m.getEnergy();
		check.accept(after == before, "power only moves: " + before + " RF before, " + after + " after half a minute");

		// a generator with room for less than a tick's worth keeps its fuel burning time
		MachineBlockEntity tight = r.machine(10, 0, 0, ModBlocks.SIMPLE_GENERATOR, Spu.GENERATOR_MAX - 1, new ItemStack(net.minecraft.item.Items.COAL));
		tight.fastForward(5);
		check.accept(tight.getEnergy() == Spu.GENERATOR_MAX - 1 && !tight.getStack(0).isEmpty(), "a generator without room for a tick's worth burns nothing");
	}

	/** Machines and items from when power was saved in SPU: ten RF for each, once. */
	private static void oldSaves(Rig r, BiConsumer<Boolean, String> check) {
		RegistryWrapper.WrapperLookup reg = r.world.getRegistryManager();
		r.clear(1, 12, -3, 3, 3);
		int[] full = {100, 100, 100, 500};
		Block[] blocks = {ModBlocks.SIMPLE_GENERATOR, ModBlocks.BURR_MILL, ModBlocks.MACHINING_TABLE, ModBlocks.BATTERY_BUFFER};
		for (int i = 0; i < blocks.length; i++) {
			MachineBlockEntity m = r.machine(2 + 2 * i, 0, 0, blocks[i], 0);
			NbtCompound old = m.createNbt(reg);
			old.remove("Rf");
			old.putInt("Energy", full[i]);
			m.read(old, reg);
			check.accept(m.getEnergy() == Power.spu(full[i]), blocks[i] + " saved with " + full[i] + " SPU has as much, got " + m.getEnergy() + " RF");
			for (int again = 0; again < 2; again++) m.read(m.createNbt(reg), reg);
			check.accept(m.getEnergy() == Power.spu(full[i]), blocks[i] + " is converted once, got " + m.getEnergy() + " RF after two more saves");
		}
		MachineBlockEntity gen = r.machine(2, 2, 0, ModBlocks.SIMPLE_GENERATOR, 0);
		NbtCompound burning = gen.createNbt(reg);
		burning.remove("Rf");
		burning.putInt("Energy", 7);
		burning.putInt("Progress", 10);
		gen.read(burning, reg);
		check.accept(gen.getEnergy() == 75, "half an SPU in the making counts too, got " + gen.getEnergy());

		for (String key : new String[]{"rubies:energy", "devinemod:energy"}) {
			NbtCompound item = new NbtCompound(), components = new NbtCompound();
			item.putString("id", "rubies:lithium_battery");
			item.putInt("count", 1);
			components.putInt(key, 50);
			item.put("components", components);
			ItemStack battery = ItemStack.fromNbt(reg, item).orElse(ItemStack.EMPTY);
			check.accept(LithiumBatteryItem.getEnergy(battery) == 500, "a battery saved with 50 SPU as " + key + " has as much, got " + LithiumBatteryItem.getEnergy(battery) + " RF");
			for (int again = 0; again < 2 && !battery.isEmpty(); again++) battery = ItemStack.fromNbt(reg, (NbtCompound) battery.toNbt(reg)).orElse(ItemStack.EMPTY);
			check.accept(LithiumBatteryItem.getEnergy(battery) == 500, "a battery is converted once, got " + LithiumBatteryItem.getEnergy(battery) + " RF after two more saves");
		}
	}

	private static int glow(ServerWorld world, BlockPos pos) {
		CopperWire.flush(world);
		return world.getBlockState(pos).get(CopperDustBlock.POWER);
	}

	/** Dust saved glowing, whose source is gone when its chunk comes back. */
	private static void staleGlow(Rig r, BiConsumer<Boolean, String> check) {
		r.clear(1, 12, -3, 3, 3);
		r.set(4, 0, 0, ModBlocks.COPPER_DUST);
		CopperWire.flush(r.world);
		BlockPos at = r.at(4, 0, 0);
		r.world.setBlockState(at, r.world.getBlockState(at).with(CopperDustBlock.POWER, 9), QUIET);
		CopperWire.chunkLoaded(r.world, r.world.getWorldChunk(at));
		check.accept(glow(r.world, at) == 0, "dust that loads with an old glow and no source goes dark, got " + glow(r.world, at));
	}

	/** A change at one corner of more than 4,096 dust, and a generator toward the other. */
	private static void bigField(ServerWorld world, BiConsumer<Boolean, String> check) {
		int n = 65;
		BlockPos corner = world.getSpawnPos().withY(300).add(-n / 2, 0, -n / 2), source = corner.add(58, 0, 57);
		try {
			for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) {
				world.setBlockState(corner.add(x, -1, z), Blocks.SMOOTH_STONE.getDefaultState(), QUIET);
				world.setBlockState(corner.add(x, 0, z), ModBlocks.COPPER_DUST.getDefaultState(), QUIET);
			}
			world.setBlockState(source, ModBlocks.SIMPLE_GENERATOR.getDefaultState());
			if (world.getBlockEntity(source) instanceof MachineBlockEntity m) m.setEnergy(100);
			check.accept(glow(world, source.west(8)) == 8, "a big field glows around its generator, got " + glow(world, source.west(8)));
			world.setBlockState(corner, Blocks.AIR.getDefaultState());
			check.accept(glow(world, source.west(8)) == 8, "and still does after a change far off, got " + glow(world, source.west(8)));
		} finally {
			for (int u = 0; u >= -1; u--) for (int x = 0; x < n; x++) for (int z = 0; z < n; z++) world.setBlockState(corner.add(x, u, z), Blocks.AIR.getDefaultState(), QUIET);
			CopperWire.flush(world);
		}
	}

	/** A generator lighting dust at the edge of the loaded world. */
	private static void chunkEdge(ServerWorld world, BiConsumer<Boolean, String> check) {
		// the edge that is there: making new land in the middle of a tick upsets the tests that come after this one
		ChunkPos far = new ChunkPos(world.getSpawnPos());
		while (world.getChunkManager().getWorldChunk(far.x + 1, far.z) != null) far = new ChunkPos(far.x + 1, far.z);
		WorldChunk chunk = world.getChunkManager().getWorldChunk(far.x, far.z);
		if (chunk == null) { check.accept(false, "the chunks at the world spawn are loaded"); return; }
		BlockPos dust = far.getBlockPos(15, 300, 8), source = dust.west();
		// through the chunk: World.setBlockState would tell the neighbors, and load them
		chunk.setBlockState(dust.down(), Blocks.SMOOTH_STONE.getDefaultState(), false);
		chunk.setBlockState(source, ModBlocks.SIMPLE_GENERATOR.getDefaultState(), false);
		chunk.setBlockState(dust, ModBlocks.COPPER_DUST.getDefaultState().with(CopperDustBlock.EAST, WireConnection.SIDE).with(CopperDustBlock.WEST, WireConnection.SIDE), false);
		MachineBlockEntity gen = (MachineBlockEntity) world.getBlockEntity(source);
		gen.setEnergy(100);
		check.accept(glow(world, dust) == 15, "dust at the edge of the loaded world glows, got " + glow(world, dust));
		gen.fastForward(Spu.PULSE);
		check.accept(world.getChunkManager().getWorldChunk(far.x + 1, far.z) == null, "neither the glow nor a push loads the chunk past the wire");
		for (BlockPos p : new BlockPos[]{dust, source, dust.down()}) chunk.setBlockState(p, Blocks.AIR.getDefaultState(), false);
		CopperWire.flush(world);
	}

	private PowerChecks() {}
}
