package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.conversion.EntityConversionContext;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.biome.BiomeKeys;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.memetic.MobGlyphs;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.ChamberLayout;
import org.devines.paratech.world.SealedChamber;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for class E cognitohazards and the sealed chamber. */
final class ClassESelftest {
	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		FakePlayer player = new MemeticSelftest.Patient(world);
		player.getAbilities().invulnerable = false;
		hazards(world, player, check);
		float rain = world.getRainGradient(1);
		try {
			world.setRainGradient(0);
			Rig glyphs = rig.apply("glyphs_e", 0);
			overheating(glyphs, player, check);
			Rig lanes = rig.apply("glyphs_mobs", 0);
			mobs(lanes, glyphs, check);
			weather(lanes, player, check);
			cost(world);
		} finally { world.setRainGradient(rain); }
		layout(check);
		chamber(rig.apply("sealed_chamber", 0), player, check);
		natural(world, check);
		ChamberChecks.run(world, player.getBlockPos(), check);
	}

	private static void hazards(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		double speed = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), jump = player.getAttributeValue(EntityAttributes.JUMP_STRENGTH);
		Cognitohazards.give(player, Cognitohazard.SPEED_INCREASE);
		check.accept(Math.abs(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / speed - 1.2) < 1e-6, "Speed Increase is as Speed I");
		Cognitohazards.give(player, Cognitohazard.GROUNDED);
		check.accept(jump > 0 && player.getAttributeValue(EntityAttributes.JUMP_STRENGTH) == 0, "Grounded takes the jump away");
		check.accept(!Cognitohazards.noSideways(player), "without Tunneled, sideways works");
		Cognitohazards.give(player, Cognitohazard.TUNNELED);
		check.accept(Cognitohazards.noSideways(player) && !Cognitohazards.noBackwards(player), "with it, it doesn't; backwards still does");
		player.getAbilities().flying = true;
		check.accept(!Cognitohazards.noSideways(player), "but flying sideways does");
		player.getAbilities().flying = false;
		Cognitohazards.give(player, Cognitohazard.HUNGER);
		Cognitohazards.lay(player);
		check.accept(Cognitohazards.of(player).equals(Set.of(Cognitohazard.SPEED_INCREASE, Cognitohazard.GROUNDED, Cognitohazard.TUNNELED)), "a bed clears class F ones and no class E one, left " + Cognitohazards.of(player));
		check.accept(Cognitohazards.clearUpTo(player, 'E') == 3 && player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) == speed && player.getAttributeValue(EntityAttributes.JUMP_STRENGTH) == jump, "cleared, all is as before");

		// essence: a fifth of them clear a class E one, and never two at once
		int cleared = 0, n = 2_000;
		for (int i = 0; i < n; i++) {
			for (Cognitohazard h : Cognitohazard.values()) if (h.hazardClass == 'E') Cognitohazards.give(player, h);
			player.setHealth(player.getMaxHealth());
			player.timeUntilRegen = 0;
			ModItems.AMNESIA_WORM_ESSENCE.finishUsing(new ItemStack(ModItems.AMNESIA_WORM_ESSENCE), world, player);
			int left = Cognitohazards.of(player).size();
			check.accept(left >= 4, "at most one at a time");
			if (left == 4) cleared++;
		}
		player.setHealth(player.getMaxHealth());
		check.accept(Math.abs(cleared / (double) n - 0.2) < 0.04, "essence clears a class E one a fifth of the time, got " + cleared + " of " + n);
		Cognitohazards.clearUpTo(player, 'E');
	}

	private static void overheating(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		var glyphs = ModBlocks.glyphs('E');
		check.accept(glyphs.size() == 4, "four class E glyphs");
		for (int i = 0; i < 4; i++) {
			BlockState glyph = r.get(6, Rigs.GLYPH_SPOTS[i], 1);
			check.accept(glyph.isOf(glyphs.get(i)) && AnomalyData.of(glyph) == AnomalyData.MEMETICS_2 && glyph.getHardness(world, r.at(6, 0, 1)) < 0, "a class E glyph gives T2 Memetics: " + glyph);
		}
		check.accept(AnomalyData.MEMETICS_2.covers(AnomalyData.MEMETICS_1) && !AnomalyData.MEMETICS_1.covers(AnomalyData.MEMETICS_2), "T2 Memetics does for T1");
		BiFunction<BlockPos, Boolean, Float> hurt = (at, hot) -> {
			player.refreshPositionAndAngles(at, 0, 0);
			if (hot) Cognitohazards.give(player, Cognitohazard.OVERHEATING); else Cognitohazards.clear(player, Cognitohazard.OVERHEATING);
			player.setHealth(20);
			player.timeUntilRegen = 0;
			Cognitohazards.overheat(world, player);
			return 20 - player.getHealth();
		};
		check.accept(hurt.apply(r.at(2, 0, 0), true) == Tuning.HAZARD_HEAT && hurt.apply(r.at(2, 0, 0), false) == 0, "Overheating hurts, and only whoever has it");
		check.accept(hurt.apply(r.at(2, -7, -1), true) == 0, "not in water");
		check.accept(hurt.apply(r.at(3, -7, 0), true) == 0, "nor in powder snow");
		check.accept(hurt.apply(r.at(4, -7, 0), true) == 0, "nor in a cauldron of water");
		r.set(4, -7, 0, Blocks.CAULDRON);
		check.accept(hurt.apply(r.at(4, -7, 0), true) > 0, "an empty cauldron is no help");
		for (boolean hot : new boolean[]{true, false}) {
			hurt.apply(r.at(2, 0, 0), hot);
			player.setHealth(20);
			player.timeUntilRegen = 0;
			player.damage(world, world.getDamageSources().create(DamageTypes.FREEZE), 1);
			check.accept(player.getHealth() == (hot ? 20 : 19), "powder snow freezes only those who don't overheat, got " + player.getHealth());
		}
		player.setHealth(20);
	}

	private static MobEntity mob(ServerWorld world, EntityType<? extends MobEntity> type, BlockPos at, Direction to) {
		MobEntity mob = type.create(world, SpawnReason.COMMAND);
		mob.refreshPositionAndAngles(at, to.getPositiveHorizontalDegrees(), 0);
		mob.setHeadYaw(mob.getYaw());
		return mob;
	}

	/** One tick of a mob's own, in which it both looks and heats up, or neither. */
	private static void tick(ServerWorld world, MobEntity mob, boolean due) {
		int all = Tuning.HAZARD_HEAT_INTERVAL * Tuning.GLYPH_INTERVAL_MOBS;
		mob.setId((int) (all - world.getTime() % all) + (due ? 0 : 1));
		mob.timeUntilRegen = 0;
		mob.baseTick();
	}

	private static void mobs(Rig r, Rig wall, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		MobGlyphs.forget(world); // they were hung this very tick
		for (Cognitohazard h : Cognitohazard.values()) check.accept(h.mobs == (h == Cognitohazard.OVERHEATING || h == Cognitohazard.SPEED_INCREASE), "just the two for mobs, " + h);
		LivingEntity stand = EntityType.ARMOR_STAND.create(world, SpawnReason.COMMAND);
		check.accept(!Cognitohazards.give(stand, Cognitohazard.OVERHEATING), "none for armor stands");

		MobEntity golem = mob(world, EntityType.IRON_GOLEM, r.at(4, Rigs.MOB_LANES[0], 0), r.forward);
		tick(world, golem, false);
		check.accept(Cognitohazards.of(golem).isEmpty(), "a mob doesn't look every tick");
		tick(world, golem, true);
		check.accept(Cognitohazards.of(golem).equals(Set.of(Cognitohazard.OVERHEATING)) && golem.getHealth() == golem.getMaxHealth(), "a mob gets Overheating from its glyph, got " + Cognitohazards.of(golem));
		tick(world, golem, false);
		check.accept(golem.getHealth() == golem.getMaxHealth(), "it takes its time");
		tick(world, golem, true);
		check.accept(golem.getMaxHealth() - golem.getHealth() == Tuning.HAZARD_HEAT, "and hurts it, " + golem.getHealth());
		MobEntity away = mob(world, EntityType.IRON_GOLEM, r.at(4, Rigs.MOB_LANES[0], 0), r.forward.getOpposite());
		tick(world, away, true);
		check.accept(Cognitohazards.of(away).isEmpty(), "not one that looks away");

		MobEntity fast = mob(world, EntityType.IRON_GOLEM, r.at(4, Rigs.MOB_LANES[3], 0), r.forward);
		double speed = fast.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		tick(world, fast, true);
		check.accept(Cognitohazards.has(fast, Cognitohazard.SPEED_INCREASE) && Math.abs(fast.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / speed - 1.2) < 1e-6, "Speed Increase makes a mob faster");
		Cognitohazards.give(fast, Cognitohazard.OVERHEATING);
		MobEntity loaded = EntityType.IRON_GOLEM.create(world, SpawnReason.LOAD);
		loaded.readNbt(fast.writeNbt(new NbtCompound()));
		check.accept(Cognitohazards.of(loaded).equals(Cognitohazards.of(fast)) && Cognitohazards.of(loaded).size() == 2 && Math.abs(loaded.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / speed - 1.2) < 1e-6, "mobs keep them through saving, " + Cognitohazards.of(loaded));
		check.accept(Cognitohazards.clearUpTo(loaded, 'E') == 2 && loaded.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) == speed, "and can be cleared of them");
		MobEntity husk = mob(world, EntityType.HUSK, r.at(4, Rigs.MOB_LANES[0], 0), r.forward);
		Cognitohazards.give(husk, Cognitohazard.OVERHEATING);
		MobEntity zombie = husk.convertTo(EntityType.ZOMBIE, EntityConversionContext.create(husk, false, false), z -> {});
		check.accept(zombie != null && Cognitohazards.has(zombie, Cognitohazard.OVERHEATING), "a husk that turns into a zombie keeps its own");
		if (zombie != null) zombie.discard();

		// blinded: the effect keeps out all glyphs, for mobs as for players
		MobEntity blind = mob(world, EntityType.IRON_GOLEM, r.at(4, Rigs.MOB_LANES[2], 0), r.forward);
		blind.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100));
		tick(world, blind, true);
		check.accept(Cognitohazards.of(blind).isEmpty(), "Blindness keeps a mob from it");
		blind.removeStatusEffect(StatusEffects.BLINDNESS);
		tick(world, blind, true);
		check.accept(Cognitohazards.has(blind, Cognitohazard.OVERHEATING), "but no longer than it lasts");

		MobEntity warden = mob(world, EntityType.WARDEN, r.at(4, Rigs.MOB_LANES[0], 0), r.forward);
		tick(world, warden, true);
		check.accept(Cognitohazards.of(warden).isEmpty(), "a warden has no eyes");
		MobEntity blaze = mob(world, EntityType.BLAZE, r.at(4, Rigs.MOB_LANES[0], 0), r.forward);
		tick(world, blaze, true);
		tick(world, blaze, true);
		check.accept(Cognitohazards.has(blaze, Cognitohazard.OVERHEATING) && blaze.getHealth() == blaze.getMaxHealth(), "a blaze doesn't mind the heat");

		// the wall with all four class E ones: only two do anything to a mob
		Set<Cognitohazard> got = new HashSet<>();
		for (int spot : Rigs.GLYPH_SPOTS) {
			MobEntity one = mob(world, EntityType.IRON_GOLEM, wall.at(1, spot, 0), wall.forward);
			tick(world, one, true);
			got.addAll(Cognitohazards.of(one));
		}
		check.accept(got.equals(Set.of(Cognitohazard.OVERHEATING, Cognitohazard.SPEED_INCREASE)), "mobs get no other from a glyph, got " + got);
	}

	/** Rain and snow cool whoever they fall on. Every seed's spawn has its own biome, so the biomes are asked for by name. */
	private static void weather(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		var biomes = world.getRegistryManager().getOrThrow(RegistryKeys.BIOME);
		BlockPos open = r.at(4, Rigs.MOB_LANES[0], 0), roofed = r.at(4, Rigs.MOB_LANES[1], 0);
		for (var biome : List.of(BiomeKeys.SWAMP, BiomeKeys.SNOWY_PLAINS, BiomeKeys.DESERT)) {
			check.accept(Cognitohazards.falling(world, open, biomes.get(biome)) == (biome != BiomeKeys.DESERT), "rain or snow in " + biome.getValue());
			check.accept(!Cognitohazards.falling(world, roofed, biomes.get(biome)), "none under a roof in " + biome.getValue());
		}
		boolean here = Cognitohazards.falling(world, open, world.getBiome(open).value());
		for (LivingEntity entity : new LivingEntity[]{player, mob(world, EntityType.IRON_GOLEM, open, r.forward)}) for (boolean rain : new boolean[]{true, false}) {
			world.setRainGradient(rain ? 1 : 0);
			entity.refreshPositionAndAngles(open, 0, 0);
			check.accept(Cognitohazards.cooled(entity) == (rain && here), "weather that falls on it cools " + entity.getName().getString() + ", " + rain);
			entity.refreshPositionAndAngles(roofed, 0, 0);
			check.accept(!Cognitohazards.cooled(entity), "but not under a roof");
		}
		player.refreshPositionAndAngles(open, r.forward.getPositiveHorizontalDegrees(), 0);
		player.setHeadYaw(player.getYaw());
		check.accept(GlyphBlock.seenBy(world, player, h -> true).contains(Cognitohazard.OVERHEATING), "a player sees the glyph");
		player.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS, 100));
		check.accept(GlyphBlock.seenBy(world, player, h -> true).isEmpty(), "but not with the Blindness effect");
		player.removeStatusEffect(StatusEffects.BLINDNESS);
		Cognitohazards.give(player, Cognitohazard.BLINDNESS);
		check.accept(GlyphBlock.seenBy(world, player, h -> true).contains(Cognitohazard.OVERHEATING), "the cognitohazard only makes for shorter sight");
		Cognitohazards.clear(player, Cognitohazard.BLINDNESS);
	}

	/** What 500 mobs, spread over 13 by 13 chunks round spawn, cost: each looks once in a round. */
	private static void cost(ServerWorld world) {
		Random random = Random.create(39);
		List<MobEntity> mobs = new ArrayList<>();
		for (int i = 0; i < 500; i++) mobs.add(mob(world, EntityType.PIG, world.getSpawnPos().add(random.nextInt(208) - 104, 0, random.nextInt(208) - 104), Direction.SOUTH));
		long best = Long.MAX_VALUE;
		for (int i = 0; i < 20; i++) {
			MobGlyphs.forget(world);
			long start = System.nanoTime();
			for (MobEntity mob : mobs) GlyphBlock.seenBy(world, mob, h -> h.mobs);
			best = Math.min(best, System.nanoTime() - start);
		}
		Paratech.LOGGER.info("500 mobs looking for glyphs take {} us a round, {} us a tick", best / 1_000, best / 1_000 / Tuning.GLYPH_INTERVAL_MOBS);
	}

	/** The same for every seed: sealed, clean, and with all four glyphs. */
	private static void layout(BiConsumer<Boolean, String> check) {
		for (long seed = 0; seed < 200; seed++) {
			Map<BlockPos, BlockState> all = ChamberLayout.blocks(seed);
			check.accept(all.equals(ChamberLayout.blocks(seed)), "a seed always gives the same chamber");
			Map<Cognitohazard, Integer> kinds = new EnumMap<>(Cognitohazard.class);
			all.forEach((p, state) -> {
				if (!(state.getBlock() instanceof GlyphBlock glyph)) return;
				kinds.merge(glyph.hazard, 1, Integer::sum);
				check.accept(all.get(p.offset(state.get(GlyphBlock.FACING).getOpposite())).isOpaqueFullCube(), "each glyph has a wall behind it");
			});
			check.accept(kinds.size() == 4 && kinds.keySet().stream().allMatch(h -> h.hazardClass == 'E') && kinds.values().stream().mapToInt(i -> i).sum() == Tuning.CHAMBER_GLYPHS, "all four class E glyphs, and no others: " + kinds);
			// everything that isn't solid can be walked to from the finder's spot, and none of it is in the two outer layers
			Set<BlockPos> open = new HashSet<>();
			ArrayDeque<BlockPos> next = new ArrayDeque<>(Set.of(ChamberLayout.STAND));
			while (!next.isEmpty()) {
				BlockPos p = next.pop();
				BlockState state = all.get(p);
				if (state != null && state.isOpaqueFullCube() || !open.add(p)) continue;
				if (state == null) break;
				for (Direction d : Direction.values()) next.push(p.offset(d));
			}
			check.accept(open.stream().allMatch(p -> Math.abs(p.getX()) <= ChamberLayout.WIDE - 2 && Math.abs(p.getZ()) <= ChamberLayout.LONG - 2 && p.getY() >= 2 && p.getY() <= ChamberLayout.TOP - 2), "it is sealed, with walls two thick");
			check.accept(all.values().stream().filter(s -> !s.isOpaqueFullCube()).count() == open.size(), "and nothing in it is cut off");
			check.accept(all.get(ChamberLayout.STAND).isAir() && all.get(ChamberLayout.STAND.up()).isAir(), "with room to stand");
			check.accept(all.values().stream().noneMatch(s -> s.contains(Properties.WATERLOGGED) && s.get(Properties.WATERLOGGED)), "and dry");
		}
	}

	private static void chamber(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		BuiltPiece piece = SealedChamber.at(r.world, r.at(13, 0, 4));
		check.accept(piece != null, "the rig's chamber is known");
		if (piece == null) return;
		intact(r.world, piece, "the rig's chamber", check);
		BlockPos in = piece.toWorld(ChamberLayout.STAND);
		long now = r.world.getTime();
		player.refreshPositionAndAngles(r.at(0, 0, 0), 0, 0);
		check.accept(!SealedChamber.look(r.world, player, now) && !SealedChamber.warned(player), "no warning outside");
		player.refreshPositionAndAngles(in, 0, 0);
		check.accept(SealedChamber.look(r.world, player, now) && SealedChamber.warned(player), "a warning on the way in");
		check.accept(!SealedChamber.look(r.world, player, now + 5) && SealedChamber.look(r.world, player, now + 20) && !SealedChamber.look(r.world, player, now + 400), "which stays up a while, once");
		player.refreshPositionAndAngles(r.at(0, 0, 0), 0, 0);
		SealedChamber.look(r.world, player, now + 401);
		player.refreshPositionAndAngles(in, 0, 0);
		check.accept(SealedChamber.look(r.world, player, now + 402), "and again on coming back");
		player.refreshPositionAndAngles(r.at(0, 0, 0), 0, 0);
		SealedChamber.look(r.world, player, now + 403);
		SealedChamber.forget(r.world, piece);
	}

	private static void intact(ServerWorld world, BuiltPiece piece, String what, BiConsumer<Boolean, String> check) {
		int wrong = 0;
		String first = "";
		BlockBox box = piece.room();
		Set<Block> allowed = new HashSet<>();
		for (BlockState s : ChamberLayout.blocks(0).values()) allowed.add(s.getBlock());
		int glyphs = 0;
		for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) {
			BlockState state = world.getBlockState(p);
			if (state.getBlock() instanceof GlyphBlock) glyphs++;
			if (!allowed.contains(state.getBlock()) && wrong++ == 0) first = state + " at " + p.toShortString();
		}
		check.accept(wrong == 0 && glyphs == Tuning.CHAMBER_GLYPHS, what + " is whole and clean, " + wrong + " wrong blocks " + first + ", " + glyphs + " glyphs");
	}

	/** The nearest real one, made by the world generator, chunk by chunk. */
	private static void natural(ServerWorld world, BiConsumer<Boolean, String> check) {
		long start = System.nanoTime();
		BlockPos stand = MemeticCommands.chamber(world, world.getSpawnPos());
		check.accept(stand != null, "a sealed chamber can be found");
		if (stand == null) return;
		// all chunks round it, so that everything that could spoil it has had its turn
		for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) world.getChunk((stand.getX() >> 4) + x, (stand.getZ() >> 4) + z);
		BuiltPiece piece = SealedChamber.at(world, stand);
		check.accept(piece != null, "the world knows its bounds");
		if (piece == null) return;
		intact(world, piece, "the nearest chamber", check);
		ChamberChecks.generated(world, piece, check);
		// as the placement asks it: getBiome blurs the borders by a few blocks
		BlockPos o = piece.origin();
		String biome = world.getBiomeForNoiseGen(o.getX() >> 2, o.getY() >> 2, o.getZ() >> 2).getIdAsString();
		check.accept(biome.equals("minecraft:deep_dark"), "it is in the Deep Dark, got " + biome);
		BlockBox near = piece.room().expand(12);
		int sculk = 0;
		for (BlockPos p : BlockPos.iterate(near.getMinX(), near.getMinY(), near.getMinZ(), near.getMaxX(), near.getMaxY(), near.getMaxZ())) if (world.getBlockState(p).isOf(Blocks.SCULK)) sculk++;
		Paratech.LOGGER.info("nearest sealed chamber to spawn: {} blocks, at {}, {} sculk blocks round it ({} ms)", (int) Math.sqrt(stand.getSquaredDistance(world.getSpawnPos().withY(stand.getY()))), piece.origin().toShortString(), sculk, (System.nanoTime() - start) / 1_000_000);
	}

	private ClassESelftest() {}
}
