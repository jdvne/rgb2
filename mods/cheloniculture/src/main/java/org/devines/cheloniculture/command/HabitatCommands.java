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
			.then(CommandManager.literal("glass").then(CommandManager.argument("color", StringArgumentType.word())
				.suggests((c, b) -> net.minecraft.command.CommandSource.suggestMatching(
					java.util.Arrays.stream(net.minecraft.util.DyeColor.values()).map(net.minecraft.util.DyeColor::getName), b))
				.executes(c -> glass(c, StringArgumentType.getString(c, "color")))));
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

	/** Every baby turtle within 8 blocks grows up now (drops come from where it stands). */
	private static int growUp(CommandContext<ServerCommandSource> c) {
		ServerWorld world = c.getSource().getWorld();
		int n = 0;
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(BlockPos.ofFloored(c.getSource().getPosition())).expand(8), TurtleEntity::isBaby)) {
			t.setBreedingAge(0);
			n++;
		}
		int grown = n;
		c.getSource().sendFeedback(() -> Text.literal(grown + " baby turtle(s) grew up"), false);
		return grown;
	}

	/** A 3x3 stained glass roof 3 blocks above you, with three rainbow babies under it. */
	private static int glass(CommandContext<ServerCommandSource> c, String color) {
		ServerWorld world = c.getSource().getWorld();
		BlockPos at = BlockPos.ofFloored(c.getSource().getPosition());
		Block glass = Registries.BLOCK.get(Identifier.ofVanilla(color + "_stained_glass"));
		for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) world.setBlockState(at.add(x, 3, z), glass.getDefaultState());
		for (int i = 0; i < 3; i++) {
			TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, net.minecraft.util.math.Vec3d.ofBottomCenter(at.add(i - 1, 0, 1)), TurtleTypes.RAINBOW, true, false);
			if (t != null) { t.setPersistent(); t.setAiDisabled(true); }
		}
		c.getSource().sendFeedback(() -> Text.literal("Three rainbow babies under " + color + " glass"), false);
		return 1;
	}

	private HabitatCommands() {}
}
