package org.devines.paratech.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Blocks;
import net.minecraft.command.CommandSource;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.paratech.ModComponents;
import org.devines.paratech.data.DataToolLook;
import org.devines.paratech.bridge.LinkingToolItem;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.GuideItem;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.Mekhanite;
import org.devines.paratech.world.DroneScrapFeature;
import org.devines.paratech.world.Drones;
import org.devines.paratech.world.LargeDroneFeature;

import java.util.List;

/** /paratech (op only): test setups, fast-forward, finders, a kit, and the checks that {@code ./dev smoke} and {@code ./dev worldgen} run. */
public final class ParatechCommand {
	private static final List<String> FINDS = List.of("large_drone", "small_drone", "scrap", "staircase", "obelisk", "quiet_library", "glyph", "class_e_glyph", "micro_factory", "sealed_chamber", "fastfoot");

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal(Paratech.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("rig").then(CommandManager.argument("name", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(Rigs.NAMES, b))
				.executes(c -> rig(c, StringArgumentType.getString(c, "name")))))
			.then(CommandManager.literal("ff").then(CommandManager.argument("seconds", IntegerArgumentType.integer(1, 3600))
				.executes(c -> {
					int seconds = IntegerArgumentType.getInteger(c, "seconds");
					int n = Rig.fastForward(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()), 24, seconds * 20);
					say(c.getSource(), "command.paratech.ff", n, seconds);
					return n;
				})))
			.then(CommandManager.literal("energy").then(CommandManager.argument("rf", IntegerArgumentType.integer(0, Rf.BANK_2_MAX))
				.executes(c -> energy(c.getSource(), IntegerArgumentType.getInteger(c, "rf")))))
			.then(CommandManager.literal("data").executes(c -> { give(c.getSource().getPlayerOrThrow(), List.of(ModItems.tool(AnomalyData.values()))); return 1; })
				.then(CommandManager.literal("stages").executes(ParatechCommand::stages)))
			.then(CommandManager.literal("read").executes(c -> {
				GuideItem.HURRIED.add(c.getSource().getPlayerOrThrow().getUuid());
				say(c.getSource(), "command.paratech.read");
				return 1;
			}))
			.then(CommandManager.literal("kit").executes(ParatechCommand::kit))
			.then(CommandManager.literal("find").then(CommandManager.argument("what", StringArgumentType.word()).suggests((c, b) -> CommandSource.suggestMatching(FINDS, b))
				.executes(c -> find(c, StringArgumentType.getString(c, "what")))))
			.then(CommandManager.literal("mekhanite").executes(c -> { // whoever asks is told, and nobody else
				Mekhanite mekhanite = Mekhanite.of(c.getSource().getServer());
				say(c.getSource(), "command.paratech.mekhanite", mekhanite.answer(c.getSource().getServer()).getName(), mekhanite.made());
				return 1;
			}))
			.then(MemeticCommands.hazard()).then(MemeticCommands.worms()).then(MemeticCommands.glyphs())
			.then(BeingCommands.being()).then(FastfootCommands.fastfoot()).then(StairWalker.command()).then(BlastCommands.blast()).then(BlastCommands.residue())
			.then(CommandManager.literal("selftest").executes(c -> {
				try { return Selftest.run(c.getSource()); }
				catch (Throwable e) { Paratech.LOGGER.error("PARATECH_SELFTEST FAIL: threw", e); throw e; }
			}))
			.then(CommandManager.literal("worldgen").executes(c -> {
				try { return WorldgenChecks.run(c.getSource()); }
				catch (Throwable e) { Paratech.LOGGER.error("PARATECH_WORLDGEN FAIL: threw", e); throw e; }
			})));
	}

	private static void say(ServerCommandSource src, String key, Object... args) { src.sendFeedback(() -> Text.translatable(key, args), false); }
	private static void give(ServerPlayerEntity player, List<ItemStack> stacks) { for (ItemStack s : stacks) player.getInventory().offerOrDrop(s.copy()); }

	private static int rig(CommandContext<ServerCommandSource> c, String name) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		if (!Rigs.NAMES.contains(name)) { c.getSource().sendError(Text.literal("Rigs: " + String.join(", ", Rigs.NAMES))); return 0; }
		give(player, Rigs.build(new Rig(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing()), name));
		say(c.getSource(), "command.paratech.rig." + name);
		return 1;
	}

	private static int energy(ServerCommandSource src, int rf) {
		int n = 0;
		BlockPos at = BlockPos.ofFloored(src.getPosition());
		for (BlockPos p : BlockPos.iterate(at.add(-8, -4, -8), at.add(8, 4, 8)))
			if (src.getWorld().getBlockEntity(p) instanceof MachineBlockEntity m && m.role() != MachineBlockEntity.Role.NONE) { m.setEnergy(rf); n++; }
		say(src, "command.paratech.energy", n, rf);
		return n;
	}

	/** A data tool at each stage of its look, and the Linking Tool with and without a bridge chosen. */
	private static int stages(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		List<ItemStack> tools = new java.util.ArrayList<>();
		for (int stage = 0; stage <= DataToolLook.STAGES; stage++) tools.add(ModItems.tool(DataToolLook.example(stage).toArray(AnomalyData[]::new)));
		ItemStack pending = new ItemStack(ModItems.LINKING_TOOL);
		pending.set(ModComponents.LINK, new LinkingToolItem.First(net.minecraft.util.math.GlobalPos.create(player.getWorld().getRegistryKey(), player.getBlockPos()), BridgeKind.ITEM));
		tools.add(new ItemStack(ModItems.LINKING_TOOL));
		tools.add(pending);
		give(player, tools);
		return 1;
	}

	private static int kit(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		give(c.getSource().getPlayerOrThrow(), List.of(Rigs.stack(ModBlocks.ALLOY_FURNACE, 1), Rigs.stack(ModBlocks.RECONSTITUTION_TABLE, 1), Rigs.stack(ModItems.ANOMALOUS_DATA_TOOL, 1),
			Rigs.stack(ModBlocks.CRAFTING_MACHINE, 1), Rigs.stack(ModBlocks.RECONSTITUTION_MACHINE, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_1, 4), Rigs.stack(ModBlocks.SPAWNER_GENERATOR, 16),
			Rigs.stack(ModBlocks.ELECTRONUM_BATTERY_BANK, 2), Rigs.stack(ModBlocks.ELECTRONUM_BATTERY_BANK_2, 1), Rigs.stack(ModBlocks.SLOT_CONTAINER, 4), Rigs.stack(ModBlocks.CATALOG_CONTAINER, 1), Rigs.stack(ModBlocks.BARREL_CONTAINER, 2),
			Rigs.stack(ModBlocks.ITEM_TUBE, 64), Rigs.stack(ModItems.TUBE_FILTER, 8), Rigs.stack(Items.LAVA_BUCKET, 1), Rigs.stack(ModItems.SCRANTONUM_INGOT, 16),
			Rigs.stack(ModBlocks.ALLOY_MACHINE, 1), Rigs.stack(ModBlocks.BREAKING_MACHINE, 1),
			Rigs.stack(ModItems.GUIDE_TO_HIDE_TANNING, 1), Rigs.stack(ModBlocks.HANDIWORK_MACHINE, 1), Rigs.stack(ModBlocks.FURNACE_MACHINE, 1), Rigs.stack(ModBlocks.PLACING_MACHINE, 1),
			Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_2, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_3, 1),
			Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_4, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_5, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_6, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_7, 1), Rigs.stack(ModBlocks.PERPETUAL_MOTION_GENERATOR_8, 1), Rigs.stack(ModBlocks.DAMAGE_MACHINE, 1), Rigs.stack(ModBlocks.PROCESSING_EXPERIMENT_2, 1), Rigs.stack(ModBlocks.HYPER_COMPRESSION_MACHINE, 1), Rigs.stack(ModBlocks.MATERIAL_ENCODING_MACHINE, 1), Rigs.stack(ModBlocks.PROCESSING_EXPERIMENT, 1), Rigs.stack(ModBlocks.DRUG_MACHINE, 1), Rigs.stack(ModBlocks.GLYPH_EXPERIMENT, 1), Rigs.stack(ModBlocks.THAUMATURGY_EXPERIMENT, 1), Rigs.stack(ModBlocks.CREATIVE_GENERATOR, 1), Rigs.stack(ModBlocks.ELECTRONUM_WIRE, 64),
			Rigs.stack(ModBlocks.ITEM_BRIDGE, 2), Rigs.stack(ModBlocks.POWER_BRIDGE, 2), Rigs.stack(ModItems.LINKING_TOOL, 1)));
		return 1;
	}

	// ---- finders --------------------------------------------------------------------------------------------------

	private static int find(CommandContext<ServerCommandSource> c, String what) throws CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		ServerWorld world = c.getSource().getWorld();
		BlockPos stand = switch (what) {
			case "large_drone" -> LargeDroneFeature.find(world, player.getBlockPos(), 100);
			case "staircase" -> structure(world, player.getBlockPos(), "paraspatial_staircase", 14, 100);
			case "obelisk" -> structure(world, player.getBlockPos(), "basalt_obelisk", 40, OBELISK_CELLS);
			case "quiet_library" -> structure(world, player.getBlockPos(), "quiet_library", 14, LIBRARY_CELLS);
			case "micro_factory" -> MemeticCommands.microFactory(world, player.getBlockPos());
			case "fastfoot" -> FastfootCommands.find(world, player.getBlockPos());
			case "sealed_chamber" -> MemeticCommands.chamber(world, player.getBlockPos());
			case "glyph" -> MemeticCommands.glyph(world, player, h -> true);
			case "class_e_glyph" -> MemeticCommands.glyph(world, player, h -> !h.low());
			case "small_drone", "scrap" -> buried(world, player, what.equals("scrap"));
			default -> null;
		};
		if (stand == null) { say(c.getSource(), "command.paratech.find.none"); return 0; }
		player.requestTeleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
		say(c.getSource(), "command.paratech.find", stand.getX(), stand.getY(), stand.getZ());
		return 1;
	}

	/** The same for a Quiet Library: 1,200 chunks each way. */
	static final int LIBRARY_CELLS = 60;

	/** How many of its (very wide) placement cells out to look for an obelisk: far enough to find one, few enough not to hold the server up where there are no forests. */
	static final int OBELISK_CELLS = 12;

	/** Beside the nearest structure, on the surface; {@code cells} is the search radius in the structure's own placement spacing. */
	private static BlockPos structure(ServerWorld world, BlockPos from, String name, int away, int cells) {
		BlockPos hit = locate(world, from, name, cells);
		if (hit == null) return null;
		BlockPos at = hit.add(8 + away, 0, 8);
		world.getChunk(at);
		return world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, at);
	}

	static BlockPos locate(ServerWorld world, BlockPos from, String name, int cells) {
		var entry = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).getOptional(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id(name)));
		if (entry.isEmpty()) return null;
		var hit = world.getChunkManager().getChunkGenerator().locateStructure(world, RegistryEntryList.of(entry.get()), from, cells, false);
		return hit == null ? null : hit.getFirst();
	}

	/** The nearest buried drone block, with a little air pocket to stand in; tries fresh terrain further on when there is none here. */
	private static BlockPos buried(ServerWorld world, ServerPlayerEntity player, boolean scrap) {
		Direction facing = player.getHorizontalFacing();
		for (int hop = 0; hop <= 3; hop++) {
			ChunkPos home = new ChunkPos(player.getChunkPos().x + facing.getOffsetX() * 128 * hop, player.getChunkPos().z + facing.getOffsetZ() * 128 * hop);
			for (int ring = 0; ring <= 4; ring++) for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
				if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
				BlockPos found = droneIn(world.getChunk(home.x + x, home.z + z), scrap);
				if (found == null) continue;
				BlockPos stand = found.offset(facing.getOpposite(), scrap ? 1 : 3);
				for (BlockPos p : new BlockPos[]{stand, stand.up()}) if (!Drones.isDrone(world.getBlockState(p))) world.setBlockState(p, Blocks.AIR.getDefaultState());
				return stand;
			}
		}
		return null;
	}

	static BlockPos droneIn(WorldChunk chunk, boolean scrap) {
		int bottom = chunk.getBottomY(), y0 = scrap ? bottom : bottom + DroneScrapFeature.LAYERS + 1, y1 = scrap ? bottom + DroneScrapFeature.LAYERS : 60;
		for (int y = y0; y <= y1; y++) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			BlockPos p = chunk.getPos().getBlockPos(x, y, z);
			if (Drones.isDrone(chunk.getBlockState(p))) return p;
		}
		return null;
	}

	private ParatechCommand() {}
}
