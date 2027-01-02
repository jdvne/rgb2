package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Direction;
import org.devines.packcore.Power;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.Joints;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Spills;
import org.devines.paratech.power.BatteryItem;
import org.devines.paratech.screen.EnergyScreenHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Electronum Battery Bank 2: a rig, and the part of {@link Selftest} for what sets it apart from the first. */
final class BankChecks {
	/** On the left an empty one on a generator that fills it in ten seconds, in the middle a full one beside an alloy machine; and what makes a third, out of full banks. */
	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 6, -3, 3, 4);
		rig.set(4, -2, 0, ModBlocks.PERPETUAL_MOTION_GENERATOR_8);
		rig.set(3, -2, 0, ModBlocks.ELECTRONUM_BATTERY_BANK_2);
		rig.machine(3, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK_2, Rf.BANK_2_MAX, ItemStack.EMPTY, BatteryItem.setEnergy(new ItemStack(ModItems.ELECTRONUM_BATTERY), Rf.BATTERY_MAX));
		rig.machine(4, 0, 0, ModBlocks.ALLOY_MACHINE, 0);
		rig.set(3, 2, 0, net.minecraft.block.Blocks.CRAFTING_TABLE);
		return List.of(bank(Rf.BANK_MAX), bank(Rf.BANK_MAX), bank(Rf.BANK_MAX), new ItemStack(ModItems.ELECTRONUM_COIL), new ItemStack(ModItems.CARBON_STEEL_INGOT, 5));
	}

	private static ItemStack bank(int energy) {
		ItemStack stack = new ItemStack(ModBlocks.ELECTRONUM_BATTERY_BANK);
		if (energy > 0) stack.set(ModComponents.ENERGY, energy);
		return stack;
	}

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		MachineBlockEntity filling = r.be(3, -2, 0, MachineBlockEntity.class), full = r.be(3, 0, 0, MachineBlockEntity.class);
		int all = full.getEnergy() + r.be(4, 0, 0, MachineBlockEntity.class).getEnergy();
		check.accept(all == 500_000, "a Battery Bank 2 holds five times the first's 100,000 RF, got " + all);
		Rig.fastForward(world, r.at(4, 0, 0), 8, 240);
		check.accept(filling.getEnergy() == 500_000, "a generator fills it to the brim and no further, got " + filling.getEnergy());
		check.accept(full.getEnergy() == 500_000 - Rf.ALLOY_MAX + Rf.BATTERY_MAX, "it fills the machine beside it, and drains the battery in it, left " + full.getEnergy());
		check.accept(AnomalyData.of(r.get(3, 0, 0)) == null, "it holds no data, as the first");

		screen(filling, check);

		// broken and put back
		for (int energy : new int[]{0, 345_678, 500_000}) {
			filling.setEnergy(energy);
			List<ItemStack> drops = Block.getDroppedStacks(r.get(3, -2, 0), world, r.at(3, -2, 0), filling, null, new ItemStack(Items.NETHERITE_PICKAXE));
			check.accept(drops.size() == 1 && drops.getFirst().isOf(ModBlocks.ELECTRONUM_BATTERY_BANK_2.asItem()) && drops.getFirst().getOrDefault(ModComponents.ENERGY, 0) == energy, "broken, it keeps its " + energy + " RF, got " + drops);
			r.set(1, 0, 0, ModBlocks.ELECTRONUM_BATTERY_BANK_2);
			MachineBlockEntity again = r.be(1, 0, 0, MachineBlockEntity.class);
			again.readComponents(drops.getFirst());
			MachineBlockEntity loaded = (MachineBlockEntity) net.minecraft.block.entity.BlockEntity.createFromNbt(again.getPos(), again.getCachedState(), again.createNbtWithIdentifyingData(world.getRegistryManager()), world.getRegistryManager());
			check.accept(again.getEnergy() == energy && loaded != null && loaded.getEnergy() == energy, "and has it again when placed, and after the world is loaded");
		}
		Spills.breakBlock(world, r.at(1, 0, 0));

		// banks never feed banks, whichever they are
		MachineBlockEntity first = r.machine(2, -2, 0, ModBlocks.ELECTRONUM_BATTERY_BANK, 0);
		r.set(4, -2, 0, net.minecraft.block.Blocks.AIR);
		Rig.fastForward(world, r.at(4, 0, 0), 8, 60);
		check.accept(first.getEnergy() == 0 && filling.getEnergy() == 500_000, "it doesn't feed a first bank");
		first.setEnergy(Rf.BANK_MAX);
		filling.setEnergy(0);
		Rig.fastForward(world, r.at(4, 0, 0), 8, 60);
		check.accept(filling.getEnergy() == 0, "or a first bank it");
		Direction back = r.forward.getOpposite();
		check.accept(Joints.at(world, r.at(3, -2, 0), r.get(3, -2, 0), back) == null && Joints.at(world, r.at(2, -2, 0), r.get(2, -2, 0), r.forward) == null, "and no cable joins the two");
		MachineBlockEntity old = (MachineBlockEntity) net.minecraft.block.entity.BlockEntity.createFromNbt(first.getPos(), first.getCachedState(), first.createNbtWithIdentifyingData(world.getRegistryManager()), world.getRegistryManager());
		check.accept(old != null && old.getMaxEnergy() == Rf.BANK_MAX && first.createNbtWithIdentifyingData(world.getRegistryManager()).getString("id").equals("paratech:electronum_battery_bank"), "the first is saved as it always was, and holds as much");

		recipe(r, check);
	}

	/** What the screen is told, number by number as they are sent, in both units. */
	private static void screen(MachineBlockEntity bank, BiConsumer<Boolean, String> check) {
		PlayerEntity player = new MemeticSelftest.Patient((ServerWorld) bank.getWorld());
		EnergyScreenHandler screen = new EnergyScreenHandler(0, player.getInventory(), bank);
		for (int i = 0; i < bank.gui.size(); i++) check.accept((short) bank.gui.get(i) == bank.gui.get(i), "number " + i + " fits in the 16 bits it is sent in, " + bank.gui.get(i));
		String rf = Power.number(screen.get(0), Power.Unit.RF) + " / " + Power.text(screen.get(1), Power.Unit.RF), spu = Power.number(screen.get(0), Power.Unit.SPU) + " / " + Power.text(screen.get(1), Power.Unit.SPU);
		check.accept(rf.equals("500,000 / 500,000 RF") && spu.equals("50,000 / 50,000 SPU"), "a full one's screen says so in both units, got " + rf + " and " + spu);
	}

	private static ItemStack craft(ServerWorld world, int... energies) {
		ItemStack steel = new ItemStack(ModItems.CARBON_STEEL_INGOT);
		List<ItemStack> grid = new ArrayList<>(List.of(steel, bank(energies[0]), steel, bank(energies[1]), new ItemStack(ModItems.ELECTRONUM_COIL), steel, steel, bank(energies[2]), steel));
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, grid);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(m -> m.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	/** It takes three banks, and what was in them is in the new one: no more, no less. */
	private static void recipe(Rig r, BiConsumer<Boolean, String> check) {
		for (int[] in : new int[][]{{0, 0, 0}, {12_345, 0, 5}, {Rf.BANK_MAX, Rf.BANK_MAX, Rf.BANK_MAX}}) {
			ItemStack out = craft(r.world, in);
			int sum = in[0] + in[1] + in[2];
			check.accept(out.isOf(ModBlocks.ELECTRONUM_BATTERY_BANK_2.asItem()) && out.getCount() == 1 && out.getOrDefault(ModComponents.ENERGY, 0) == sum && out.contains(ModComponents.ENERGY) == sum > 0, "three banks with " + sum + " RF in them make one with as much, got " + out.getComponentChanges());
		}
		// a Crafting Machine goes by what is really in it, whatever its pattern was laid out with
		r.set(5, 2, 0, ModBlocks.CRAFTING_MACHINE);
		CrafterBlockEntity machine = r.be(5, 2, 0, CrafterBlockEntity.class);
		machine.setEnergy(Rf.CRAFTER_MAX);
		for (int i = 0; i < 9; i++) {
			boolean bank = i == 1 || i == 3 || i == 7;
			ItemStack cell = bank ? bank(Rf.BANK_MAX) : new ItemStack(i == 4 ? ModItems.ELECTRONUM_COIL : ModItems.CARBON_STEEL_INGOT);
			machine.setPattern(i, cell);
			machine.setStack(i, bank ? bank(1_000 * i) : cell);
		}
		for (int i = 0; i < Rf.CRAFT_TICKS + 1; i++) machine.serverTick(r.world);
		ItemStack made = machine.getStack(machine.slotOutput);
		check.accept(made.isOf(ModBlocks.ELECTRONUM_BATTERY_BANK_2.asItem()) && made.getOrDefault(ModComponents.ENERGY, 0) == 11_000, "a Crafting Machine keeps the charge too, and adds none, got " + made + " with " + made.getOrDefault(ModComponents.ENERGY, 0));
	}

	private BankChecks() {}
}
