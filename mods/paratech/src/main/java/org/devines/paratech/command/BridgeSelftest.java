package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.bridge.BridgeBlockEntity;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.bridge.BridgeTrails;
import org.devines.paratech.bridge.Bridges;
import org.devines.paratech.bridge.ItemBridgeBlockEntity;
import org.devines.paratech.bridge.LinkingToolItem;
import org.devines.paratech.bridge.PowerBridgeBlockEntity;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.power.Power;
import org.devines.paratech.recipe.GridInput;
import org.devines.paratech.recipe.ModRecipes;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for the item bridge, the power bridge and the linking tool, and their rigs. */
final class BridgeSelftest {
	private static final int NEAR = 4, FAR = 14;

	// ---- rigs -----------------------------------------------------------------------------------------------------------

	static List<ItemStack> build(Rig rig, String name) {
		rig.clear(1, 16, -4, 4, 4);
		if (name.equals("item_bridge")) {   // chest -> tube -> bridge with a full bank on top; ten blocks on, bridge -> tube -> chest
			Rigs.chest(rig, NEAR, -2, new ItemStack(Items.COBBLESTONE, 64));
			rig.set(NEAR, 0, 0, ModBlocks.ITEM_BRIDGE);
			rig.set(NEAR, -1, 0, ModBlocks.ITEM_TUBE);
			Rigs.extract(rig, NEAR, -1, true);
			rig.machine(NEAR, 0, 1, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
			rig.set(FAR, 0, 0, ModBlocks.ITEM_BRIDGE);
			Rigs.chest(rig, FAR, 2);
			rig.set(FAR, 1, 0, ModBlocks.ITEM_TUBE);
			Rigs.extract(rig, FAR, 1, true);
		} else if (name.equals("item_bridge_shared") || name.equals("item_bridge_empty")) {   // at each end chest -> tube -> bridge -> tube -> chest; shared: a full bank on the far bridge only
			for (int f : new int[]{NEAR, FAR}) {
				Rigs.chest(rig, f, -2, new ItemStack(f == NEAR ? Items.COBBLESTONE : Items.DIRT, 64));
				Rigs.chest(rig, f, 2);
				rig.set(f, 0, 0, ModBlocks.ITEM_BRIDGE);
				for (int side : new int[]{-1, 1}) {
					rig.set(f, side, 0, ModBlocks.ITEM_TUBE);
					Rigs.extract(rig, f, side, true);
				}
			}
			if (name.equals("item_bridge_shared")) rig.machine(FAR, 0, 1, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
		} else if (name.equals("item_bridge_drain")) {   // a full bridge with everything that takes power around it
			rig.machine(NEAR, 0, 0, ModBlocks.ITEM_BRIDGE, Rf.ITEM_BRIDGE_MAX);
			rig.set(NEAR, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
			rig.set(NEAR, 1, 0, ModBlocks.ALLOY_MACHINE);
			for (int f = NEAR + 1; f <= NEAR + 3; f++) rig.set(f, 0, 0, ModBlocks.ELECTRONUM_WIRE);
			rig.set(NEAR + 4, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
			return List.of(new ItemStack(ModItems.ELECTRONUM_BATTERY));
		} else {   // bank beside a bridge; ten blocks on, a bridge between a machine and an empty bank
			rig.machine(NEAR, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, Rf.BANK_MAX);
			rig.set(NEAR, 0, 0, ModBlocks.POWER_BRIDGE);
			rig.set(FAR, 0, 0, ModBlocks.POWER_BRIDGE);
			rig.set(FAR, 1, 0, ModBlocks.ALLOY_MACHINE);
			rig.set(FAR, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK);
		}
		Bridges.of(rig.world).link(rig.at(NEAR, 0, 0), rig.at(FAR, 0, 0));
		return List.of(new ItemStack(ModItems.LINKING_TOOL), new ItemStack(ModBlocks.ITEM_BRIDGE, 2), new ItemStack(ModBlocks.POWER_BRIDGE, 2),
			new ItemStack(ModBlocks.PERPETUAL_MOTION_GENERATOR_4, 2), new ItemStack(ModBlocks.CREATIVE_GENERATOR), new ItemStack(ModBlocks.ELECTRONUM_WIRE, 32));
	}

	// ---- checks ---------------------------------------------------------------------------------------------------------

	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		recipes(world, check);
		items(rig.apply("item_bridge", 0), check);
		shared(rig.apply("item_bridge_shared", 0), check);
		drain(rig.apply("item_bridge_drain", 0), check);
		Rig r = rig.apply("power_bridge", 0);
		power(r, check);
		loops(r, check);
		links(r, check);
		trails(r, check);
		unloaded(r, check);
	}

	private static Item encoded(String name) { return net.minecraft.registry.Registries.ITEM.get(org.devines.paratech.Paratech.id("encoded_" + name)); }

	private static void recipes(ServerWorld world, BiConsumer<Boolean, String> check) {
		Item steel = encoded("carbon_steel_ingot"), gold = encoded("gold_ingot"), electronum = encoded("electronum_ingot"), coil = ModItems.ELECTRONUM_COIL, jewel = ModItems.BLURITE_JEWEL, battery = ModItems.ELECTRONUM_BATTERY;
		Item sheet = net.minecraft.registry.Registries.ITEM.get(org.devines.paratech.Paratech.id("hyper_compressed_iron_sheet"));
		Item[][] cells = {{sheet, coil, sheet, gold, jewel, gold, sheet, coil, sheet, steel, steel, steel, steel}, {electronum, battery, electronum, coil, jewel, coil, electronum, battery, electronum, steel, steel, steel, steel}};
		Block[] made = {ModBlocks.ITEM_BRIDGE, ModBlocks.POWER_BRIDGE};
		for (int i = 0; i < 2; i++) for (AnomalyData data : new AnomalyData[]{AnomalyData.SPATIAL_2, AnomalyData.SPATIAL_1}) {
			var found = world.getRecipeManager().getFirstMatch(ModRecipes.RECONSTITUTION, new GridInput(java.util.Arrays.stream(cells[i]).map(ItemStack::new).toList(), List.of(data)), world).map(x -> x.value().result()).orElse(ItemStack.EMPTY);
			check.accept(data == AnomalyData.SPATIAL_2 ? found.isOf(made[i].asItem()) && found.getCount() == 2 : found.isEmpty(), "two " + made[i] + " are reconstituted from T2 Spatial data, got " + found + " from " + data);
		}
		check.accept(Selftest.craft(world, ".G..B.IvI", 'G', Items.GLASS, 'B', encoded("blurite_ingot"), 'I', encoded("iron_ingot"), 'v', coil).isOf(ModItems.LINKING_TOOL), "the linking tool crafts");
	}

	private static void items(Rig r, BiConsumer<Boolean, String> check) {
		ItemBridgeBlockEntity a = r.be(NEAR, 0, 0, ItemBridgeBlockEntity.class), b = r.be(FAR, 0, 0, ItemBridgeBlockEntity.class);
		MachineBlockEntity bank = r.be(NEAR, 0, 1, MachineBlockEntity.class);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 400);
		int arrived = r.be(FAR, 2, 0, ChestBlockEntity.class).count(Items.COBBLESTONE), spent = Rf.BANK_MAX - bank.getEnergy() - a.getEnergy();
		check.accept(arrived == 64 && a.isEmpty() && b.isEmpty(), "tubes and an item bridge move a stack, got " + arrived);
		check.accept(spent == 64 * 100 && b.getEnergy() == 0, "ten blocks cost the sender 100 RF an item, got " + spent + " for 64");

		// by hopper, and back the other way at the same time
		r.set(NEAR, -1, 0, Blocks.AIR);
		r.set(FAR, 1, 0, Blocks.AIR);
		ItemStack named = new ItemStack(Items.DIAMOND_SWORD);
		named.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME, net.minecraft.text.Text.literal("Bridge"));
		b.setStack(3, named.copy());
		b.setEnergy(100);
		check.accept(HopperBlockEntity.transfer(null, a, new ItemStack(Items.APPLE, 1), Direction.UP).isEmpty() && a.getStack(0).isOf(Items.APPLE), "hoppers fill the input slots");
		check.accept(!a.canExtract(0, a.getStack(0), Direction.DOWN) && a.canExtract(ItemBridgeBlockEntity.INPUTS, a.getStack(0), Direction.DOWN) && !a.canInsert(ItemBridgeBlockEntity.INPUTS, a.getStack(0), Direction.UP), "and empty only the output slots");
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 20);
		check.accept(b.count(Items.APPLE) == 1 && b.getStack(ItemBridgeBlockEntity.INPUTS).isOf(Items.APPLE) && ItemStack.areEqual(a.getStack(ItemBridgeBlockEntity.INPUTS), named) && b.getEnergy() == 0, "both ends send, each pays, and an item keeps its name, got " + b.getStack(ItemBridgeBlockEntity.INPUTS) + " and " + a.getStack(ItemBridgeBlockEntity.INPUTS) + ", " + b.getEnergy() + " RF left");

		// one RF short, then no room
		r.set(NEAR, 0, 1, Blocks.AIR);
		a.clear();
		b.clear();
		a.setStack(0, new ItemStack(Items.STONE, 64));
		a.setEnergy(99);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 20);
		check.accept(a.count(Items.STONE) == 64 && a.getEnergy() == 99 && a.status() == BridgeBlockEntity.Status.POWER, "short of power it waits, got " + a.status());
		for (int i = ItemBridgeBlockEntity.INPUTS; i < ItemBridgeBlockEntity.SLOTS; i++) b.setStack(i, new ItemStack(Items.STONE, 64));
		b.getStack(ItemBridgeBlockEntity.SLOTS - 1).setCount(61);
		a.setEnergy(1_000);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 40);
		check.accept(a.count(Items.STONE) == 61 && b.count(Items.STONE) == 9 * 64 && a.getEnergy() == 700 && a.status() == BridgeBlockEntity.Status.FULL, "it sends only what fits and pays only for that, " + a.count(Items.STONE) + " left and " + a.getEnergy() + " RF");
		check.accept(BridgeKind.itemCost(BridgeKind.ITEM.reach) <= Rf.ITEM_BRIDGE_MAX && BridgeKind.distance(BlockPos.ORIGIN, new BlockPos(3, 4, 12)) == 13, "distances are straight lines, and an item can be paid for at the longest");
	}

	/** One powered end is enough for both, and each RF is paid once. */
	private static void shared(Rig r, BiConsumer<Boolean, String> check) {
		ItemBridgeBlockEntity a = r.be(NEAR, 0, 0, ItemBridgeBlockEntity.class), b = r.be(FAR, 0, 0, ItemBridgeBlockEntity.class);
		MachineBlockEntity bank = r.be(FAR, 0, 1, MachineBlockEntity.class);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 400);
		int there = r.be(FAR, 2, 0, ChestBlockEntity.class).count(Items.COBBLESTONE), back = r.be(NEAR, 2, 0, ChestBlockEntity.class).count(Items.DIRT);
		int spent = Rf.BANK_MAX - bank.getEnergy() - a.getEnergy() - b.getEnergy();
		check.accept(there == 64 && back == 64, "with power at one end, item bridges send both ways, got " + there + " there and " + back + " back");
		check.accept(spent == 128 * 100 && a.getEnergy() == 0, "and that costs 100 RF an item, no more, got " + spent + " for 128, " + a.getEnergy() + " RF at the unpowered end");

		// by themselves from here
		for (int f : new int[]{NEAR, FAR}) for (int side : new int[]{-1, 1}) r.set(f, side, 0, Blocks.AIR);
		r.set(FAR, 0, 1, Blocks.AIR);
		a.setEnergy(0);
		b.setEnergy(5_000);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 100);
		check.accept(a.getEnergy() == 0 && b.getEnergy() == 5_000, "with nothing to send, no power moves, got " + a.getEnergy() + " and " + b.getEnergy());

		a.setStack(0, new ItemStack(Items.STONE, 64));
		a.setEnergy(250);
		b.setEnergy(275);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, Rf.ITEM_BRIDGE_INTERVAL);
		check.accept(b.count(Items.STONE) == 5 && a.getEnergy() == 0 && b.getEnergy() == 25, "the sender's own power goes first, then its partner's, to the last whole item: " + b.count(Items.STONE) + " sent, " + a.getEnergy() + " and " + b.getEnergy() + " RF left");
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 100);
		check.accept(b.count(Items.STONE) == 5 && b.getEnergy() == 25 && a.status() == BridgeBlockEntity.Status.POWER, "with too little in both nothing moves, got " + a.status());
		b.setEnergy(0);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 100);
		check.accept(a.count(Items.STONE) == 59 && b.count(Items.STONE) == 5 && a.getEnergy() + b.getEnergy() == 0, "with both empty nothing moves");

		// a new bridge in the old one's place is no partner
		b.clear();
		r.set(FAR, 0, 0, Blocks.AIR);
		MachineBlockEntity stranger = r.machine(FAR, 0, 0, ModBlocks.ITEM_BRIDGE, 5_000);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 100);
		check.accept(a.count(Items.STONE) == 59 && a.getEnergy() == 0 && stranger.getEnergy() == 5_000 && a.status() == BridgeBlockEntity.Status.UNLINKED, "a bridge that isn't linked gives no power, it has " + stranger.getEnergy());
	}

	/** Nothing beside it or on a wire gets any of its power, though they would take it from a bank. */
	private static void drain(Rig r, BiConsumer<Boolean, String> check) {
		MachineBlockEntity bridge = r.be(NEAR, 0, 0, MachineBlockEntity.class), bank = r.be(NEAR, -1, 0, MachineBlockEntity.class), machine = r.be(NEAR, 1, 0, MachineBlockEntity.class), wired = r.be(NEAR + 4, 0, 0, MachineBlockEntity.class);
		Rig.fastForward(r.world, r.at(6, 0, 0), 6, 200);
		check.accept(bridge.getEnergy() == Rf.ITEM_BRIDGE_MAX && bank.getEnergy() + machine.getEnergy() + wired.getEnergy() == 0, "nothing takes power out of an item bridge: it has " + bridge.getEnergy() + ", and what is around it " + bank.getEnergy() + ", " + machine.getEnergy() + " and " + wired.getEnergy());
		check.accept(!bridge.isLive(), "and wires don't take it for a source");
		r.machine(NEAR, 0, 0, ModBlocks.CREATIVE_GENERATOR, 0);
		Rig.fastForward(r.world, r.at(6, 0, 0), 6, Rf.PULSE);
		check.accept(bank.getEnergy() > 0 && machine.getEnergy() > 0 && wired.getEnergy() > 0, "though a generator in its place feeds them all");
	}

	/** RF in thousandths: what a bank and a bridge hold. */
	private static long milli(long rf) { return rf * 1_000; }

	private static void power(Rig r, BiConsumer<Boolean, String> check) {
		PowerBridgeBlockEntity a = r.be(NEAR, 0, 0, PowerBridgeBlockEntity.class), b = r.be(FAR, 0, 0, PowerBridgeBlockEntity.class);
		MachineBlockEntity bank = r.be(NEAR, -1, 0, MachineBlockEntity.class), machine = r.be(FAR, 1, 0, MachineBlockEntity.class), farBank = r.be(FAR, -1, 0, MachineBlockEntity.class);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 100);
		long gone = Rf.BANK_MAX - bank.getEnergy();
		check.accept(machine.getEnergy() == Rf.ALLOY_MAX && farBank.getEnergy() == 0, "a bank fills a machine over a power bridge, but no bank, got " + machine.getEnergy() + " and " + farBank.getEnergy());
		check.accept(gone * 990 == milli(machine.getEnergy()) + a.owed() && b.owed() == 0, "exactly 1% is lost over ten blocks: " + gone + " RF gave " + machine.getEnergy() + " and " + a.owed() + "/1000");

		// single RF, thousands of times: nothing rounds away or appears
		r.set(NEAR, -1, 0, Blocks.AIR);
		farBank.setEnergy(0);
		long taken = 0, owed = a.owed();
		for (int i = 0; i < 10_007; i++) taken += a.receive(1 + i % 3);
		check.accept(taken > 20_000 && taken * 990 == milli(farBank.getEnergy()) + a.owed() - owed, "small amounts lose exactly 1% too: " + taken + " gave " + farBank.getEnergy() + " and " + a.owed() + "/1000");

		// no limit, no overflow, and only as much as is wanted
		farBank.setEnergy(0);
		machine.setEnergy(0);
		owed = a.owed();
		taken = a.receive(Integer.MAX_VALUE);
		check.accept(farBank.getEnergy() == Rf.BANK_MAX && machine.getEnergy() == Rf.ALLOY_MAX && taken * 990 == milli(Rf.BANK_MAX + Rf.ALLOY_MAX) + a.owed() - owed, "a huge offer fills everything at once, and takes " + taken);
		check.accept(a.receive(1_000_000) <= Rf.POWER_BRIDGE_HELD * 2 && a.receive(1_000_000) == 0, "with nobody to use it, nothing is taken");

		// the other way, and what is on its way survives a restart
		MachineBlockEntity back = r.machine(NEAR, 1, 0, ModBlocks.ALLOY_MACHINE, 0);
		taken = b.receive(1_000);
		check.accept(back.getEnergy() > 0 && taken * 990 == milli(back.getEnergy()) + b.owed(), "power crosses the other way as well");
		PowerBridgeBlockEntity saved = new PowerBridgeBlockEntity(a.getPos(), a.getCachedState());
		saved.read(a.createNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
		check.accept(a.owed() > 0 && saved.owed() == a.owed(), "power on its way is saved");
		r.set(NEAR, 1, 0, Blocks.AIR);

		// wire at both ends, from a creative generator
		r.set(FAR, 1, 0, Blocks.AIR);
		r.set(FAR, -1, 0, Blocks.AIR);
		r.set(NEAR, -2, 0, ModBlocks.CREATIVE_GENERATOR);
		r.set(NEAR, -1, 0, ModBlocks.ELECTRONUM_WIRE);
		r.set(FAR, 1, 0, ModBlocks.ELECTRONUM_WIRE);
		MachineBlockEntity end = r.machine(FAR, 2, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 0);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 1);
		check.accept(end.getEnergy() == Rf.BANK_MAX, "wire, bridge, wire fills a bank in a tick, got " + end.getEnergy());
		check.accept(BridgeKind.loss(100) == 100 && BridgeKind.loss(BridgeKind.POWER.reach) == 999 && BridgeKind.loss(5_000) == 1_000, "100 blocks lose 10%, and 1,000 or more everything");
		for (int f : new int[]{NEAR, FAR}) for (int s : new int[]{-2, -1, 1, 2}) r.set(f, s, 0, Blocks.AIR);
	}

	/** Bridges wired in a ring, both ends on one wire, and banks at both ends. */
	private static void loops(Rig r, BiConsumer<Boolean, String> check) {
		PowerBridgeBlockEntity a = r.be(NEAR, 0, 0, PowerBridgeBlockEntity.class);
		for (int s : new int[]{2, 3}) for (int f : new int[]{NEAR, FAR}) r.set(f, s, 0, ModBlocks.POWER_BRIDGE);
		for (int s : new int[]{2, 3}) Bridges.of(r.world).link(r.at(NEAR, s, 0), r.at(FAR, s, 0));
		for (int f = NEAR; f <= FAR; f++) for (int s = 0; s <= 3; s++) if (f > NEAR && f < FAR || s == 1) r.set(f, s, 0, ModBlocks.ELECTRONUM_WIRE);
		check.accept(a.receive(1_000_000) <= 2 * Rf.POWER_BRIDGE_HELD * 4 && a.receive(1_000_000) == 0, "three pairs on one wire pass power round once, then stop");
		MachineBlockEntity one = r.machine(NEAR, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 5_000), two = r.machine(FAR, -1, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 5_000);
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 400);
		int left = one.getEnergy() + two.getEnergy();
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 2_000);
		check.accept(left <= 10_000 && left > 9_800 && one.getEnergy() + two.getEnergy() == left, "banks at both ends don't pass power back and forth, " + left + " then " + (one.getEnergy() + two.getEnergy()));
		MachineBlockEntity machine = r.machine(9, 1, 1, ModBlocks.ALLOY_MACHINE, 0);
		int before = one.getEnergy() + two.getEnergy();
		Rig.fastForward(r.world, r.at(9, 0, 0), 12, 40);
		check.accept(machine.getEnergy() > 0 && machine.getEnergy() <= before - one.getEnergy() - two.getEnergy() + 3 * 2 * 2 * Rf.POWER_BRIDGE_HELD, "a tangle of them makes no power");
		r.fill(NEAR, FAR, -1, 3, 0, 1, Blocks.AIR);
	}

	private static void links(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		Bridges bridges = Bridges.of(world);
		BlockPos a = r.at(3, 0, 0), b = r.at(5, 0, 0), c = r.at(7, 0, 0), item = r.at(9, 0, 0);
		for (int f : new int[]{3, 5, 7}) r.set(f, 0, 0, ModBlocks.POWER_BRIDGE);
		r.set(9, 0, 0, ModBlocks.ITEM_BRIDGE);
		ItemStack tool = new ItemStack(ModItems.LINKING_TOOL);
		LinkingToolItem.click(world, a, BridgeKind.POWER, tool);
		check.accept(tool.get(ModComponents.LINK) != null && bridges.partner(a) == null, "one click only chooses");
		LinkingToolItem.click(world, a, BridgeKind.POWER, tool);
		LinkingToolItem.click(world, item, BridgeKind.ITEM, tool);
		check.accept(tool.get(ModComponents.LINK) != null && bridges.partner(a) == null && bridges.partner(item) == null, "not with itself or the other kind");
		LinkingToolItem.click(world, b, BridgeKind.POWER, tool);
		check.accept(b.equals(bridges.partner(a)) && a.equals(bridges.partner(b)) && tool.get(ModComponents.LINK) == null, "two clicks link both, and clear the tool");
		LinkingToolItem.click(world, c, BridgeKind.POWER, tool);
		LinkingToolItem.click(world, a, BridgeKind.POWER, tool);
		check.accept(c.equals(bridges.partner(a)) && a.equals(bridges.partner(c)) && bridges.partner(b) == null, "a new link replaces the old one, at both ends");
		tool.set(ModComponents.LINK, new LinkingToolItem.First(GlobalPos.create(World.NETHER, b), BridgeKind.POWER));
		LinkingToolItem.click(world, a, BridgeKind.POWER, tool);
		check.accept(c.equals(bridges.partner(a)) && bridges.partner(b) == null, "not across dimensions");

		var player = new MemeticSelftest.Patient(world);
		player.setSneaking(true);
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, tool);
		ModItems.LINKING_TOOL.use(world, player, net.minecraft.util.Hand.MAIN_HAND);
		check.accept(tool.get(ModComponents.LINK) == null, "sneak and use clears the tool");

		check.accept(bridges.writeNbt(new NbtCompound(), world.getRegistryManager()).getList("Bridges", 10).stream().filter(e -> ((NbtCompound) e).contains("Partner")).count() >= 2, "links are saved");
		r.set(7, 0, 0, Blocks.AIR);
		check.accept(bridges.partner(a) == null && r.be(3, 0, 0, BridgeBlockEntity.class).status() == BridgeBlockEntity.Status.UNLINKED, "breaking one end frees the other");
		r.set(7, 0, 0, ModBlocks.POWER_BRIDGE);
		check.accept(bridges.partner(a) == null && bridges.partner(c) == null, "and a new one in its place starts unlinked");
	}

	/** Who is shown which links: only a holder of the tool, only near the line, and with neither end loaded. */
	private static void trails(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		Bridges bridges = Bridges.of(world);
		var player = new MemeticSelftest.Patient(world);
		player.setPosition(r.at(6, 0, 0).toCenterPos());
		BlockPos a = r.at(-300, 5, 0), b = r.at(500, 5, 0), c = r.at(6, 0, 70), d = r.at(6, 0, 80);
		for (BlockPos p : new BlockPos[]{a, b, c, d}) bridges.placed(p, p == a || p == b ? BridgeKind.ITEM : BridgeKind.POWER);
		bridges.link(a, b);
		bridges.link(c, d);
		int loaded = world.getChunkManager().getLoadedChunkCount();
		check.accept(BridgeTrails.shownTo(world, player).isEmpty(), "without the linking tool no trails are sent");
		for (var hand : net.minecraft.util.Hand.values()) {
			player.setStackInHand(hand, new ItemStack(ModItems.LINKING_TOOL));
			var seen = BridgeTrails.shownTo(world, player);
			check.accept(seen.stream().filter(t -> t.kind() == BridgeKind.ITEM && java.util.Set.of(t.a(), t.b()).equals(java.util.Set.of(a, b))).count() == 1, "with it in the " + hand + " a link overhead shows, once, though both ends are far off and unloaded, got " + seen);
			check.accept(seen.stream().noneMatch(t -> t.a().equals(c) || t.b().equals(c)), "and one 70 blocks away doesn't");
			check.accept(seen.equals(BridgeTrails.shownTo(world, player)), "the same links come out the same, so they aren't sent again");
			player.setStackInHand(hand, ItemStack.EMPTY);
		}
		player.setStackInHand(net.minecraft.util.Hand.MAIN_HAND, new ItemStack(ModItems.LINKING_TOOL));
		bridges.broken(a);
		check.accept(BridgeTrails.shownTo(world, player).stream().noneMatch(t -> t.a().equals(b) || t.b().equals(b)), "a broken link shows no more");
		for (int i = 0; i < 2 * BridgeTrails.MAX; i++) { BlockPos p = r.at(6, i % 16 - 8, 20 + i / 16), q = p.add(0, 20, 0); bridges.placed(p, BridgeKind.ITEM); bridges.placed(q, BridgeKind.ITEM); bridges.link(p, q); }
		check.accept(BridgeTrails.shownTo(world, player).size() == BridgeTrails.MAX, "and never more than " + BridgeTrails.MAX);
		for (int i = 0; i < 2 * BridgeTrails.MAX; i++) { BlockPos p = r.at(6, i % 16 - 8, 20 + i / 16); bridges.broken(p); bridges.broken(p.add(0, 20, 0)); }
		for (BlockPos p : new BlockPos[]{b, c, d}) bridges.broken(p);
		check.accept(world.getChunkManager().getLoadedChunkCount() == loaded, "trails load no chunks");
		double[] part = BridgeTrails.clip(new Vec3d(0, 0, 0), new Vec3d(10_000, 0, 0), new Vec3d(5_000, 30, 0), 50);
		check.accept(part != null && Math.abs(part[0] - 0.496) < 1e-9 && Math.abs(part[1] - 0.504) < 1e-9 && BridgeTrails.clip(Vec3d.ZERO, new Vec3d(10, 0, 0), new Vec3d(70, 0, 0), 50) == null, "of a long one only the part nearby is drawn");
	}

	/** The far end is only written down, in a chunk nobody has loaded. */
	private static void unloaded(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		Bridges bridges = Bridges.of(world);
		BlockPos a = r.at(3, 0, 0), item = r.at(9, 0, 0), away = null;
		for (int i = 0; i < 8 && away == null; i++) {
			BlockPos p = a.add(i % 2 == 0 ? 600 : -600, 0, (i - 4) * 100);
			if (!world.isPosLoaded(p) && BridgeKind.distance(a, p) <= BridgeKind.POWER.reach) away = p;
		}
		if (away == null) { check.accept(false, "found no unloaded chunk to test with"); return; }
		BlockPos away2 = away.up();
		bridges.placed(away, BridgeKind.POWER);
		bridges.placed(away2, BridgeKind.ITEM);
		check.accept(bridges.link(a, away) == Bridges.Result.LINKED && bridges.link(item, away2) == Bridges.Result.LINKED, "a bridge can be linked while the other end isn't loaded");
		PowerBridgeBlockEntity bridge = (PowerBridgeBlockEntity) world.getBlockEntity(a);
		ItemBridgeBlockEntity sender = (ItemBridgeBlockEntity) world.getBlockEntity(item);
		sender.setStack(0, new ItemStack(Items.STONE, 64));
		sender.setEnergy(Rf.ITEM_BRIDGE_MAX);
		int loaded = world.getChunkManager().getLoadedChunkCount();
		Rig.fastForward(world, r.at(6, 0, 0), 6, 200);
		check.accept(Power.flowing(new Power.Flow(false, true), () -> bridge.receive(10_000)) == 0 && !bridge.accepts(false) && bridge.owed() == 0 && sender.count(Items.STONE) == 64 && sender.getEnergy() == Rf.ITEM_BRIDGE_MAX, "then nothing is sent or spent");
		check.accept(world.getChunkManager().getLoadedChunkCount() == loaded && !world.isPosLoaded(away) && bridge.status() == BridgeBlockEntity.Status.AWAY && sender.status() == BridgeBlockEntity.Status.AWAY, "and its chunk stays unloaded, got " + bridge.status());
		sender.setEnergy(0);
		Rig.fastForward(world, r.at(6, 0, 0), 6, 100);
		check.accept(sender.count(Items.STONE) == 64 && sender.getEnergy() == 0 && !world.isPosLoaded(away), "an end that isn't loaded gives no power, and isn't loaded for it");
		r.set(3, 0, 0, Blocks.AIR);
		check.accept(bridges.partner(away) == null, "breaking one end frees the other in its unloaded chunk");
		sender.clear();
		// its chunk loads, and there is no bridge
		world.getChunk(away2);
		check.accept(sender.status() == BridgeBlockEntity.Status.UNLINKED && bridges.partner(item) == null, "a link to a bridge that is gone ends once its chunk is there");
		bridges.broken(away);
		bridges.broken(away2);
		BlockPos far = a.add(BridgeKind.POWER.reach + 1, 0, 0);
		bridges.placed(far, BridgeKind.POWER);
		bridges.known(r.at(5, 0, 0), BridgeKind.POWER);
		check.accept(bridges.link(far, r.at(3, 0, 0)) == Bridges.Result.GONE && bridges.link(a.add(0, 0, 0), far) == Bridges.Result.GONE, "a bridge that is gone can't be linked");
		BlockPos five = r.at(5, 0, 0), beyond = five.add(BridgeKind.POWER.reach + 1, 0, 0);
		bridges.placed(beyond, BridgeKind.POWER);
		check.accept(bridges.link(five, beyond) == Bridges.Result.FAR, "power bridges can't be linked 1,000 blocks apart");
		bridges.broken(far);
		bridges.broken(beyond);
	}

	private BridgeSelftest() {}
}
