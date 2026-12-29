package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidConstants;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidStorage;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.SidedInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.DrugMachineBlockEntity;
import org.devines.paratech.machine.DrugMachineBlockEntity.Status;
import org.devines.paratech.memetic.AmnesticItem;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;

import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for the drug machine and amnestics. */
final class AmnesticSelftest {
	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		check.accept(Selftest.craft(world, "GJGCMCIBI", 'G', Items.GLASS, 'J', ModItems.GOLD_JEWEL, 'C', ModItems.COPPER_COIL, 'M', ModItems.BASIC_MACHINE_CORE, 'I', Items.IRON_INGOT, 'B', Items.IRON_BARS).isOf(ModBlocks.DRUG_MACHINE.asItem()), "the drug machine's recipe");
		machine(rig.apply("drug", 700), check);
		drunk(world, new MemeticSelftest.Patient(world), check);
	}

	private static void machine(Rig r, BiConsumer<Boolean, String> check) {
		// the rig, after 35 seconds: each made what it had the ingredients for
		DrugMachineBlockEntity f = r.be(4, -2, 0, DrugMachineBlockEntity.class), e = r.be(4, 0, 0, DrugMachineBlockEntity.class), e2 = r.be(4, 2, 0, DrugMachineBlockEntity.class);
		made(f, ModItems.CLASS_F_AMNESTICS, 3, "essence, water and bottles", check);
		check.accept(f.count(ModItems.AMNESIA_WORM_ESSENCE) == 5 && f.count(Items.GLASS_BOTTLE) == 5 && f.tank.amount == 0 && f.status() == Status.FLUID, "a bucket does for three, with one essence and one bottle each: " + f.status() + " " + f.tank.amount);
		check.accept(f.getStack(DrugMachineBlockEntity.SLOT_FLUID).isOf(Items.BUCKET), "the bucket stays, empty");
		made(e, ModItems.CLASS_E_AMNESTICS, 1, "three class F amnestics and data", check);
		made(e2, ModItems.CLASS_E_AMNESTICS, 1, "three essences in three slots and data", check);
		check.accept(e.count(ModItems.CLASS_F_AMNESTICS) == 0 && e2.count(ModItems.AMNESIA_WORM_ESSENCE) == 0 && e.count(ModItems.ANOMALOUS_DATA_TOOL) == 1, "the inputs are used up, the data tool isn't");
		int bank = r.be(5, -2, 0, org.devines.paratech.machine.MachineBlockEntity.class).getEnergy();
		check.accept(f.getEnergy() + bank == Rf.DRUG_MAX + Rf.BANK_MAX - 30_000, "10,000 RF each, " + (f.getEnergy() + bank) + " left");

		// by hand
		f.clear();
		f.setEnergy(Rf.DRUG_MAX);
		run(r, f, 1);
		check.accept(f.status() == Status.NOTHING, "nothing in, nothing to do");
		f.setStack(0, new ItemStack(ModItems.AMNESIA_WORM_ESSENCE, 2));
		f.setStack(DrugMachineBlockEntity.SLOT_FLUID, new ItemStack(Items.LAVA_BUCKET));
		run(r, f, 1);
		check.accept(f.status() == Status.FLUID && f.tank.amount == 0 && f.getStack(DrugMachineBlockEntity.SLOT_FLUID).isOf(Items.LAVA_BUCKET), "lava stays in its bucket");
		check.accept(!f.isValid(DrugMachineBlockEntity.SLOT_FLUID, new ItemStack(Items.LAVA_BUCKET)) && f.isValid(DrugMachineBlockEntity.SLOT_FLUID, new ItemStack(Items.WATER_BUCKET)), "and has no place there, as water has");
		f.setStack(DrugMachineBlockEntity.SLOT_FLUID, new ItemStack(Items.WATER_BUCKET));
		run(r, f, 1);
		check.accept(f.status() == Status.BOTTLE && f.tank.amount == FluidConstants.BUCKET, "then it wants a bottle");
		f.setStack(DrugMachineBlockEntity.SLOT_BOTTLE, new ItemStack(Items.GLASS_BOTTLE, 4));
		f.setStack(DrugMachineBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.MEMETICS_1));
		run(r, f, 1);
		check.accept(f.status() == Status.TOO_FEW, "with data in it, it waits for a third essence, got " + f.status());
		f.setStack(DrugMachineBlockEntity.SLOT_DATA, ModItems.tool(AnomalyData.MONSTER_3));
		run(r, f, 1);
		check.accept(f.status() == Status.WORKING && f.getCachedState().get(AlloyFurnaceBlock.LIT), "other data makes no difference");
		run(r, f, 198);
		check.accept(f.getStack(DrugMachineBlockEntity.SLOT_OUTPUT).isEmpty(), "not done before ten seconds");
		run(r, f, 1);
		check.accept(f.getStack(DrugMachineBlockEntity.SLOT_OUTPUT).isOf(ModItems.CLASS_F_AMNESTICS), "but then");
		f.setEnergy(49);
		run(r, f, 1);
		check.accept(f.status() == Status.POWER && f.getEnergy() == 49, "50 RF a tick or nothing");
		f.setStack(1, new ItemStack(Items.DIRT));
		run(r, f, 1);
		check.accept(f.status() == Status.NOTHING && !f.isValid(1, new ItemStack(Items.DIRT)), "nothing that isn't an ingredient");

		// tubes, hoppers and pipes
		f.clear();
		SidedInventory into = f;
		ItemStack rest = HopperBlockEntity.transfer(null, into, new ItemStack(ModItems.AMNESIA_WORM_ESSENCE, 16), Direction.UP);
		rest = HopperBlockEntity.transfer(null, into, new ItemStack(ModItems.AMNESIA_WORM_ESSENCE, 16), Direction.UP);
		check.accept(f.getStack(0).getCount() == 16 && f.getStack(1).isEmpty() && rest.getCount() == 16, "hoppers fill one slot with one kind");
		HopperBlockEntity.transfer(null, into, new ItemStack(Items.GLASS_BOTTLE), Direction.UP);
		check.accept(f.getStack(DrugMachineBlockEntity.SLOT_BOTTLE).getCount() == 1 && !f.canExtract(DrugMachineBlockEntity.SLOT_BOTTLE, new ItemStack(Items.GLASS_BOTTLE), Direction.DOWN) && f.canExtract(DrugMachineBlockEntity.SLOT_FLUID, new ItemStack(Items.BUCKET), Direction.DOWN), "bottles go to theirs; empty buckets come out");
		long room = Rf.DRUG_TANK - f.tank.amount;
		try (Transaction t = Transaction.openOuter()) {
			var pipe = FluidStorage.SIDED.find(r.world, f.getPos(), Direction.UP);
			check.accept(pipe != null && pipe.insert(FluidVariant.of(Fluids.LAVA), FluidConstants.BUCKET, t) == 0 && pipe.insert(FluidVariant.of(Fluids.WATER), 9 * FluidConstants.BUCKET, t) == room, "pipes fill the tank, with water only");
			t.commit();
		}
		DrugMachineBlockEntity back = new DrugMachineBlockEntity(f.getPos(), f.getCachedState());
		back.read(f.createNbt(r.world.getRegistryManager()), r.world.getRegistryManager());
		check.accept(back.tank.amount == Rf.DRUG_TANK && back.tank.variant.isOf(Fluids.WATER) && back.getStack(0).getCount() == 16, "it all survives saving");
	}

	private static void run(Rig r, DrugMachineBlockEntity machine, int ticks) { for (int i = 0; i < ticks; i++) machine.serverTick(r.world); }

	private static void made(DrugMachineBlockEntity machine, Item what, int n, String from, BiConsumer<Boolean, String> check) {
		ItemStack out = machine.getStack(DrugMachineBlockEntity.SLOT_OUTPUT);
		check.accept(out.isOf(what) && out.getCount() == n, n + " " + what + " from " + from + ", got " + out);
	}

	private static void drunk(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		for (Item item : new Item[]{ModItems.CLASS_F_AMNESTICS, ModItems.CLASS_E_AMNESTICS}) {
			AmnesticItem drug = (AmnesticItem) item;
			for (Cognitohazard h : Cognitohazard.values()) Cognitohazards.give(player, h);
			player.setStackInHand(Hand.MAIN_HAND, new ItemStack(drug, 2));
			player.experienceLevel = 5;
			ItemStack left = player.getMainHandStack().finishUsing(world, player);
			check.accept(player.experienceLevel == 5 - drug.levels && left.getCount() == 1 && player.getInventory().count(Items.GLASS_BOTTLE) == 1, "it costs them, and gives the bottle back: " + player.experienceLevel + " levels left");
			check.accept(Cognitohazards.of(player).stream().allMatch(h -> h.hazardClass < drug.hazardClass) && Cognitohazards.of(player).size() == java.util.Arrays.stream(Cognitohazard.values()).filter(h -> h.hazardClass < drug.hazardClass).count(), "it clears its class and the milder ones, left " + Cognitohazards.of(player));
			// with too few levels, or none, it works all the same, takes what there is, and leaves the progress to the next one
			for (int has = 0; has < drug.levels; has++) {
				player.getInventory().clear();
				player.setStackInHand(Hand.MAIN_HAND, new ItemStack(drug, 2));
				Cognitohazards.give(player, Cognitohazard.HUNGER);
				player.experienceLevel = has;
				player.experienceProgress = 0.5f;
				player.totalExperience = 10;
				check.accept(drug.use(world, player, Hand.MAIN_HAND).isAccepted() && player.isUsingItem(), drug + " can be drunk with " + has + " levels");
				player.stopUsingItem();
				player.getMainHandStack().finishUsing(world, player);
				check.accept(player.experienceLevel == 0 && player.experienceProgress == 0.5f && player.totalExperience == 10 && !Cognitohazards.has(player, Cognitohazard.HUNGER), "and works, for all of them: " + player.experienceLevel + " left, " + player.experienceProgress);
			}
			player.getAbilities().creativeMode = true;
			player.experienceLevel = 5;
			new ItemStack(drug).finishUsing(world, player);
			check.accept(player.experienceLevel == 5, "creative players pay nothing");
			player.getAbilities().creativeMode = false;
			player.experienceLevel = 0;
			player.experienceProgress = player.totalExperience = 0;
			player.getInventory().clear();
		}
		check.accept(ModItems.CLASS_F_AMNESTICS instanceof AmnesticItem f && f.levels == 1 && ModItems.CLASS_E_AMNESTICS instanceof AmnesticItem e && e.levels == 3, "1 and 3 levels");
	}

	private AmnesticSelftest() {}
}
