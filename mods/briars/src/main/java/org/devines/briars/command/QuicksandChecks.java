package org.devines.briars.command;

import com.mojang.authlib.GameProfile;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.vehicle.BoatEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.briars.Briars;
import org.devines.briars.ModBlocks;
import org.devines.briars.ModWorld;
import org.devines.briars.Quicksand;
import org.devines.briars.Thorns;
import org.devines.briars.world.QuicksandPoolFeature;

import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.IntPredicate;

/** The self-test's part for quicksand: what it does to a player, mobs and things, and where pools fit. */
public final class QuicksandChecks {
	private static final int R = 9, DOWN = 7;

	/** A player who moves like one on their own client does (the server never moves real ones). */
	private static final class Walker extends PlayerEntity {
		Walker(ServerWorld world, double x, double y, double z) {
			super(world, BlockPos.ofFloored(x, y, z), 0, new GameProfile(UUID.randomUUID(), "walker"));
			refreshPositionAndAngles(x, y, z, 0, 0);
		}
		@Override public boolean isMainPlayer() { return true; }
		@Override public boolean isSpectator() { return false; }
		@Override public boolean isCreative() { return false; }

		/** Ticks with this input (facing south) until {@code done} or {@code max}; returns how many ticks it took, or -1. */
		int walk(float forward, boolean jump, boolean sprint, int max, IntPredicate done) {
			for (int i = 1; i <= max; i++) {
				forwardSpeed = forward;
				setJumping(jump);
				setSprinting(sprint);
				age++;
				tick();
				if (done.test(i)) return i;
			}
			return -1;
		}
	}

	public static void run(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		boolean rule = world.getGameRules().getBoolean(Briars.QUICKSAND);
		try {
			world.getGameRules().get(Briars.QUICKSAND).set(true, world.getServer());
			player(world, origin, check);
			others(world, origin, check);
			block(world, origin, check);
			pools(world, origin, check);
		} finally {
			world.getGameRules().get(Briars.QUICKSAND).set(rule, world.getServer());
			for (Entity e : world.getOtherEntities(null, new Box(origin).expand(16), e -> !(e instanceof PlayerEntity))) e.discard();
			fill(world, origin, -DOWN - 1, 8, Blocks.AIR.getDefaultState());
		}
	}

	private static void player(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		ground(world, origin);
		QuicksandCommand.rig(world, origin.north(5), Direction.SOUTH); // the pool's middle is at origin
		double x = origin.getX() + 0.5, y = origin.getY(), z = origin.getZ() + 0.5;

		Walker still = new Walker(world, x, y, z);
		int calm = still.walk(0, false, false, 1500, i -> Quicksand.overHead(still));
		Walker jumper = new Walker(world, x, y, z);
		int panic = jumper.walk(0, true, false, 1500, i -> Quicksand.overHead(jumper));
		Briars.LOGGER.info("quicksand: eyes under after {} ticks keeping still, {} jumping", calm, panic);
		check.accept(calm > 600 && calm < 1000, "keeping still, quicksand takes your head after 30 to 50 s, took " + calm + " ticks");
		check.accept(panic > 80 && panic < 160, "struggling, after 4 to 8 s, took " + panic + " ticks");

		// left there, it kills, but not before the air is gone
		float health = still.getHealth();
		int hurt = still.walk(0, false, false, 400, i -> still.getHealth() < health);
		check.accept(hurt > 80 && hurt < 200, "under quicksand your air lasts 4 to 10 s, lasted " + hurt + " ticks");
		check.accept(still.getRecentDamageSource() != null && still.getRecentDamageSource().isOf(Briars.QUICKSAND_DAMAGE), "...and then the quicksand hurts");
		int dead = still.walk(0, false, false, 600, i -> !still.isAlive());
		check.accept(dead > 100, "quicksand kills whoever stays under, in more than 5 s, took " + dead + " ticks");

		// the way out: wade to the edge, then jump against it
		Walker wader = new Walker(world, x, y, z);
		int edge = wader.walk(1, false, false, 600, i -> wader.horizontalCollision);
		check.accept(edge > 100 && !Quicksand.overHead(wader), "wading from the middle reaches the edge with your head out, took " + edge + " ticks");
		double low = wader.getY();
		wader.walk(1, false, false, 20, i -> false);
		check.accept(wader.getY() < low, "just pushing against the edge doesn't get you out");
		int out = wader.walk(1, true, false, 400, i -> wader.isOnGround() && wader.getY() >= y);
		Briars.LOGGER.info("quicksand: {} ticks to wade out from the middle, {} to climb", edge, out);
		check.accept(out > 20, "jumping against the edge gets you out, took " + out + " ticks");
		check.accept(out < 0 || wader.getHealth() == wader.getMaxHealth(), "a careful player gets out unhurt");

		// even from the bottom there is a way out
		Walker deep = new Walker(world, x, y - 3, z);
		check.accept(deep.walk(1, true, false, 900, i -> deep.isOnGround() && deep.getY() >= y) > 0, "you can climb out from the bottom of a pool");

		// a friend with a fishing rod
		Walker hooked = new Walker(world, x, y - 0.8, z), friend = new Walker(world, x, y, z + 6);
		hooked.walk(0, false, false, 2, i -> false);
		double beforeY = hooked.getY(), beforeZ = hooked.getZ();
		Quicksand.haul(hooked, friend);
		hooked.walk(0, false, false, 1, i -> false);
		check.accept(hooked.getY() - beforeY > Thorns.QUICKSAND_HAUL_UP * 0.8 && hooked.getZ() - beforeZ > Thorns.QUICKSAND_HAUL * 0.8,
			"a fishing rod hauls you up and toward the angler, moved " + (hooked.getY() - beforeY) + " up, " + (hooked.getZ() - beforeZ) + " over");

		// off switch
		world.getGameRules().get(Briars.QUICKSAND).set(false, world.getServer());
		Walker safe = new Walker(world, x, y - 3, z);
		safe.walk(0, false, false, 300, i -> false);
		check.accept(safe.getHealth() == safe.getMaxHealth() && Quicksand.overHead(safe), "with doQuicksand off, quicksand holds but doesn't hurt");
		world.getGameRules().get(Briars.QUICKSAND).set(true, world.getServer());

		// the server's own copy of a player must not be slowed, or it would disagree with the moves the client sends
		PlayerEntity remote = new PlayerEntity(world, origin, 0, new GameProfile(UUID.randomUUID(), "remote")) {
			@Override public boolean isSpectator() { return false; }
			@Override public boolean isCreative() { return false; }
		};
		remote.refreshPositionAndAngles(x, y - 0.5, z, 0, 0);
		remote.tickBlockCollision();
		remote.move(net.minecraft.entity.MovementType.PLAYER, new net.minecraft.util.math.Vec3d(0.3, 0.2, 0));
		check.accept(Math.abs(remote.getX() - x - 0.3) < 1e-6 && Math.abs(remote.getY() - y + 0.3) < 1e-6, "the server takes a player's own moves in quicksand as they are");
	}

	private static void others(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		double y = origin.getY();
		PigEntity pig = EntityType.PIG.spawn(world, origin, SpawnReason.COMMAND);
		pig.clearGoalsAndTasks();
		tick(pig, 60);
		check.accept(pig.getY() < y - 0.1 && pig.getY() > y - 1, "a mob sinks slowly, at " + (pig.getY() - y) + " after 3 s");
		check.accept(LandPathNodeMaker.getLandNodeType(pig, origin) == PathNodeType.DAMAGE_OTHER, "mobs see quicksand as something to walk around");
		check.accept(LandPathNodeMaker.getLandNodeType(pig, origin.east(4)) == PathNodeType.DANGER_OTHER, "...and keep away from its edge");
		pig.refreshPositionAndAngles(pig.getX(), y - 2.9, pig.getZ(), 0, 0);
		for (int i = 0; i < 500 && pig.isAlive(); i++) tick(pig, 1);
		check.accept(!pig.isAlive(), "a mob left under it smothers");
		pig.discard();

		LivingEntity zombie = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
		zombie.refreshPositionAndAngles(origin.getX() + 0.5, y - 2.9, origin.getZ() + 0.5, 0, 0);
		check.accept(!Quicksand.smothers(zombie), "the undead don't need air");
		zombie.discard();

		ItemEntity item = new ItemEntity(world, origin.getX() + 0.5, y, origin.getZ() + 0.5, new ItemStack(Items.DIAMOND));
		item.setVelocity(0, 0, 0);
		tick(item, 60);
		check.accept(item.getY() < y - 0.1 && item.getY() > y - 1, "items sink slowly, at " + (item.getY() - y) + " after 3 s");
		tick(item, 1200);
		check.accept(item.isAlive() && item.getY() <= y - 2.9, "...and lie at the bottom, not lost");
		item.discard();

		BoatEntity boat = EntityType.OAK_BOAT.create(world, SpawnReason.COMMAND);
		boat.refreshPositionAndAngles(origin.getX() + 0.5, y, origin.getZ() + 0.5, 0, 0);
		tick(boat, 100);
		check.accept(boat.getY() < y - 0.1 && boat.getY() > y - 1.5, "a boat sinks too, at " + (boat.getY() - y) + " after 5 s");
		boat.discard();
	}

	private static void block(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		BlockState sand = ModBlocks.QUICKSAND.getDefaultState();
		check.accept(sand.isOpaqueFullCube() && sand.isSolid() && !sand.shouldSuffocate(world, origin.down()) && sand.shouldBlockVision(world, origin.down()), "quicksand looks solid and covers your eyes");
		check.accept(!sand.allowsSpawning(world, origin.down(), EntityType.ZOMBIE), "nothing spawns on quicksand");
		check.accept(Block.getDroppedStacks(sand, world, origin, null, null, new ItemStack(Items.DIAMOND_SHOVEL)).isEmpty(), "a plain shovel gets nothing from quicksand");
		ItemStack silk = new ItemStack(Items.DIAMOND_SHOVEL);
		silk.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.SILK_TOUCH), 1);
		check.accept(Block.getDroppedStacks(sand, world, origin, null, null, silk).stream().anyMatch(s -> s.isOf(ModBlocks.QUICKSAND_ITEM)), "silk touch gets the block");
		check.accept(!net.minecraft.block.MultifaceBlock.canGrowOn(world, Direction.DOWN, origin.down(), sand), "kudzu doesn't cover it");
	}

	private static void pools(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		BlockPos top = origin.down();
		// flat ground: always a pool, always sealed. Fixed rolls, so it can't fail by chance
		int made = 0, leaks = 0, floating = 0, least = 999, most = 0;
		for (int seed = 0; seed < 60; seed++) {
			ground(world, origin);
			if (!QuicksandPoolFeature.generate(world, top, Random.create(seed))) continue;
			made++;
			Set<BlockPos> pool = Quicksand.pool(world, top);
			leaks += Quicksand.leaks(world, pool);
			for (BlockPos p : pool) if (p.getY() > top.getY()) floating++;
			least = Math.min(least, pool.size());
			most = Math.max(most, pool.size());
		}
		Briars.LOGGER.info("quicksand pools on flat ground: {} of 60, {} to {} blocks", made, least, most);
		check.accept(made == 60 && leaks == 0 && floating == 0, "pools fit flat ground, level and sealed: " + made + " of 60, " + leaks + " open sides, " + floating + " too high");

		// rough ground: a cave, a tree, a pond, a drop and a hill, each where the pool wants to be
		int rough = 0;
		boolean kept = true, clean = true;
		for (int seed = 0; seed < 60; seed++) {
			ground(world, origin);
			Random random = Random.create(1000 + seed);
			BlockPos spot = top.add(random.nextBetween(-4, 4), 0, random.nextBetween(-4, 4));
			int kind = seed % 5;
			if (kind == 0) for (BlockPos p : BlockPos.iterate(spot.add(-1, -4, -1), spot.add(1, -2, 1))) set(world, p, Blocks.AIR.getDefaultState());
			if (kind == 1) for (int i = 1; i <= 5; i++) set(world, spot.up(i), Blocks.JUNGLE_LOG.getDefaultState());
			if (kind == 2) for (BlockPos p : BlockPos.iterate(spot, spot.add(1, 0, 1))) set(world, p, Blocks.WATER.getDefaultState());
			if (kind == 3) for (BlockPos p : BlockPos.iterate(top.add(spot.getX() - top.getX(), -3, -R), top.add(R, 0, R))) set(world, p, Blocks.AIR.getDefaultState());
			if (kind == 4) for (BlockPos p : BlockPos.iterate(top.add(spot.getX() - top.getX(), 1, -R), top.add(R, 2, R))) set(world, p, Blocks.DIRT.getDefaultState());
			if (!QuicksandPoolFeature.generate(world, top, random)) continue;
			rough++;
			BlockPos any = null;
			for (BlockPos p : BlockPos.iterate(top.add(-6, 0, -6), top.add(6, 0, 6))) if (Quicksand.is(world.getBlockState(p))) { any = p.toImmutable(); break; }
			if (any == null || Quicksand.leaks(world, Quicksand.pool(world, any)) > 0) clean = false;
			if (kind == 1 && (Quicksand.is(world.getBlockState(spot)) || !world.getBlockState(spot.up()).isOf(Blocks.JUNGLE_LOG))) kept = false;
			if (kind == 2 && !world.getBlockState(spot).isOf(Blocks.WATER)) kept = false;
		}
		Briars.LOGGER.info("quicksand pools on rough ground: {} of 60", rough);
		check.accept(rough >= 10, "pools still fit beside caves, trees, ponds, drops and hills: " + rough + " of 60");
		check.accept(clean, "...and never open into any of them");
		check.accept(kept, "...and leave trees and water alone");

		ground(world, origin);
		for (BlockPos p : BlockPos.iterate(top.add(-R, 0, -R), top.add(R, 0, R))) set(world, p, Blocks.OAK_PLANKS.getDefaultState());
		check.accept(!QuicksandPoolFeature.generate(world, top, Random.create(1)), "pools never replace anything built");

		// in the world: on the list for all three jungles, in no other biome
		var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE).getOrThrow(ModWorld.QUICKSAND_POOL);
		for (var biome : world.getRegistryManager().getOrThrow(RegistryKeys.BIOME).streamEntries().toList()) {
			var steps = biome.value().getGenerationSettings().getFeatures();
			boolean has = steps.stream().anyMatch(step -> step.contains(placed)), wants = ModWorld.QUICKSAND_BIOMES.contains(biome.registryKey());
			if (has || wants) check.accept(has == wants, "quicksand generates in jungles only: " + biome.getIdAsString());
		}
	}

	private static void tick(Entity entity, int ticks) {
		for (int i = 0; i < ticks && !entity.isRemoved(); i++) {
			entity.resetPosition();
			entity.age++;
			entity.tick();
		}
	}

	/** Solid ground around origin (grass on dirt on stone), its top just below, and air above. */
	private static void ground(ServerWorld world, BlockPos origin) {
		fill(world, origin, 0, 6, Blocks.AIR.getDefaultState());
		fill(world, origin, -DOWN, -4, Blocks.STONE.getDefaultState());
		fill(world, origin, -3, -2, Blocks.DIRT.getDefaultState());
		fill(world, origin, -1, -1, Blocks.GRASS_BLOCK.getDefaultState());
	}

	private static void fill(ServerWorld world, BlockPos origin, int from, int to, BlockState state) {
		for (BlockPos p : BlockPos.iterate(origin.add(-R - 2, from, -R - 2), origin.add(R + 2, to, R + 2))) set(world, p, state);
	}

	private static void set(ServerWorld world, BlockPos pos, BlockState state) {
		if (world.getBlockState(pos) != state) world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private QuicksandChecks() {}
}
