package org.devines.syn_paratech_rubies;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.command.Rig;
import org.devines.paratech.command.Selftest;
import org.devines.paratech.machine.Joints;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.power.ElectronumWire;
import org.devines.paratech.power.Power;
import org.devines.paratech.world.Drones;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Spu;
import org.devines.rubies.command.RubiesCommand;
import org.devines.rubies.power.CopperConnectable;
import org.devines.rubies.power.CopperDustBlock;
import org.devines.rubies.power.CopperEnergySink;
import org.devines.rubies.power.CopperPowerSource;
import org.devines.rubies.power.CopperWire;
import org.devines.rubies.recipe.ModRecipes;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.BiConsumer;

/**
 * One power grid for both mods, RF for RF: Paratech's generators and banks push down copper dust to machines of either mod,
 * and (through the mixins) Rubies' generators and buffers feed Paratech's machines. Dust gives every machine of either mod
 * at most the same {@link Spu#WIRE_PER_SECOND} from each source; only Electronum Wire carries more.
 *
 * <p>The burr mill grinds any block of a drone into one Scrantonum Dust, which smelts into an ingot (recipes in data/syn_paratech_rubies/recipe/,
 * one for each block, since each names one item).
 */
public class SynParatechRubies implements ModInitializer {
	public static final String MOD_ID = "syn_paratech_rubies";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Nullable private static Item scrantonumDust;

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		RegistryKey<Item> dust = RegistryKey.of(RegistryKeys.ITEM, Identifier.of(MOD_ID, "scrantonum_dust"));
		scrantonumDust = Registry.register(Registries.ITEM, dust, new Item(new Item.Settings().registryKey(dust)));
		tab(Identifier.of("rubies", "rubies"), org.devines.rubies.ModItems.LITHIUM_DUST);
		tab(Identifier.of("paratech", "paratech"), ModItems.SCRANTONUM_INGOT);
		tab(ItemGroups.INGREDIENTS.getValue(), org.devines.rubies.ModItems.LITHIUM_DUST);
		RubiesCommand.GRINDS.addAll(List.of(org.devines.paratech.ModBlocks.DRONE_COMPONENT.asItem(), org.devines.paratech.ModBlocks.DRONE_SHELL.asItem(), ModItems.SCRANTONUM_INGOT));
		RubiesCommand.EXTRA_CHECKS.add(SynParatechRubies::scrantonum);
		Power.CARRIERS.add(new Power.Carrier() {
			@Override
			public int carry(ServerWorld world, BlockPos from, int budget, boolean fromBuffer) {
				int given = 0;
				for (BlockPos p : CopperWire.reach(world, from).machines()) { // the dust's rate is the same for both mods' machines
					if (given >= budget) break;
					given += give(world.getBlockEntity(p), Math.min(Spu.WIRE_PER_SECOND, budget - given), fromBuffer);
				}
				return given;
			}

			@Override public void changed(World world, BlockPos pos) { CopperWire.sourceChanged(world, pos); }
		});
		ElectronumWire.JOINS.add(state -> state.getBlock() instanceof CopperConnectable);
		ElectronumWire.FOREIGN.add((world, to, budget, fromBuffer) -> give(to, budget, fromBuffer));
		Joints.FOREIGN.add(SynParatechRubies::joint);
		Selftest.EXTRA_CHECKS.add(SynParatechRubies::selftest);
		LOGGER.info("Synergy: paratech + rubies loaded");
	}

	private static void tab(Identifier group, Item after) {
		ItemGroupEvents.modifyEntriesEvent(RegistryKey.of(RegistryKeys.ITEM_GROUP, group)).register(e -> e.addAfter(after, scrantonumDust));
	}

	/** Every drone block, and the ingot, grinds into one dust, and a dust cooks into one ingot. That none of it goes round for a profit is Rubies' own check. */
	private static void scrantonum(ServerWorld world, BiConsumer<Boolean, String> check) {
		int blocks = 0;
		for (Block block : Registries.BLOCK) {
			if (!block.getDefaultState().isIn(Drones.COMPONENTS) && !block.getDefaultState().isIn(Drones.SHELLS)) continue;
			blocks++;
			grinds(world, block.asItem(), check);
		}
		check.accept(blocks >= 9, "the drones' blocks were found, got " + blocks);
		grinds(world, ModItems.SCRANTONUM_INGOT, check);
		for (RecipeType<? extends AbstractCookingRecipe> type : List.of(RecipeType.SMELTING, RecipeType.BLASTING)) {
			var in = new SingleStackRecipeInput(new ItemStack(scrantonumDust));
			ItemStack out = world.getRecipeManager().getFirstMatch(type, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
			check.accept(out.isOf(ModItems.SCRANTONUM_INGOT) && out.getCount() == 1, "a Scrantonum Dust cooks into one ingot (" + type + "), got " + out);
		}
	}

	private static void grinds(ServerWorld world, Item item, BiConsumer<Boolean, String> check) {
		var in = new SingleStackRecipeInput(new ItemStack(item));
		ItemStack out = world.getRecipeManager().getFirstMatch(ModRecipes.GRINDING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
		check.accept(out.isOf(scrantonumDust) && out.getCount() == 1, item + " grinds into one Scrantonum Dust, got " + out);
	}

	/** What a Paratech machine shows on a side with one of Rubies' blocks: dust that is drawn running up to it, or lying on it, and machines that share power with it by touch. */
	@Nullable
	private static Joints.Kind joint(BlockState self, Direction side, BlockState neighbor) {
		Block block = neighbor.getBlock();
		if (block instanceof CopperDustBlock) return side == Direction.UP || CopperDustBlock.wiresToward(neighbor, side.getOpposite()) ? Joints.Kind.DUST : null;
		if (!(block instanceof CopperConnectable)) return null;
		boolean buffer = block == ModBlocks.BATTERY_BUFFER;
		return Joints.passes(self, block instanceof CopperPowerSource, block != ModBlocks.SIMPLE_GENERATOR, buffer) ? Joints.Kind.CABLE : null;
	}

	/** Dust and Rubies' machines beside a power bridge and a bank. */
	private static void joints(Rig rig, BiConsumer<Boolean, String> check) {
		rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
		rig.set(3, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK);
		Direction[] sides = {rig.forward, rig.forward.getOpposite(), rig.right, Direction.UP};
		rig.set(4, 0, 0, ModBlocks.COPPER_DUST);
		rig.set(2, 0, 0, ModBlocks.SIMPLE_GENERATOR);
		rig.set(3, 1, 0, ModBlocks.BATTERY_BUFFER);
		rig.set(3, 0, 1, ModBlocks.COPPER_DUST);
		Joints.Kind[] want = {Joints.Kind.DUST, Joints.Kind.CABLE, null, Joints.Kind.DUST};
		for (int i = 0; i < want.length; i++) {
			Joints.Kind got = Joints.at(rig.world, rig.at(3, 0, 0), rig.get(3, 0, 0), sides[i]);
			check.accept(got == want[i], "a bank shows " + want[i] + " " + sides[i].asString() + " (dust, a Rubies generator, a buffer, dust on top), got " + got);
		}
		rig.set(4, 0, 0, net.minecraft.block.Blocks.AIR);
		check.accept(Joints.at(rig.world, rig.at(3, 0, 0), rig.get(3, 0, 0), rig.forward) == null, "and nothing once the dust is gone");
	}

	/** Give a machine of either mod up to {@code amount} RF; returns what it took. Batteries never feed batteries. */
	private static int give(BlockEntity to, int amount, boolean fromBuffer) {
		return to instanceof CopperEnergySink sink && !(fromBuffer && sink.isBuffer()) ? sink.receiveCopperEnergy(amount) : 0;
	}

	/** After two pulses on dust, a machine should have two helpings, whatever feeds it. */
	private static void slow(Rig rig, int f, int r, BiConsumer<Boolean, String> check) {
		MachineBlockEntity m = rig.be(f, r, 0, MachineBlockEntity.class);
		check.accept(m.getEnergy() == 2 * Spu.WIRE_PER_SECOND, "dust gives " + rig.get(f, r, 0).getBlock() + " " + Spu.WIRE_PER_SECOND + " RF a second, got " + m.getEnergy() + " in two");
	}

	/** Dust into a power bridge, and dust from the other end into a buffer; then a Rubies buffer at each end. */
	private static void bridges(Rig rig, BiConsumer<Boolean, String> check) {
		ServerWorld world = rig.world;
		rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
		rig.set(1, 0, 0, org.devines.paratech.ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
		for (int f : new int[]{2, 7}) rig.set(f, 0, 0, ModBlocks.COPPER_DUST);
		for (int f : new int[]{3, 6}) rig.set(f, 0, 0, org.devines.paratech.ModBlocks.POWER_BRIDGE);
		rig.set(8, 0, 0, ModBlocks.BATTERY_BUFFER);
		org.devines.paratech.bridge.Bridges.of(world).link(rig.at(3, 0, 0), rig.at(6, 0, 0));
		Rig.fastForward(world, rig.at(4, 0, 0), 6, 400);
		CopperWire.flush(world);
		int stored = rig.be(8, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy();
		check.accept(stored > 15 * Spu.WIRE_PER_SECOND && stored <= 20 * Spu.WIRE_PER_SECOND, "dust, power bridge, dust fills a battery buffer at dust's rate, got " + stored + " in twenty seconds");
		check.accept(rig.get(7, 0, 0).get(CopperDustBlock.POWER) > 0, "dust glows where a power bridge gives power");

		rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
		for (int f : new int[]{3, 6}) rig.set(f, 0, 0, org.devines.paratech.ModBlocks.POWER_BRIDGE);
		org.devines.paratech.bridge.Bridges.of(world).link(rig.at(3, 0, 0), rig.at(6, 0, 0));
		for (int f : new int[]{2, 7}) rig.set(f, 0, 0, ModBlocks.BATTERY_BUFFER);
		org.devines.rubies.machine.MachineBlockEntity far = rig.be(7, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class);
		int before = far.getEnergy();
		for (int i = 0; i < 50; i++) CopperWire.push(world, rig.at(2, 0, 0), 100, Spu.WIRE_PER_SECOND, true);
		check.accept(far.getEnergy() == before, "a Rubies buffer doesn't feed another over a power bridge");
		var bridge = rig.be(3, 0, 0, org.devines.paratech.bridge.PowerBridgeBlockEntity.class);
		long owed = bridge.owed();
		int sent = 0;
		rig.set(2, 0, 0, net.minecraft.block.Blocks.AIR);
		for (int i = 0; i < 50; i++) sent += CopperWire.push(world, rig.at(2, 0, 0), Spu.WIRE_PER_SECOND, Spu.WIRE_PER_SECOND, false);
		check.accept(sent == 50 * Spu.WIRE_PER_SECOND && far.getEnergy() > before && (far.getEnergy() - before) * 1_000L + bridge.owed() - owed == sent * 997L, "but a Rubies generator does, " + sent + " gave " + (far.getEnergy() - before));
	}

	/** A full item bridge on dust, and touching a Rubies buffer: it keeps all it has. */
	private static void keeps(Rig rig, BiConsumer<Boolean, String> check) {
		rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
		MachineBlockEntity bridge = rig.machine(3, 0, 0, org.devines.paratech.ModBlocks.ITEM_BRIDGE, Rf.ITEM_BRIDGE_MAX);
		rig.set(2, 0, 0, ModBlocks.BATTERY_BUFFER);
		for (int f : new int[]{4, 5}) rig.set(f, 0, 0, ModBlocks.COPPER_DUST);
		rig.set(6, 0, 0, ModBlocks.BURR_MILL);
		CopperWire.flush(rig.world);
		Rig.fastForward(rig.world, rig.at(4, 0, 0), 6, 100);
		int buffer = rig.be(2, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy(), mill = rig.be(6, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy();
		check.accept(bridge.getEnergy() == Rf.ITEM_BRIDGE_MAX && buffer == 0 && mill == 0 && rig.get(4, 0, 0).get(CopperDustBlock.POWER) == 0,
			"dust and Rubies machines take nothing out of an item bridge, it has " + bridge.getEnergy() + ", they " + buffer + " and " + mill);
	}

	/** Whatever a source of one mod gives up, a machine of the other gets, however little room or power there is. */
	private static void exact(Rig rig, BiConsumer<Boolean, String> check) {
		ServerWorld world = rig.world;
		for (Block wire : new Block[]{ModBlocks.COPPER_DUST, org.devines.paratech.ModBlocks.ELECTRONUM_WIRE}) {
			rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
			MachineBlockEntity bank = rig.machine(1, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK, 5_000);
			rig.set(2, 0, 0, wire);
			rig.set(3, 0, 0, ModBlocks.BURR_MILL);
			var mill = rig.be(3, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class);
			mill.setEnergy(Spu.MILL_MAX - 7);
			int left = Power.push(world, rig.at(1, 0, 0), bank.getEnergy(), true);
			check.accept(left == 7 && mill.getEnergy() == Spu.MILL_MAX, "a mill with room for 7 RF takes 7 from a bank over " + wire + ", took " + left);
			mill.setEnergy(0);
			left = Power.push(world, rig.at(1, 0, 0), 3, true);
			check.accept(left == 3 && mill.getEnergy() == 3, "a bank's last 3 RF reach a mill over " + wire + ", took " + left);

			rig.set(1, 0, 0, ModBlocks.SIMPLE_GENERATOR);
			var generator = rig.be(1, 0, 0, org.devines.rubies.machine.MachineBlockEntity.class);
			generator.setEnergy(500);
			MachineBlockEntity placer = rig.machine(3, 0, 0, org.devines.paratech.ModBlocks.PLACING_MACHINE, Rf.PLACER_MAX - 7);
			generator.fastForward(Spu.PULSE);
			check.accept(placer.getEnergy() == Rf.PLACER_MAX && generator.getEnergy() == 493, "a Paratech machine with room for 7 RF costs a Rubies generator 7 over " + wire + ", it has " + generator.getEnergy() + " of 500");
			placer.setEnergy(0);
			generator.setEnergy(3);
			generator.fastForward(Spu.PULSE);
			check.accept(placer.getEnergy() == 3 && generator.getEnergy() == 0, "a generator's last 3 RF reach a Paratech machine over " + wire + ", got " + placer.getEnergy());
		}
	}

	/** A perpetual motion generator on six blocks of dust, with a Rubies mill and a battery bank at the far end. */
	private static void selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		Rig rig = new Rig(world, world.getSpawnPos().withY(250).add(0, 0, -40), Direction.SOUTH);
		try {
			rig.fill(0, 10, -2, 2, -1, -1, net.minecraft.block.Blocks.SMOOTH_STONE);
			rig.set(1, 0, 0, org.devines.paratech.ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
			for (int f = 2; f <= 7; f++) rig.set(f, 0, 0, ModBlocks.COPPER_DUST);
			rig.set(7, 1, 0, ModBlocks.BURR_MILL);
			rig.set(8, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK);
			CopperWire.flush(world);
			check.accept(rig.get(2, 0, 0).get(CopperDustBlock.POWER) > 0, "dust glows beside a perpetual motion generator");
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 200);
			check.accept(rig.be(7, 1, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy() > 0, "dust carries RF to a burr mill");
			// the bank by itself: beside a mill it hands on what it gets
			rig.set(7, 1, 0, net.minecraft.block.Blocks.AIR);
			CopperWire.flush(world);
			rig.be(8, 0, 0, MachineBlockEntity.class).setEnergy(0);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			slow(rig, 8, 0, check);
			// the same mill and a Paratech bank on Electronum Wire: from a full bank to the mill, and from a Rubies push to the bank
			rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
			rig.machine(1, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK, 1_000);
			for (int f = 2; f <= 7; f++) rig.set(f, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_WIRE);
			rig.set(7, 1, 0, ModBlocks.BURR_MILL);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			check.accept(rig.be(7, 1, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy() > 0, "electronum wire carries RF to a burr mill");
			MachineBlockEntity bank = rig.machine(1, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK, 0);
			int sent = CopperWire.push(world, rig.at(8, 0, 0), Spu.WIRE_PER_SECOND, Spu.WIRE_PER_SECOND, false);
			check.accept(sent == Spu.WIRE_PER_SECOND && bank.getEnergy() + rig.be(7, 1, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy() > 0, "a Rubies source pushes power down electronum wire");
			// a creative generator: dust still gives a mill no more than its rate, wire fills it, and both reach the new machines
			rig.fill(1, 9, -2, 2, 0, 1, net.minecraft.block.Blocks.AIR);
			rig.set(1, 0, 0, org.devines.paratech.ModBlocks.CREATIVE_GENERATOR);
			for (int f = 2; f <= 7; f++) rig.set(f, 0, 0, ModBlocks.COPPER_DUST);
			rig.set(7, 1, 0, ModBlocks.BURR_MILL);
			rig.set(8, 0, 0, org.devines.paratech.ModBlocks.ALLOY_MACHINE);
			rig.set(7, -1, 0, org.devines.paratech.ModBlocks.BREAKING_MACHINE);
			net.minecraft.block.Block[] later = {org.devines.paratech.ModBlocks.HYPER_COMPRESSION_MACHINE, org.devines.paratech.ModBlocks.MATERIAL_ENCODING_MACHINE, org.devines.paratech.ModBlocks.PROCESSING_EXPERIMENT};
			for (int i = 0; i < later.length; i++) rig.set(3 + i, 1, 0, later[i]);
			CopperWire.flush(world);
			check.accept(rig.get(2, 0, 0).get(CopperDustBlock.POWER) > 0, "dust glows beside a creative generator");
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			int milled = rig.be(7, 1, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy();
			check.accept(milled == 2 * Spu.WIRE_PER_SECOND, "dust from a creative generator keeps to its rate, got " + milled);
			slow(rig, 8, 0, check);
			slow(rig, 7, -1, check);
			for (int i = 0; i < later.length; i++) slow(rig, 3 + i, 1, check);
			Block[] workers = {org.devines.paratech.ModBlocks.HANDIWORK_MACHINE, org.devines.paratech.ModBlocks.FURNACE_MACHINE, org.devines.paratech.ModBlocks.PLACING_MACHINE};
			for (int i = 0; i < workers.length; i++) rig.set(3 + i, 1, 0, workers[i]);
			CopperWire.flush(world);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			for (int i = 0; i < workers.length; i++) slow(rig, 3 + i, 1, check);
			// one that has room for less than a helping, then a battery bank as the source
			MachineBlockEntity nearlyFull = rig.machine(4, 1, 0, org.devines.paratech.ModBlocks.PLACING_MACHINE, Rf.PLACER_MAX - 1);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			check.accept(nearlyFull.getEnergy() == Rf.PLACER_MAX, "dust tops up a machine, got " + nearlyFull.getEnergy());
			MachineBlockEntity full = rig.machine(1, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_BATTERY_BANK, 10_000);
			MachineBlockEntity sink = rig.machine(5, 1, 0, org.devines.paratech.ModBlocks.ALLOY_MACHINE, 0);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 40);
			slow(rig, 5, 1, check);
			int gone = 10_000 - full.getEnergy();
			check.accept(gone > 0 && gone <= 2 * Spu.WIRE_PER_SECOND * 6 && sink.getEnergy() <= gone, "a bank loses only what dust hands out, lost " + gone);
			rig.set(1, 0, 0, org.devines.paratech.ModBlocks.CREATIVE_GENERATOR);
			for (int f = 2; f <= 7; f++) rig.set(f, 0, 0, org.devines.paratech.ModBlocks.ELECTRONUM_WIRE);
			Rig.fastForward(world, rig.at(4, 0, 0), 6, 2);
			check.accept(rig.be(7, 1, 0, org.devines.rubies.machine.MachineBlockEntity.class).getEnergy() == Spu.MILL_MAX, "electronum wire from a creative generator fills a burr mill");
			check.accept(sink.getEnergy() == Rf.ALLOY_MAX, "and an alloy machine at once, got " + sink.getEnergy());
			joints(rig, check);
			bridges(rig, check);
			keeps(rig, check);
			exact(rig, check);
		} finally {
			rig.fill(0, 10, -2, 2, -1, 1, net.minecraft.block.Blocks.AIR);
		}
	}
}
