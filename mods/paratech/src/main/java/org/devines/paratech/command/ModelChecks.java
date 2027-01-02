package org.devines.paratech.command;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ConnectingBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.machine.FacingPoweredBlock;
import org.devines.paratech.machine.Joints;
import org.devines.paratech.machine.PoweredBlock;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.machine.ProcessingExperimentBlock.Stage;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.SpawnerGeneratorBlock;
import org.devines.paratech.tube.TubeBlock;
import org.devines.paratech.tube.TubeEnd;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/** The blocks one can see into ({@link ModBlocks#OPENWORK}): all of them side by side, alone and joined to things, and the checks that they are still solid blocks to everything but light, and show what is joined. */
final class ModelChecks {
	/** In front, those that always look alike, and the second processing experiment as it is on its own; behind them and one up, those with states: idle on the left of each pair, at work on the right. */
	private static final List<Block> STEADY = List.of(ModBlocks.ITEM_BRIDGE, ModBlocks.POWER_BRIDGE, ModBlocks.PERPETUAL_MOTION_GENERATOR_1, ModBlocks.PERPETUAL_MOTION_GENERATOR_2, ModBlocks.PERPETUAL_MOTION_GENERATOR_3,
		ModBlocks.PERPETUAL_MOTION_GENERATOR_4, ModBlocks.PERPETUAL_MOTION_GENERATOR_5, ModBlocks.PERPETUAL_MOTION_GENERATOR_6, ModBlocks.PERPETUAL_MOTION_GENERATOR_7, ModBlocks.PERPETUAL_MOTION_GENERATOR_8, ModBlocks.ELECTRONUM_BATTERY_BANK, ModBlocks.ELECTRONUM_BATTERY_BANK_2, ModBlocks.CREATIVE_GENERATOR,
		ModBlocks.GATEWAY_EXPERIMENT, ModBlocks.RECONSTITUTION_TABLE, ModBlocks.RECONSTITUTION_MACHINE, ModBlocks.PROCESSING_EXPERIMENT_2);
	private static final List<Block> LIT = List.of(ModBlocks.THAUMATURGY_EXPERIMENT, ModBlocks.THAUMATURGY_EXPERIMENT_2, ModBlocks.GLYPH_EXPERIMENT);
	private static final int FRONT = 4, BACK = 7, PROCESSING = 3, SPAWNER = 11;

	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 9, -16, 16, 5);
		rig.fill(BACK, BACK, -12, 14, 0, 0, Blocks.SMOOTH_STONE);
		for (int i = 0; i < STEADY.size(); i++) rig.set(FRONT, 2 * i + 1 - STEADY.size(), 0, STEADY.get(i));
		rig.set(BACK, -11, 1, ModBlocks.SPAWNER_GENERATOR);
		for (int i = 0; i < LIT.size(); i++) for (boolean on : new boolean[]{false, true}) rig.set(BACK, 4 * i - 9 + (on ? 2 : 0), 1, LIT.get(i).getDefaultState().with(Properties.LIT, on));
		NbtCompound calm = new NbtCompound(); // it is lit for show: no being comes for years
		calm.putInt("Wait", Integer.MAX_VALUE);
		rig.world.getBlockEntity(rig.at(BACK, -7, 1)).read(calm, rig.world.getRegistryManager());
		for (Stage stage : Stage.values()) {   // power for two of them out of the shelf; the one at work has cogs for three and a half minutes
			int r = PROCESSING + 2 * stage.ordinal();
			if (stage == Stage.WORKING || stage == Stage.SOURCE) rig.set(BACK, r, 0, ModBlocks.CREATIVE_GENERATOR);
			rig.set(BACK, r, 1, ModBlocks.PROCESSING_EXPERIMENT.getDefaultState().with(ProcessingExperimentBlock.STAGE, stage));
			ProcessingExperimentBlockEntity be = rig.be(BACK, r, 1, ProcessingExperimentBlockEntity.class);
			if (stage == Stage.DORMANT || stage == Stage.SOURCE) be.setProcessed(Processed.ALL);
			if (stage == Stage.WORKING) {
				ItemStack[] cogs = {new ItemStack(ModItems.IRON_COG, 64), new ItemStack(ModItems.IRON_COG, 36), new ItemStack(ModItems.CARBON_STEEL_COG, 10), new ItemStack(ModItems.SCRANTONUM_COG)};
				for (int i = 0; i < cogs.length; i++) be.setStack(i, cogs[i]);
			}
		}
		rig.set(BACK, SPAWNER + 2, 0, Blocks.SPAWNER); // an empty one, so nothing comes out of it
		for (int i = 0; i < 3; i++) rig.set(BACK, SPAWNER + i, 1, ModBlocks.SPAWNER_GENERATOR);
		return List.of(new ItemStack(ModBlocks.SPAWNER_GENERATOR, 16), new ItemStack(ModItems.ANOMALOUS_DATA_TOOL));
	}

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		Rig.fastForward(r.world, r.at(BACK, 0, 0), 16, 60);
		Set<Block> shown = new HashSet<>();
		for (int side = -16; side <= 16; side++) for (int[] row : new int[][]{{FRONT, 0}, {BACK, 1}}) {
			BlockPos at = r.at(row[0], side, row[1]);
			BlockState s = r.world.getBlockState(at);
			if (!ModBlocks.OPENWORK.contains(s.getBlock())) continue;
			shown.add(s.getBlock());
			// drawn wrong, or dark inside, if not
			check.accept(!s.isOpaque() && !s.isOpaqueFullCube() && s.getOpacity() < 15, s + " lets light and sight through, so what is behind it is drawn");
			if (s.isOf(ModBlocks.GATEWAY_EXPERIMENT)) continue; // half a block, as ever
			boolean firm = s.isSolidBlock(r.world, at) && s.shouldSuffocate(r.world, at);
			for (Direction d : Direction.values()) firm &= s.isSideSolidFullSquare(r.world, at, d);
			check.accept(firm, s + " is still a solid block: it passes on redstone, holds a torch on each side, and nothing fits in it");
		}
		angles(check);
		check.accept(shown.size() == ModBlocks.OPENWORK.size(), "the models rig shows all " + ModBlocks.OPENWORK.size() + " of them, got " + shown.size());
		for (int i = 0; i < LIT.size(); i++) check.accept(!r.get(BACK, 4 * i - 9, 1).get(Properties.LIT) && r.get(BACK, 4 * i - 7, 1).get(Properties.LIT), LIT.get(i) + " is there idle and at work, and stays so");
		for (Stage stage : Stage.values()) {
			BlockState s = r.get(BACK, PROCESSING + 2 * stage.ordinal(), 1);
			check.accept(s.get(ProcessingExperimentBlock.STAGE) == stage, "a processing experiment stays " + stage.asString() + ", got " + s);
		}
		BlockState middle = r.get(BACK, SPAWNER + 1, 1);
		check.accept(middle.get(SpawnerGeneratorBlock.ACTIVE) && !r.get(BACK, -11, 1).get(SpawnerGeneratorBlock.ACTIVE), "the spawner generators on the right work, the one on the left doesn't");
	}

	/** In the inventory a block of ours is seen from where vanilla's blocks are: none of its models turns itself another way. */
	private static void angles(BiConsumer<Boolean, String> check) {
		for (Identifier id : Registries.BLOCK.getIds()) {
			if (!id.getNamespace().equals(Paratech.MOD_ID)) continue;
			try (InputStream in = ModelChecks.class.getResourceAsStream("/assets/paratech/models/block/" + id.getPath() + ".json")) {
				if (in == null) continue;
				JsonObject display = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("display");
				check.accept(display == null || !display.has("gui"), id + " is drawn in the inventory at the angle of vanilla's blocks, got " + display);
			} catch (IOException e) { check.accept(false, "reading the model of " + id + ": " + e); }
		}
	}

	// ---- what is joined to them ------------------------------------------------------------------------------------

	private static final int PER_ROW = 6, STEP = 4;
	/** Copper dust, if Rubies is there. */
	private static final Identifier DUST = Identifier.of("rubies", "copper_dust");

	private static int row(int i) { return i / PER_ROW; }
	/** Where the i-th is: rows one behind the other, each two higher. */
	private static int f(int i) { return 4 + 4 * row(i); }
	private static int r(int i) { return STEP * (i % PER_ROW) - 10; }
	private static int u(int i) { return 2 * row(i); }

	/** Each with something on five sides: cables on the left, on top and below, a tube behind, dust on the right. Last, a generator right beside a bank, two spawner generators in one with cables, and a reconstitution table that nothing joins. */
	static List<ItemStack> connected(Rig rig) {
		rig.clear(1, 18, -12, 14, 10);
		int count = Joints.BLOCKS.size();
		for (int i = 0; i <= row(count + 2); i++) rig.fill(3 + 4 * i, 6 + 4 * i, -12, 13, -1, 2 * i - 1, Blocks.SMOOTH_STONE);
		for (int i = 0; i < count; i++) {
			Block block = Joints.BLOCKS.get(i);
			boolean powered = block instanceof PoweredBlock;
			rig.set(f(i), r(i), u(i), block);
			rig.set(f(i) + 1, r(i), u(i), ModBlocks.ITEM_TUBE);
			rig.set(f(i), r(i), u(i) + 1, powered ? ModBlocks.ELECTRONUM_WIRE : ModBlocks.ITEM_TUBE);
			rig.set(f(i), r(i), u(i) - 1, powered ? ModBlocks.ELECTRONUM_WIRE : ModBlocks.ITEM_TUBE);
			rig.set(f(i), r(i) - 1, u(i), powered ? ModBlocks.ELECTRONUM_WIRE : ModBlocks.ITEM_TUBE);
			if (powered && Registries.BLOCK.containsId(DUST)) rig.set(f(i), r(i) + 1, u(i), Registries.BLOCK.get(DUST));
		}
		rig.set(f(count), r(count), u(count), ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
		rig.set(f(count), r(count) + 1, u(count), ModBlocks.ELECTRONUM_BATTERY_BANK);
		int last = count + 1;
		for (int i = 0; i < 2; i++) rig.set(f(last), r(last) + i, u(last), ModBlocks.SPAWNER_GENERATOR);
		for (int side : new int[]{-1, 2}) rig.set(f(last), r(last) + side, u(last), ModBlocks.ELECTRONUM_WIRE);
		rig.set(f(last), r(last) + 1, u(last) + 1, ModBlocks.ELECTRONUM_WIRE);
		int table = count + 2;
		rig.set(f(table), r(table), u(table), ModBlocks.RECONSTITUTION_TABLE);
		rig.set(f(table) + 1, r(table), u(table), ModBlocks.ITEM_TUBE);
		rig.set(f(table), r(table), u(table) + 1, ModBlocks.OPAQUE_ITEM_TUBE);
		rig.set(f(table), r(table) - 1, u(table), ModBlocks.ELECTRONUM_WIRE);
		if (Registries.BLOCK.containsId(DUST)) rig.set(f(table), r(table) + 1, u(table), Registries.BLOCK.get(DUST));
		return List.of(new ItemStack(ModBlocks.ELECTRONUM_WIRE, 64), new ItemStack(ModBlocks.ITEM_TUBE, 64), new ItemStack(Registries.ITEM.get(DUST), 64), new ItemStack(ModBlocks.SPAWNER_GENERATOR, 16));
	}

	private static Joints.Kind joint(Rig r, int f, int side, int u, Direction d) { return Joints.at(r.world, r.at(f, side, u), r.get(f, side, u), d); }

	static void joints(Rig r, BiConsumer<Boolean, String> check) {
		Direction left = r.right.getOpposite();
		for (int i = 0; i < Joints.BLOCKS.size(); i++) {
			Block block = Joints.BLOCKS.get(i);
			Joints.Kind cable = block instanceof PoweredBlock ? Joints.Kind.CABLE : Joints.Kind.TUBE;
			int f = f(i), side = r(i), u = u(i);
			check.accept(r.get(f, side, u).isOf(block), "the connected rig has " + block + ", got " + r.get(f, side, u));
			for (Direction d : new Direction[]{left, Direction.UP, Direction.DOWN}) check.accept(joint(r, f, side, u, d) == cable, block + " has a socket for a " + cable.asString() + " " + d.asString() + ", got " + joint(r, f, side, u, d));
			check.accept(joint(r, f, side, u, r.forward) == Joints.Kind.TUBE && joint(r, f, side, u, r.forward.getOpposite()) == null, block + " has one for the tube behind it, and none in front");
			// gone with what was joined, and back with it; the block itself hears of neither, as one from an old world wouldn't
			BlockPos beside = r.at(f, side - 1, u);
			BlockState was = r.world.getBlockState(beside), self = r.get(f, side, u);
			r.world.setBlockState(beside, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			check.accept(joint(r, f, side, u, left) == null, block + " loses the socket with what was joined");
			r.world.setBlockState(beside, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			check.accept(joint(r, f, side, u, left) == null, "stone beside " + block + " isn't joined");
			r.world.setBlockState(beside, was, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			check.accept(joint(r, f, side, u, left) == cable && r.get(f, side, u) == self, "and has it again");
			for (Direction front : Direction.Type.HORIZONTAL) for (Direction d : Direction.values()) for (Joints.Kind kind : Joints.Kind.values()) if (Joints.has(block, kind, d)) {
				BlockState turned = self.contains(FacingPoweredBlock.FACING) ? self.with(FacingPoweredBlock.FACING, front) : self;
				Identifier id = Joints.model(turned, kind, d);
				check.accept(ModelChecks.class.getResource("/assets/" + id.getNamespace() + "/models/" + id.getPath() + ".json") != null, "there is a model " + id);
			}
		}
		int n = Joints.BLOCKS.size(), f = f(n), side = r(n), u = u(n);
		check.accept(joint(r, f, side, u, r.right) == Joints.Kind.CABLE && joint(r, f, side + 1, u, left) == Joints.Kind.CABLE, "a generator and a bank that touch are joined, on both");
		r.set(f, side, u, ModBlocks.ELECTRONUM_BATTERY_BANK);
		check.accept(joint(r, f, side, u, r.right) == null, "two banks aren't, as no power passes");
		r.set(f, side, u, ModBlocks.PERPETUAL_MOTION_GENERATOR_1);
		f = f(n + 1); side = r(n + 1); u = u(n + 1);
		check.accept(joint(r, f, side, u, r.right) == null && joint(r, f, side, u, left) == Joints.Kind.CABLE && joint(r, f, side + 1, u, r.right) == Joints.Kind.CABLE && joint(r, f, side + 1, u, Direction.UP) == Joints.Kind.CABLE,
			"spawner generators in one cage have sockets on the outside only");
		alone(r, f(n + 2), r(n + 2), u(n + 2), check);
	}

	/** The reconstitution table is for hands: nothing joins it, or ends at it. */
	private static void alone(Rig r, int f, int side, int u, BiConsumer<Boolean, String> check) {
		Direction front = r.forward.getOpposite(), left = r.right.getOpposite();
		check.accept(r.get(f, side, u).isOf(ModBlocks.RECONSTITUTION_TABLE), "the connected rig has a reconstitution table");
		for (Direction d : Direction.values()) check.accept(joint(r, f, side, u, d) == null, "a reconstitution table has no socket " + d.asString());
		check.accept(r.get(f + 1, side, u).get(TubeBlock.ENDS.get(front)) == TubeEnd.NONE && r.get(f, side, u + 1).get(TubeBlock.ENDS.get(Direction.DOWN)) == TubeEnd.NONE, "tubes don't join a reconstitution table");
		check.accept(!r.get(f, side - 1, u).get(ConnectingBlock.FACING_PROPERTIES.get(r.right)), "nor does electronum wire");
		for (Property<?> p : r.get(f, side + 1, u).getProperties()) if (p.getName().equals(left.asString())) check.accept(r.get(f, side + 1, u).get(p).toString().equals("none"), "nor does copper dust");
		// tubes put there before that was so let go when anything beside them changes, whichever way they went
		for (TubeEnd was : new TubeEnd[]{TubeEnd.INSERT, TubeEnd.EXTRACT}) {
			r.world.setBlockState(r.at(f + 1, side, u), r.get(f + 1, side, u).with(TubeBlock.ENDS.get(front), was), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			check.accept(joint(r, f, side, u, r.forward) == null, "an old tube's end shows no socket either");
			r.set(f + 1, side, u + 1, was == TubeEnd.INSERT ? Blocks.STONE : Blocks.AIR);
			check.accept(r.get(f + 1, side, u).get(TubeBlock.ENDS.get(front)) == TubeEnd.NONE, "a tube from an old world lets go of the table, was " + was);
		}
	}

	private ModelChecks() {}
}
