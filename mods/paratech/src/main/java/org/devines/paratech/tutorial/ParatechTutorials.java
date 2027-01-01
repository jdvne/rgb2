package org.devines.paratech.tutorial;

import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.Direction;
import org.devines.packcore.Power;
import org.devines.paratech.Rf;
import org.devines.paratech.world.Drones;
import org.devines.paratech.world.GatewayResidue;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.command.Rig;
import org.devines.paratech.command.Rigs;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.AlloyFurnaceBlockEntity;
import org.devines.paratech.machine.AlloyMachineBlockEntity;
import org.devines.paratech.machine.CrafterBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.ReconstitutionTableBlockEntity;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.tryitout.Scene;
import org.devines.tryitout.Tutorial;
import org.devines.tryitout.TutorialProvider;

/** Paratech's tutorials for the Try It Out menu; the scenes are the {@link Rigs} that {@code /paratech rig} builds. Text: {@code tutorial.paratech.*}. */
public class ParatechTutorials implements TutorialProvider {
	@Override
	public void registerTutorials() {
		start("scrantonum", 10, () -> ModItems.SCRANTONUM_INGOT)
			.scene("drones", s -> build(s, "drones")).survival()
			.expect("a drone stands there", s -> Drones.isDrone(rig(s).get(12, 0, 4)))
			.text("where")
			.register();

		start("alloys", 20, () -> ModBlocks.ALLOY_FURNACE.asItem())
			.scene("furnace", s -> build(s, "alloy"))
			.action("run", s -> run(s, 40))
			.expect("electronum came out", s -> rig(s).be(4, 0, 0, AlloyFurnaceBlockEntity.class).getStack(AlloyFurnaceBlockEntity.SLOT_OUTPUT).isOf(ModItems.ELECTRONUM_INGOT))
			.scene("machine", s -> build(s, "alloy_machine")).with(Power.asText(Rf.ALLOY_PER_TICK), Power.asText(200 * Rf.ALLOY_PER_TICK))
			.action("run_machine", s -> run(s, 20)).with(Power.asText(200 * Rf.ALLOY_PER_TICK))
			.expect("the machine made electronum", s -> rig(s).be(4, 0, 0, AlloyMachineBlockEntity.class).getStack(AlloyMachineBlockEntity.SLOT_OUTPUT).isOf(ModItems.ELECTRONUM_INGOT))
			.text("recipes")
			.register();

		start("data", 30, () -> ModItems.ANOMALOUS_DATA_TOOL)
			.scene("sources", s -> build(s, "data"))
			.expect("a loop block to record", s -> AnomalyData.of(rig(s).get(6, 2, 0)) == AnomalyData.SPATIAL_1)
			.scene("monsters", s -> build(s, "monsters"))
			.expect("a table to record", s -> AnomalyData.of(rig(s).get(5, -5, 0)) == AnomalyData.THAUMATURGY_1)
			.scene("table", s -> build(s, "table"))
			.expect("the table offers a generator", s -> rig(s).be(4, 0, 0, ReconstitutionTableBlockEntity.class).preview().isOf(ModBlocks.PERPETUAL_MOTION_GENERATOR_1.asItem()))
			.text("recipes")
			.register();

		start("power", 40, () -> ModBlocks.ELECTRONUM_BATTERY_BANK.asItem())
			.scene("motion", s -> { build(s, "power"); s.give(Items.IRON_PICKAXE, 1); }).survival() // the bank only drops, charge and all, in survival
			.with(Power.asText(Rf.MOTION_PER_TICK), Power.asText(Rf.BANK_MAX))
			.action("run_motion", s -> run(s, 20))
			.expect("the bank filled", s -> rig(s).be(4, 0, 0, MachineBlockEntity.class).getEnergy() > 0)
			.scene("spawner", s -> build(s, "spawner")).with(Power.asText(Rf.SPAWNER_PER_TICK))
			.action("run_spawner", s -> run(s, 20))
			.expect("the spawner generator filled its bank", s -> rig(s).be(6, 6, 0, MachineBlockEntity.class).getEnergy() > 0)
			.scene("wire", s -> build(s, "wire")).with(Power.asText(Rf.WIRE_PER_TICK))
			.action("run_wire", s -> run(s, 2))
			.expect("the wire filled the far machine", s -> rig(s).be(4, 4, 0, MachineBlockEntity.class).getEnergy() > 0)
			.register();

		start("motion", 45, () -> ModBlocks.PERPETUAL_MOTION_GENERATOR_4.asItem())
			.with(Power.asText(Rf.MOTION_8_PER_TICK))
			.scene("upgrade", s -> build(s, "upgrade"))
			.expect("the table offers a generator 2", s -> rig(s).be(4, 0, 0, ReconstitutionTableBlockEntity.class).preview().isOf(ModBlocks.PERPETUAL_MOTION_GENERATOR_2.asItem()))
			.scene("generators", s -> build(s, "generators"))
			.with(Power.asNumber(Rf.MOTION_PER_TICK), Power.asNumber(Rf.MOTION_2_PER_TICK), Power.asNumber(Rf.MOTION_3_PER_TICK), Power.asNumber(Rf.MOTION_4_PER_TICK), Power.asNumber(Rf.MOTION_5_PER_TICK), Power.asNumber(Rf.MOTION_6_PER_TICK), Power.asNumber(Rf.MOTION_7_PER_TICK), Power.asText(Rf.MOTION_8_PER_TICK))
			.action("run_generators", s -> run(s, 20))
			.expect("the fourth filled its bank", s -> rig(s).be(4, Rigs.lane(3), 0, MachineBlockEntity.class).getEnergy() > 0)
			.text("parts")
			.text("recipes")
			.register();

		start("machines", 50, () -> ModBlocks.CRAFTING_MACHINE.asItem())
			.with(Power.asText(Rf.CRAFTER_PER_TICK))
			.scene("crafting", s -> build(s, "crafting"))
			.action("run_crafting", s -> run(s, 20))
			.expect("sticks arrived", s -> rig(s).be(4, 1, 0, ChestBlockEntity.class).count(Items.STICK) > 0)
			.scene("reconstitution", s -> build(s, "machine"))
			.action("run_reconstitution", s -> run(s, 5))
			.expect("it made a spawner generator", s -> {
				CrafterBlockEntity m = rig(s).be(4, 0, 0, CrafterBlockEntity.class);
				return m.getStack(m.slotOutput).isOf(ModBlocks.SPAWNER_GENERATOR.asItem());
			})
			.register();

		start("breaking", 55, () -> ModBlocks.BREAKING_MACHINE.asItem())
			.scene("machine", s -> build(s, "breaking")).with(Power.asText(Rf.BREAK_COST))
			.action("run", s -> run(s, 5))
			.expect("cobblestone reached the chest", s -> rig(s).be(4, -2, 0, ChestBlockEntity.class).count(Items.COBBLESTONE) == 1)
			.text("rules")
			.register();

		start("storage", 60, () -> ModBlocks.CATALOG_CONTAINER.asItem())
			.scene("containers", s -> build(s, "storage"))
			.expect("the barrel is stocked", s -> rig(s).be(4, 2, 0, StorageBlockEntity.class).entries.getFirst().amount > 64)
			.scene("tubes", s -> build(s, "tubes"))
			.action("run_tubes", s -> run(s, 20))
			.expect("iron went down the filtered branch", s -> rig(s).be(6, 0, 0, StorageBlockEntity.class).entries.getFirst().variant.isOf(Items.IRON_INGOT))
			.register();

		start("gateway", 65, () -> ModBlocks.GATEWAY_EXPERIMENT.asItem())
			.scene("use", s -> build(s, "gateway")).with(Power.asText(Rf.GATEWAY_COST))
			.expect("the gateway is charged", s -> rig(s).be(3, 0, 0, MachineBlockEntity.class).getEnergy() == Rf.GATEWAY_COST)
			.expect("something unseen to record", s -> s.entities(GatewayResidue.class).size() == 1)
			.text("recipe")
			.register();

		start("staircase", 70, () -> Items.IRON_DOOR).text("find").text("escape").register();
		start("obelisk", 80, () -> Items.SMOOTH_BASALT).text("find").register();
	}

	private static Tutorial.Builder start(String name, int order, java.util.function.Supplier<net.minecraft.item.ItemConvertible> icon) {
		return Tutorial.builder(Paratech.id(name)).mods(Paratech.MOD_ID).order(order).icon(icon);
	}

	/** The player stands at (0, 0, -8); rigs are built from there, looking south. */
	private static Rig rig(Scene s) { return new Rig(s.world(), s.pos(0, 0, -6), Direction.SOUTH); }

	private static void build(Scene s, String name) { s.give(Rigs.build(rig(s), name).toArray(ItemStack[]::new)); }

	private static void run(Scene s, int seconds) { Rig.fastForward(s.world(), s.pos(0, 0, 0), 12, seconds * 20); }
}
