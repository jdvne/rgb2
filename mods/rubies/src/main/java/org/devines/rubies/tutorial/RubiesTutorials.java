package org.devines.rubies.tutorial;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Direction;
import org.devines.packcore.Power;
import org.devines.rubies.Rubies;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.ModItems;
import org.devines.rubies.Spu;
import org.devines.rubies.item.LithiumBatteryItem;
import org.devines.rubies.machine.BatteryBufferBlockEntity;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachineBlockEntity;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.machine.SimpleGeneratorBlockEntity;
import org.devines.tryitout.Scene;
import org.devines.tryitout.Tutorial;
import org.devines.tryitout.TutorialProvider;

import java.util.ArrayList;
import java.util.List;

/**
 * Rubies's tutorials for the Try It Out menu. Text is in this mod's lang file under {@code tutorial.rubies.<name>}.
 * The player stands at (0, 0, -8) looking south (+z); +x is on their left. Machines are turned to face the player.
 */
public class RubiesTutorials implements TutorialProvider {

	private static Identifier id(String path) { return Identifier.of(Rubies.MOD_ID, path); }

	@Override
	public void registerTutorials() {
		Tutorial.builder(id("rubies")).mods(Rubies.MOD_ID).order(5).icon(() -> ModItems.RUBY)
			.scene("patch", s -> {
				s.fill(-4, 0, 3, 4, 4, 6, Blocks.STONE);
				s.fill(-4, 0, 3, 4, 1, 6, Blocks.DEEPSLATE);
				int[][] patch = {{-2, 2}, {-1, 2}, {-1, 3}, {0, 1}, {0, 2}, {0, 3}, {1, 1}, {1, 2}, {2, 3}, {-2, 0}, {-1, 0}, {-1, 1}, {1, 0}, {2, 1}};
				for (int[] p : patch) s.set(p[0], p[1], 3, p[1] <= 1 ? ModBlocks.DEEPSLATE_RUBY_ORE : ModBlocks.RUBY_ORE);
				machine(s, 4, 0, 1, Blocks.FURNACE);
				s.give(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COAL, 8));
			}).survival()
			.expect("a patch in the wall", s -> s.get(0, 2, 3).isOf(ModBlocks.RUBY_ORE) && s.get(0, 1, 3).isOf(ModBlocks.DEEPSLATE_RUBY_ORE))
			.register();

		Tutorial.builder(id("materials")).mods(Rubies.MOD_ID).order(10).icon(() -> ModItems.RAW_LITHIUM)
			.scene("ore", s -> {
				s.fill(-3, 0, 4, 3, 2, 4, Blocks.STONE);
				s.fill(-3, 0, 4, 3, 0, 4, Blocks.DEEPSLATE);
				for (int x = -2; x <= 2; x += 2) { s.set(x, 1, 4, ModBlocks.LITHIUM_ORE); s.set(x, 0, 4, ModBlocks.DEEPSLATE_LITHIUM_ORE); }
				machine(s, -3, 0, 1, Blocks.BLAST_FURNACE);
				machine(s, 3, 0, 1, Blocks.FURNACE);
				s.give(new ItemStack(Items.IRON_PICKAXE), new ItemStack(Items.COAL, 16));
			}).survival()
			.expect("ore in the wall", s -> s.get(0, 1, 4).isOf(ModBlocks.LITHIUM_ORE) && s.get(0, 0, 4).isOf(ModBlocks.DEEPSLATE_LITHIUM_ORE))
			.register();

		Tutorial.builder(id("power")).mods(Rubies.MOD_ID).order(20).icon(() -> ModBlocks.SIMPLE_GENERATOR)
			.scene("build", s -> {
				machine(s, 0, 0, 0, ModBlocks.SIMPLE_GENERATOR);
				s.blockEntity(0, 0, 0, SimpleGeneratorBlockEntity.class).setStack(SimpleGeneratorBlockEntity.SLOT_FUEL, new ItemStack(Items.COAL, 8));
				for (int z = 1; z <= 7; z++) s.set(0, 0, z, ModBlocks.COPPER_DUST);
				machine(s, 0, 0, 8, ModBlocks.BURR_MILL);
				s.blockEntity(0, 0, 8, BurrMillBlockEntity.class).setStack(BurrMillBlockEntity.SLOT_INPUT, new ItemStack(Items.IRON_INGOT, 16));
				s.give(new ItemStack(ModItems.COPPER_DUST, 32), new ItemStack(Items.COAL, 16), new ItemStack(Items.IRON_INGOT, 16),
					new ItemStack(Items.GOLD_INGOT, 8), new ItemStack(ModBlocks.BURR_MILL), new ItemStack(ModBlocks.SIMPLE_GENERATOR));
			})
			.with(Power.asText(Spu.GENERATOR_PER_SECOND), Power.asText(80 * Spu.GENERATOR_PER_SECOND), Power.asText(Spu.WIRE_PER_SECOND), Power.asText(Spu.MILL_PER_GRIND))
			.expect("the generator has coal", s -> !s.blockEntity(0, 0, 0, SimpleGeneratorBlockEntity.class).getStack(SimpleGeneratorBlockEntity.SLOT_FUEL).isEmpty())
			.expect("the mill has iron", s -> s.blockEntity(0, 0, 8, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_INPUT).isOf(Items.IRON_INGOT))
			.action("run", s -> fastForward(s, 60))
			.expect("the mill ground iron dust", s -> s.blockEntity(0, 0, 8, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(ModItems.IRON_DUST))
			.scene("wire", s -> {
				// left: a wire over a step (climbing); right: a long wire to a mill past the 15-hop reach
				for (int x : new int[]{4, -4}) {
					machine(s, x, 0, 0, ModBlocks.SIMPLE_GENERATOR);
					s.blockEntity(x, 0, 0, SimpleGeneratorBlockEntity.class).setEnergy(Spu.GENERATOR_MAX);
				}
				s.fill(4, 0, 3, 4, 0, 4, Blocks.STONE);
				s.set(4, 0, 1, ModBlocks.COPPER_DUST); s.set(4, 0, 2, ModBlocks.COPPER_DUST);
				s.set(4, 1, 3, ModBlocks.COPPER_DUST); s.set(4, 1, 4, ModBlocks.COPPER_DUST);
				s.set(4, 0, 5, ModBlocks.COPPER_DUST);
				machine(s, 4, 0, 6, ModBlocks.BURR_MILL);
				for (int z = 1; z <= 17; z++) s.set(-4, 0, z, ModBlocks.COPPER_DUST);
				machine(s, -3, 0, 15, ModBlocks.BURR_MILL);
				machine(s, -4, 0, 18, ModBlocks.BURR_MILL);
				for (int[] m : new int[][]{{4, 6}, {-3, 15}, {-4, 18}})
					s.blockEntity(m[0], 0, m[1], BurrMillBlockEntity.class).setStack(BurrMillBlockEntity.SLOT_INPUT, new ItemStack(Items.IRON_INGOT, 16));
				s.give(new ItemStack(ModItems.COPPER_DUST, 32), new ItemStack(Blocks.STONE, 16));
				org.devines.rubies.power.CopperWire.flush(s.world()); // settle the glow now (the selftest checks it right away)
			})
			.expect("the climbing wire glows at the top", s -> s.get(4, 1, 4).get(org.devines.rubies.power.CopperDustBlock.POWER) > 0)
			.expect("the far wire is dark past 15", s -> s.get(-4, 0, 17).get(org.devines.rubies.power.CopperDustBlock.POWER) == 0
				&& s.get(-4, 0, 15).get(org.devines.rubies.power.CopperDustBlock.POWER) > 0)
			.action("run_wire", s -> fastForward(s, 30))
			.expect("the near mills ran, the far one didn't", s -> s.blockEntity(4, 0, 6, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(ModItems.IRON_DUST)
				&& s.blockEntity(-3, 0, 15, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(ModItems.IRON_DUST)
				&& s.blockEntity(-4, 0, 18, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isEmpty())
			.register();

		Tutorial.builder(id("machining")).mods(Rubies.MOD_ID).order(30).icon(() -> ModBlocks.MACHINING_TABLE).with(Power.asText(Spu.TABLE_PER_CRAFT))
			.scene("burr", s -> {
				machine(s, 0, 0, 2, ModBlocks.MACHINING_TABLE);
				MachiningTableBlockEntity table = s.blockEntity(0, 0, 2, MachiningTableBlockEntity.class);
				table.setEnergy(5 * Spu.TABLE_PER_CRAFT);
				// the burr, mirrored: top row "I I " drawn as " I I"
				for (int slot : new int[]{1, 3, 4, 5, 6, 7}) table.setStack(slot, new ItemStack(Items.IRON_INGOT));
				s.give(new ItemStack(ModItems.LITHIUM_INGOT, 8), new ItemStack(Items.IRON_INGOT, 12));
			})
			.expect("the table offers a burr", s -> s.blockEntity(0, 0, 2, MachiningTableBlockEntity.class).preview().isOf(ModItems.BURR))
			.text("recipes")
			.register();

		Tutorial.builder(id("batteries")).mods(Rubies.MOD_ID).order(40).icon(() -> ModItems.LITHIUM_BATTERY).with(Power.asText(Spu.BATTERY_MAX))
			.scene("build", s -> {
				// left: a full generator charging an empty battery; right: a buffer draining a full battery into a mill
				machine(s, 3, 0, 1, ModBlocks.SIMPLE_GENERATOR);
				SimpleGeneratorBlockEntity gen = s.blockEntity(3, 0, 1, SimpleGeneratorBlockEntity.class);
				gen.setEnergy(Spu.GENERATOR_MAX);
				gen.setStack(SimpleGeneratorBlockEntity.SLOT_BATTERY, new ItemStack(ModItems.LITHIUM_BATTERY));
				machine(s, -3, 0, 1, ModBlocks.BATTERY_BUFFER);
				s.blockEntity(-3, 0, 1, BatteryBufferBlockEntity.class).setStack(BatteryBufferBlockEntity.SLOT_BATTERY,
					LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX));
				for (int z = 2; z <= 5; z++) s.set(-3, 0, z, ModBlocks.COPPER_DUST);
				machine(s, -3, 0, 6, ModBlocks.BURR_MILL);
				s.blockEntity(-3, 0, 6, BurrMillBlockEntity.class).setStack(BurrMillBlockEntity.SLOT_INPUT, new ItemStack(Items.IRON_INGOT, 16));
				s.give(LithiumBatteryItem.charged(ModItems.LITHIUM_BATTERY, Spu.BATTERY_MAX), new ItemStack(ModItems.LITHIUM_BATTERY),
					new ItemStack(ModBlocks.BATTERY_BUFFER), new ItemStack(ModItems.COPPER_DUST, 16));
			})
			.with(Power.asText(Spu.BATTERY_PER_SECOND), Power.asText(Spu.BATTERY_PER_SECOND))
			.expect("a full battery sits in the buffer", s -> LithiumBatteryItem.getEnergy(
				s.blockEntity(-3, 0, 1, BatteryBufferBlockEntity.class).getStack(BatteryBufferBlockEntity.SLOT_BATTERY)) > 0)
			.action("run", s -> fastForward(s, 30))
			.expect("the battery charged and the mill ground", s -> LithiumBatteryItem.getEnergy(
					s.blockEntity(3, 0, 1, SimpleGeneratorBlockEntity.class).getStack(SimpleGeneratorBlockEntity.SLOT_BATTERY)) > 0
				&& s.blockEntity(-3, 0, 6, BurrMillBlockEntity.class).getStack(BurrMillBlockEntity.SLOT_OUTPUT).isOf(ModItems.IRON_DUST))
			.text("hoppers")
			.register();
	}

	/** Place a block turned toward the player (north), if it has a facing. */
	private static void machine(Scene s, int x, int y, int z, Block block) {
		BlockState state = block.getDefaultState();
		if (state.contains(Properties.HORIZONTAL_FACING)) state = state.with(Properties.HORIZONTAL_FACING, Direction.NORTH);
		s.set(x, y, z, state);
	}

	/** Run every machine in the plot forward, interleaved tick by tick so wire pushes land mid-run (like /rubies ff). */
	private static void fastForward(Scene s, int seconds) {
		List<MachineBlockEntity> machines = new ArrayList<>();
		for (int x = -24; x <= 24; x++) for (int z = -10; z <= 24; z++) for (int y = -1; y <= 3; y++)
			if (s.world().getBlockEntity(s.pos(x, y, z)) instanceof MachineBlockEntity m) machines.add(m);
		for (int t = 0; t < seconds * 20; t++) for (MachineBlockEntity m : machines) m.fastForward(1);
	}
}
