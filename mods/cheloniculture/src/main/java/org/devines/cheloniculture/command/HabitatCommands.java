package org.devines.cheloniculture.command;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.block.Block;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.ModComponents;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.climate.Conditions;
import org.devines.cheloniculture.climate.Habitat;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.Set;

/** Playtest helpers for habitats: {@code /cheloniculture habitat biome|growup|glass}. */
final class HabitatCommands {
	static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("habitat")
			.then(CommandManager.literal("biome").then(CommandManager.argument("biome", StringArgumentType.word())
				.suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(
					c.getSource().getRegistryManager().getOrThrow(RegistryKeys.BIOME).getIds().stream().map(Identifier::getPath), b))
				.executes(c -> biome(c, StringArgumentType.getString(c, "biome")))))
			.then(CommandManager.literal("growup").executes(HabitatCommands::growUp))
			.then(CommandManager.literal("nursery").then(CommandManager.argument("biome", StringArgumentType.word())
				.suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(
					c.getSource().getRegistryManager().getOrThrow(RegistryKeys.BIOME).getIds().stream().map(Identifier::getPath), b))
				.executes(c -> nursery(c, StringArgumentType.getString(c, "biome")))))
			.then(CommandManager.literal("glass").then(CommandManager.argument("color", StringArgumentType.word())
				.suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(
					java.util.Arrays.stream(net.minecraft.util.DyeColor.values()).map(net.minecraft.util.DyeColor::getName), b))
				.executes(c -> glass(c, StringArgumentType.getString(c, "color"), "rainbow"))
				.then(CommandManager.argument("type", StringArgumentType.word())
					.suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(TurtleTypes.all().stream().map(t -> t.id()), b))
					.executes(c -> glass(c, StringArgumentType.getString(c, "color"), StringArgumentType.getString(c, "type"))))));
	}

	/** Teleport to the nearest such biome (in the Nether for Nether biomes), standing on the ground, with night vision. */
	private static int biome(CommandContext<ServerCommandSource> c, String name) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
		Identifier id = Identifier.ofVanilla(name);
		var entry = c.getSource().getRegistryManager().getOrThrow(RegistryKeys.BIOME).getEntry(id).orElse(null);
		if (entry == null) { c.getSource().sendError(Text.literal("No biome " + id)); return 0; }
		boolean nether = entry.isIn(BiomeTags.IS_NETHER), end = entry.isIn(BiomeTags.IS_END);
		ServerWorld world = c.getSource().getServer().getWorld(nether ? World.NETHER : end ? World.END : World.OVERWORLD);
		BlockPos from = world == player.getServerWorld() ? player.getBlockPos() : BlockPos.ORIGIN.up(64);
		var found = world.locateBiome(b -> b.matchesId(id), from, 6400, 32, 64);
		if (found == null) { c.getSource().sendError(Text.literal("No " + name + " within 6400 blocks")); return 0; }
		BlockPos p = found.getFirst();
		int y;
		if (nether) {
			y = 64;
			for (int i = 32; i < 118; i++) {
				BlockPos q = new BlockPos(p.getX(), i, p.getZ());
				if (world.getBlockState(q.down()).isSolid() && world.getBlockState(q).isAir() && world.getBlockState(q.up()).isAir()) { y = i; break; }
			}
		} else {
			world.getChunk(p);
			y = world.getTopY(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
		}
		player.teleport(world, p.getX() + 0.5, y, p.getZ() + 0.5, Set.of(), player.getYaw(), player.getPitch(), true);
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 20 * 600, 0, false, false));
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.FIRE_RESISTANCE, 20 * 600, 0, false, false));
		c.getSource().sendFeedback(() -> Text.literal("Teleported to " + name), false);
		return 1;
	}

	/**
	 * Every baby turtle within 8 blocks grows up now, and chat says what each dropped and why: the light over it (stained glass)
	 * and the biome's climate.
	 */
	private static int growUp(CommandContext<ServerCommandSource> c) {
		ServerWorld world = c.getSource().getWorld();
		int n = 0;
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(BlockPos.ofFloored(c.getSource().getPosition())).expand(8), TurtleEntity::isBaby)) {
			var g = org.devines.cheloniculture.TurtleHooks.genomeOf(t);
			Conditions here = Conditions.at(world, t.getBlockPos());
			Box near = t.getBoundingBox().expand(1.5);
			Set<ItemEntity> before = new java.util.HashSet<>(world.getEntitiesByClass(ItemEntity.class, near, e -> true));
			t.setBreedingAge(0);
			java.util.Map<String, Integer> drops = new java.util.LinkedHashMap<>();
			for (ItemEntity e : world.getEntitiesByClass(ItemEntity.class, near, e -> !before.contains(e)))
				drops.merge(e.getStack().getName().getString(), e.getStack().getCount(), Integer::sum);
			String type = g == null ? "turtle" : Text.translatable(g.turtleType().langKey()).getString();
			String light = here.light() == null ? "plain light" : here.light().getName() + " light";
			String climate = Text.translatable(here.family().langKey()).getString() + (g == null ? "" : " x" + Habitat.factor(g.turtleType(), here.family()));
			String what = drops.isEmpty() ? "nothing" : String.join(", ", drops.entrySet().stream().map(e -> e.getValue() + " " + e.getKey()).toList());
			c.getSource().sendFeedback(() -> Text.literal(type + " (" + light + ", " + climate + "): " + what), false);
			n++;
		}
		int grown = n;
		if (grown == 0) c.getSource().sendFeedback(() -> Text.literal("No baby turtles within 8 blocks"), false);
		return grown;
	}

	/** A climate nursery 3 blocks east with that biome's sample, seagrass, and an ice and a gold baby to compare. */
	private static int nursery(CommandContext<ServerCommandSource> c, String biome) {
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = BlockPos.ofFloored(c.getSource().getPosition()).east(3);
		ChelonicultureCommand.buildNursery(world, at);
		if (!(world.getBlockEntity(at) instanceof NurseryBlockEntity n)) { c.getSource().sendError(Text.literal("Could not build a nursery here")); return 0; }
		n.upgrade();
		ItemStack sample = new ItemStack(ModItems.BIOME_SAMPLE);
		sample.set(ModComponents.BIOME, Identifier.ofVanilla(biome));
		n.setStack(NurseryBlockEntity.SLOT_BIOME, sample);
		n.setStack(NurseryBlockEntity.SLOT_FOOD, new ItemStack(Items.SEAGRASS, 32));
		n.syncLook();
		for (var t : java.util.List.of(TurtleTypes.ICE, TurtleTypes.GOLD))
			n.receive(Cargo.of(StoredTurtle.of(org.devines.cheloniculture.genetics.Genetics.wild(t, world.getRandom()).withBred(true), true)));
		c.getSource().sendFeedback(() -> Text.literal("Climate nursery (" + biome + ") 3 blocks east with an ice and a gold baby"), false);
		return 1;
	}

	/** A 3x3 stained glass roof 3 blocks above you, with three babies of the type (rainbow, wool, terracotta...) under it. */
	private static int glass(CommandContext<ServerCommandSource> c, String color, String typeId) {
		if (!TurtleTypes.exists(typeId)) { c.getSource().sendError(Text.literal("Unknown type: " + typeId)); return 0; }
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = BlockPos.ofFloored(c.getSource().getPosition());
		Block glass = Registries.BLOCK.get(Identifier.ofVanilla(color + "_stained_glass"));
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world.setBlockState(at.add(x, 3, z), glass.getDefaultState());
		for (int i = 0; i < 3; i++) {
			TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(at.add(i - 1, 0, 1)), TurtleTypes.byId(typeId), true, false);
			if (t != null) { t.setPersistent(); t.setAiDisabled(true); }
		}
		c.getSource().sendFeedback(() -> Text.literal("Three " + typeId + " babies under " + color + " glass"), false);
		return 1;
	}

	private HabitatCommands() {}
}
