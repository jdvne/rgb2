package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.ChamberLayout;
import org.devines.paratech.world.SealedChamber;

import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashSet;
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
		overheating(rig.apply("glyphs_e", 0), player, check);
		layout(check);
		chamber(rig.apply("sealed_chamber", 0), player, check);
		natural(world, check);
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
			check.accept(left >= 3, "at most one at a time");
			if (left == 3) cleared++;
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
