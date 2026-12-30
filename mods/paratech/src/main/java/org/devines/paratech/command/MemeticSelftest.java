package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.PistonBlock;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.fluid.Fluids;
import net.minecraft.inventory.CraftingInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.ScreenHandlerContext;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Heightmap;
import net.minecraft.world.World;
import net.minecraft.world.chunk.WorldChunk;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.memetic.AmnesiaEssenceItem;
import org.devines.paratech.memetic.AmnesiaWorms;
import org.devines.paratech.memetic.Cognitohazard;
import org.devines.paratech.memetic.Cognitohazards;
import org.devines.paratech.memetic.GlyphBlock;
import org.devines.paratech.storage.StorageBlockEntity;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.BuiltStructure;
import org.devines.paratech.world.GlyphFeature;
import org.devines.paratech.world.MicroFactoryLayout;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;

/** The self test's part for cognitohazards and glyphs, amnesia worms, and the micro-factory. */
final class MemeticSelftest {
	/** A fake player that can be hurt. */
	static final class Patient extends FakePlayer {
		Patient(ServerWorld world) { super(world, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(new byte[]{33}), "[patient]")); }

		@Override public boolean isInvulnerableTo(ServerWorld world, net.minecraft.entity.damage.DamageSource source) { return false; }
	}

	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		FakePlayer player = new Patient(world);
		boolean invulnerable = player.getAbilities().invulnerable;
		player.getAbilities().invulnerable = false;
		try {
			hazards(world, player, check);
			glyphs(rig.apply("glyphs", 0), player, check);
			glance(rig.apply("glance", 0), player, check);
			scattered(world, check);
			worms(world, player, check);
			crafted(world, player, check);
			essence(world, player, check);
			factory(rig.apply("micro_factory", 200), check);
			placement(world, check);
		} finally {
			for (Cognitohazard h : Cognitohazard.values()) Cognitohazards.clear(player, h);
			player.getInventory().clear();
			player.currentScreenHandler.setCursorStack(ItemStack.EMPTY);
			player.getAbilities().invulnerable = invulnerable;
			player.refreshPositionAndAngles(world.getSpawnPos(), 0, 0);
		}
	}

	private static LivingEntity mob(ServerWorld world) { return EntityType.HUSK.create(world, SpawnReason.COMMAND); }
	private static void all(LivingEntity e) { for (Cognitohazard h : Cognitohazard.values()) Cognitohazards.give(e, h); }
	private static int count(LivingEntity e) { return Cognitohazards.of(e).size(); }

	// ---- cognitohazards -------------------------------------------------------------------------------------------------

	private static void hazards(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		int every = Cognitohazard.values().length;
		LivingEntity mob = mob(world);
		double walk = mob.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), speed = player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED);
		for (Cognitohazard h : Cognitohazard.values()) if (!h.mobs) check.accept(!h.affects(mob) && h.affects(player) && !Cognitohazards.give(mob, h), "a mob can't get " + h);
		check.accept(count(mob) == 0 && mob.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) == walk, "and nothing happens to it");
		check.accept(Cognitohazards.give(player, Cognitohazard.SPEED_REDUCTION) && !Cognitohazards.give(player, Cognitohazard.SPEED_REDUCTION) && count(player) == 1, "a player gets a cognitohazard once");
		check.accept(Math.abs(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / speed - 0.85) < 1e-6, "Speed Reduction slows as Slowness does");
		all(player);
		check.accept(count(player) == every, "a player can have them all");
		Items.MILK_BUCKET.finishUsing(new ItemStack(Items.MILK_BUCKET), world, player);
		check.accept(count(player) == every, "milk clears none");
		NbtCompound saved = player.writeNbt(new NbtCompound());
		for (Cognitohazard h : Cognitohazard.values()) check.accept(Cognitohazards.clear(player, h) && !Cognitohazards.has(player, h), "a player loses " + h);
		check.accept(Math.abs(player.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) / speed - 1) < 1e-6, "and walks as before");
		player.readNbt(saved);
		check.accept(count(player) == every, "they survive saving, " + Cognitohazards.of(player));

		net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents.START_SLEEPING.invoker().onStartSleeping(player, world.getSpawnPos()); // a fake player can't lie down itself
		check.accept(Cognitohazards.of(player).stream().noneMatch(Cognitohazard::low), "getting into a bed clears every class F one");
		FakePlayer now = FakePlayer.get(world, new com.mojang.authlib.GameProfile(java.util.UUID.nameUUIDFromBytes(new byte[]{34}), "[after]"));
		all(player);
		Cognitohazards.respawned(player, now, true);
		check.accept(count(now) == every, "leaving the End keeps them");
		Cognitohazards.respawned(player, now, false);
		check.accept(count(now) == 0 && !now.getAttributeInstance(EntityAttributes.MOVEMENT_SPEED).hasModifier(Paratech.id("speed_reduction")), "death ends them");
		int low = (int) Arrays.stream(Cognitohazard.values()).filter(Cognitohazard::low).count();
		check.accept(low == 4 && Cognitohazards.clearLow(player) == 4 && Cognitohazards.clearLow(player) == 0, "one call clears every low-class one");
		Set<Cognitohazard> picked = new HashSet<>();
		for (int i = 0; i < 100; i++) { all(player); picked.add(Cognitohazards.clearOne(player, 'F', world.getRandom())); check.accept(count(player) == every - 1, "one at a time"); }
		check.accept(picked.size() == 4, "any of the four, got " + picked);
		for (Cognitohazard h : Cognitohazard.values()) Cognitohazards.clear(player, h);

		for (int i = 0; i < 2; i++) {
			player.getHungerManager().readNbt(new NbtCompound());
			player.getHungerManager().setFoodLevel(20);
			if (i == 1) Cognitohazards.give(player, Cognitohazard.HUNGER);
			for (int t = 0; t < 200; t++) Cognitohazards.hunger(player);
			NbtCompound food = new NbtCompound();
			player.getHungerManager().writeNbt(food);
			check.accept(Math.abs(food.getFloat("foodExhaustionLevel") - i) < 1e-3, "Hunger takes a food point in 40 seconds, and only with the hazard, got " + food);
		}
		check.accept(!Cognitohazards.noBackwards(player), "without the hazard backwards works");
		Cognitohazards.give(player, Cognitohazard.NO_BACKWARDS);
		check.accept(Cognitohazards.noBackwards(player), "with it, it doesn't");
		player.getAbilities().flying = true;
		check.accept(!Cognitohazards.noBackwards(player), "but flying backwards does");
		player.getAbilities().flying = false;
		Cognitohazards.clearLow(player);
	}

	// ---- glyphs ---------------------------------------------------------------------------------------------------------

	private static Set<Cognitohazard> seen(ServerWorld world, PlayerEntity player) { return GlyphBlock.seenBy(world, player, h -> true); }

	private static void glyphs(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		ServerWorld world = r.world;
		check.accept(ModBlocks.glyphs('F').size() == 4 && ModBlocks.GLYPHS.size() == Cognitohazard.values().length - 1, "a glyph for each hazard but the Blind Spot");
		player.refreshPositionAndAngles(r.at(6, 6, 1), 0, 0);
		BlockPos stand = MemeticCommands.glyph(r.world, player, h -> true);
		// a chunk made this very tick has its glyphs, but the world only lists them once the tick is over
		if (stand != null) for (BlockPos p : BlockPos.iterateOutwards(stand, 5, 2, 5)) if (world.getBlockState(p).getBlock() instanceof GlyphBlock && !GlyphBlock.near(world, p.toCenterPos(), 1).contains(p)) {
			Paratech.LOGGER.info("the glyph found at {} was not listed yet", p.toShortString());
			net.minecraft.world.poi.PointOfInterestTypes.getTypeForState(world.getBlockState(p)).ifPresent(type -> world.getPointOfInterestStorage().add(p.toImmutable(), type));
		}
		check.accept(stand != null && Direction.Type.HORIZONTAL.stream().anyMatch(d -> {
			player.refreshPositionAndAngles(stand, d.getPositiveHorizontalDegrees(), 0);
			player.setHeadYaw(player.getYaw());
			return !seen(world, player).isEmpty();
		}), "the finder puts you in front of a glyph, got " + stand);
		r.fill(7, 7, -7, 7, 0, 3, Blocks.OBSIDIAN); // the explosions leave this
		for (int i = 0; i < 4; i++) {
			int right = Rigs.GLYPH_SPOTS[i];
			Cognitohazard hazard = Cognitohazard.values()[i];
			BlockPos at = r.at(6, right, 1);
			BlockState glyph = world.getBlockState(at);
			// eyes level with the glyph, so far from the wall, and looking so far past it
			BiFunction<Double, Float, Boolean> from = (d, off) -> {
				Vec3d wall = Vec3d.ofCenter(at).offset(r.forward, 0.5), eye = wall.offset(r.forward.getOpposite(), d);
				player.refreshPositionAndAngles(eye.x, eye.y - player.getStandingEyeHeight(), eye.z, r.forward.getPositiveHorizontalDegrees() + off, 0);
				player.setHeadYaw(player.getYaw());
				return seen(world, player).contains(hazard);
			};
			check.accept(glyph.getBlock() instanceof GlyphBlock g && g.hazard == hazard && from.apply(3d, 0f) && from.apply(20d, 0f) && from.apply(Tuning.GLYPH_RANGE - 0.5, 0f), "the " + hazard + " glyph works from near and far");
			check.accept(!from.apply(Tuning.GLYPH_RANGE + 1, 0f), "but not from too far");
			for (float side : new float[]{-1, 1}) {
				check.accept(from.apply(5d, side * 30) && from.apply(20d, side * 30), "a glance is enough, 30 degrees off");
				for (float off : new float[]{45, 90, 180}) check.accept(!from.apply(5d, side * off), "but not looking " + off + " degrees away");
			}
			for (Block b : new Block[]{Blocks.STONE, Blocks.OAK_PLANKS}) { r.fill(4, 4, right - 1, right + 1, 0, 2, b); check.accept(!from.apply(5d, 0f), "nor through " + b); }
			r.fill(4, 4, right - 1, right + 1, 0, 2, Blocks.AIR);
			r.set(5, right, 1, Blocks.STONE_SLAB);
			check.accept(from.apply(5d, 0f), "half of it is enough");
			for (Block b : new Block[]{Blocks.GLASS, Blocks.GLASS_PANE, Blocks.SHORT_GRASS, Blocks.WATER}) { r.set(4, right, 1, b); r.set(5, right, 1, Blocks.AIR); check.accept(from.apply(5d, 0f), b + " doesn't hide it"); }
			r.fill(3, 5, right, right, 1, 1, Blocks.AIR);
			check.accept(AnomalyData.of(glyph) == AnomalyData.MEMETICS_1, "it gives T1 Memetics");

			check.accept(glyph.getHardness(world, at) < 0 && glyph.getBlock().getLootTableKey().isEmpty() && glyph.getPistonBehavior() == PistonBehavior.BLOCK, "it can't be mined, and drops nothing");
			for (Direction d : Direction.values()) check.accept(!PistonBlock.isMovable(glyph, world, at, d, true, d), "pistons don't move it");
			for (var tag : List.of(BlockTags.WITHER_IMMUNE, BlockTags.DRAGON_IMMUNE, BlockTags.FEATURES_CANNOT_REPLACE)) check.accept(glyph.isIn(tag), "it is in " + tag.id());
			r.set(5, right, 2, Blocks.WATER);
			for (BlockPos p : List.of(r.at(5, right, 2), r.at(5, right, 1))) for (int n = 0; n < 2; n++) Fluids.WATER.onScheduledTick(r.world, p, world.getBlockState(p), world.getFluidState(p));
			check.accept(world.getBlockState(at).equals(glyph) && !r.get(5, right, 1).getFluidState().isEmpty(), "water flows past it");
			r.fill(4, 5, right - 1, right + 1, 0, 3, Blocks.AIR);
			Vec3d boom = Vec3d.ofCenter(r.at(5, right, 1));
			world.createExplosion(null, boom.x, boom.y, boom.z, 4, World.ExplosionSourceType.TNT);
			check.accept(world.getBlockState(at).equals(glyph), "an explosion leaves it, got " + world.getBlockState(at));
			r.set(5, right, 1, Blocks.STONE);
			r.set(5, right, 1, Blocks.AIR);
			check.accept(world.getBlockState(at).equals(glyph), "so do its other neighbors");
			r.set(7, right, 1, Blocks.AIR);
			check.accept(world.getBlockState(at).isAir(), "without the block behind it, it is gone");
			check.accept(!GlyphBlock.near(world, Vec3d.ofCenter(at), 32).contains(at), "and off the world's list");
		}
		check.accept(AnomalyData.of(ModBlocks.OBELISK_GLYPH.getDefaultState()) == AnomalyData.MEMETICS_1 && AnomalyData.of(ModBlocks.OBELISK_HEART.getDefaultState()) != AnomalyData.MEMETICS_1, "the obelisk's engraved blocks give T1 Memetics");
	}

	/** The rig for a glance: nothing looking straight ahead, and all it takes is a turn of the head. */
	private static void glance(Rig r, FakePlayer player, BiConsumer<Boolean, String> check) {
		for (int turn : new int[]{0, 10}) {
			Vec3d stand = r.at(0, 0, 0).toBottomCenterPos();
			player.refreshPositionAndAngles(stand.x, stand.y, stand.z, r.forward.getPositiveHorizontalDegrees() + turn, 0);
			player.setHeadYaw(player.getYaw());
			check.accept(seen(r.world, player).isEmpty() == (turn == 0), "the far glyph, looking " + turn + " degrees to its side: " + seen(r.world, player));
		}
		Cognitohazards.give(player, Cognitohazard.BLINDNESS);
		check.accept(seen(r.world, player).isEmpty(), "Blindness hides it");
		Cognitohazards.clear(player, Cognitohazard.BLINDNESS);
		long begin = System.nanoTime();
		for (int i = 0; i < 1_000; i++) seen(r.world, player);
		Paratech.LOGGER.info("a look for glyphs takes {} us", (System.nanoTime() - begin) / 1_000_000);
	}

	private static List<BlockPos> glyphsIn(WorldChunk chunk) {
		List<BlockPos> all = new ArrayList<>();
		for (int y = chunk.getBottomY(); y < Tuning.GLYPH_TOP; y++) {
			if (chunk.getSection(chunk.getSectionIndex(y)).isEmpty()) { y |= 15; continue; }
			for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) if (chunk.getBlockState(chunk.getPos().getBlockPos(x, y, z)).getBlock() instanceof GlyphBlock) all.add(chunk.getPos().getBlockPos(x, y, z));
		}
		return all;
	}

	/** Scatters far too many over the chunks round spawn, looks where they went, and takes them away again. */
	private static void scattered(ServerWorld world, BiConsumer<Boolean, String> check) {
		int bottom = world.getBottomY(), middle = 0, chunks = 0, natural = 0;
		double expected = 0;
		double[] spots = new double[2], made = new double[2], odds = new double[2];
		boolean walls = true, covered = true;
		Random random = Random.create(34);
		ChunkPos home = new ChunkPos(world.getSpawnPos());
		for (int cx = -2; cx <= 2; cx++) for (int cz = -2; cz <= 2; cz++) {
			WorldChunk chunk = world.getChunk(home.x + cx, home.z + cz);
			chunks++;
			List<BlockPos> before = glyphsIn(chunk);
			natural += before.size();
			List<BlockPos> listed = GlyphBlock.near(world, chunk.getPos().getCenterAtY(0).toCenterPos(), 1);
			for (BlockPos p : before) check.accept(listed.contains(p), "a glyph from worldgen is on the world's list: " + p.toShortString());
			for (int y = bottom; y < Tuning.GLYPH_TOP; y++) {
				if (chunk.getSection(chunk.getSectionIndex(y)).isEmpty()) { y |= 15; continue; }
				for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
					BlockPos p = chunk.getPos().getBlockPos(x, y, z);
					if (!chunk.getBlockState(p).isAir() || !GlyphFeature.covered(world, p) || Direction.Type.HORIZONTAL.stream().noneMatch(d -> GlyphFeature.wall(world.getBlockState(p.offset(d))))) continue;
					spots[y < middle ? 0 : 1]++;
					odds[y < middle ? 0 : 1] += GlyphFeature.chance(y, bottom);
					expected += GlyphFeature.chance(y, bottom) * Tuning.GLYPH_TRIES / (256.0 * (Tuning.GLYPH_TOP - bottom));
				}
			}
			GlyphFeature.scatter(world, chunk.getPos(), random, 20_000);
			for (BlockPos p : glyphsIn(chunk)) {
				if (before.contains(p)) continue;
				made[p.getY() < middle ? 0 : 1]++;
				walls &= GlyphFeature.wall(world.getBlockState(p.offset(world.getBlockState(p).get(GlyphBlock.FACING).getOpposite())));
				covered &= p.getY() <= world.getTopY(Heightmap.Type.OCEAN_FLOOR, p.getX(), p.getZ()) - Tuning.GLYPH_COVER;
				world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			}
			check.accept(glyphsIn(chunk).size() == before.size(), "the test leaves no glyphs");
		}
		// by the odds of the very spots there are: in some worlds they are all near the middle, high ones hardly rarer than low ones
		double low = made[0] / Math.max(1, odds[0]), high = made[1] / Math.max(1, odds[1]);
		Paratech.LOGGER.info("glyphs: {} to be expected a chunk round spawn, {} there now in {} chunks; good spots a chunk {} below y {} and {} above", Math.round(expected / chunks * 100) / 100.0, natural, chunks, (int) spots[0] / chunks, middle, (int) spots[1] / chunks);
		check.accept(made[0] > 50 && walls, "glyphs grow on stone and deepslate only, " + (int) made[0] + " made");
		check.accept(covered, "and never near the surface");
		Paratech.LOGGER.info("glyphs made by the odds of their spots: {} of {} below, {} of {} above", (int) made[0], (int) odds[0], (int) made[1], (int) odds[1]);
		check.accept(made[0] < 200 || made[1] < 200 || Math.abs(low / high - 1) < 0.35, "glyphs are as much rarer higher up as they should be: " + low + " against " + high);
		boolean falls = true;
		for (int y = bottom; y < 200; y++) falls &= GlyphFeature.chance(y, bottom) >= GlyphFeature.chance(y + 1, bottom) - 1e-9;
		check.accept(falls && GlyphFeature.chance(bottom, bottom) == Tuning.GLYPH_CHANCE_LOW && GlyphFeature.chance(200, bottom) == Tuning.GLYPH_CHANCE_HIGH && Tuning.GLYPH_CHANCE_LOW > 5 * Tuning.GLYPH_CHANCE_HIGH, "ever fewer glyphs higher up");
		for (Block b : new Block[]{Blocks.GRANITE, Blocks.TUFF, Blocks.DIRT, Blocks.COBBLED_DEEPSLATE, Blocks.IRON_ORE}) check.accept(!GlyphFeature.wall(b.getDefaultState()), "no glyphs on " + b);
	}

	// ---- amnesia worms --------------------------------------------------------------------------------------------------

	private static ItemStack worms(int n) { return new ItemStack(ModItems.AMNESIA_WORM, n); }

	/** The self test's own time, so clocks run as fast as it likes. */
	private static long now;

	/** Ticks on a player until {@code gone}; at most 999. */
	private static int ticks(PlayerEntity player, java.util.function.BooleanSupplier gone) {
		for (int t = 0; t < 999; t++) { if (gone.getAsBoolean()) return t; AmnesiaWorms.carried(player, now++); }
		return 999;
	}

	private static void pass(PlayerEntity player, int ticks) { for (int t = 0; t < ticks; t++) AmnesiaWorms.carried(player, now++); }

	private static void worms(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		var inv = player.getInventory();
		var screen = player.currentScreenHandler;
		int life = Tuning.WORM_CARRIED * 20 + 1; // the first look starts the clock
		now = world.getTime();
		inv.clear();
		for (int slot : new int[]{0, 20, net.minecraft.entity.player.PlayerInventory.OFF_HAND_SLOT}) {
			inv.setStack(slot, worms(3));
			int t = ticks(player, () -> inv.getStack(slot).isEmpty());
			check.accept(t == life, "worms last 30 seconds in slot " + slot + ", got " + t + " ticks");
		}
		screen.setCursorStack(worms(1));
		check.accept(ticks(player, () -> screen.getCursorStack().isEmpty()) == life, "and on the cursor");
		Slot grid = screen.slots.stream().filter(s -> s.inventory instanceof CraftingInventory).findFirst().orElseThrow();
		grid.setStack(worms(1));
		check.accept(ticks(player, () -> !grid.hasStack()) == life, "and in a crafting grid");
		ItemStack bundle = new ItemStack(Items.BUNDLE);
		inv.setStack(3, bundle);
		inv.setStack(4, worms(4));
		pass(player, 500);
		Slot own = screen.slots.stream().filter(s -> s.inventory == inv && s.getIndex() == 4).findFirst().orElseThrow();
		bundle.onStackClicked(own, net.minecraft.util.ClickType.LEFT, player);
		check.accept(!own.hasStack(), "a bundle picks worms up");
		pass(player, 3 * life);
		check.accept(bundle.get(DataComponentTypes.BUNDLE_CONTENTS).stream().filter(AmnesiaWorms::is).mapToInt(ItemStack::getCount).sum() == 4, "worms in a bundle stay");
		bundle.onStackClicked(own, net.minecraft.util.ClickType.RIGHT, player);
		check.accept(own.getStack().getCount() == 4 && ticks(player, () -> !own.hasStack()) == life, "and start afresh when they are taken out");
		inv.clear();

		// nothing gives the clock away
		inv.setStack(0, worms(4));
		pass(player, 500);
		ItemStack aged = inv.getStack(0);
		check.accept(aged.getComponentChanges().isEmpty() && ItemStack.areItemsAndComponentsEqual(aged, worms(1)) && !aged.isItemBarVisible(), "an old worm is like a new one: no data, no bar");
		check.accept(aged.getTooltip(net.minecraft.item.Item.TooltipContext.create(world), null, net.minecraft.item.tooltip.TooltipType.BASIC).size() == 1, "and no description");
		// what starts it over: each of these after 25 seconds, and none of them
		aged.decrement(1);
		check.accept(ticks(player, () -> inv.getStack(0).isEmpty()) == life - 500, "taking one from a stack leaves its clock alone");
		java.util.Map<String, Runnable> moves = new java.util.LinkedHashMap<>();
		moves.put("stacking more on it", () -> inv.getStack(0).increment(1));
		moves.put("picking up another", () -> inv.insertStack(worms(1)));
		moves.put("moving it to another slot", () -> inv.setStack(0 + 5, inv.removeStack(0)));
		moves.put("lifting it out and putting it back", () -> { screen.setCursorStack(inv.removeStack(0)); pass(player, 1); inv.setStack(0, screen.getCursorStack()); screen.setCursorStack(ItemStack.EMPTY); });
		moves.put("putting it in a chest and taking it out", () -> {
			var chest = new net.minecraft.inventory.SimpleInventory(inv.removeStack(0));
			pass(player, 2_000);
			check.accept(chest.count(ModItems.AMNESIA_WORM) == 4, "worms stay in a chest");
			inv.setStack(0, chest.removeStack(0));
		});
		moves.forEach((what, move) -> {
			inv.clear();
			inv.setStack(0, worms(4));
			pass(player, 500);
			move.run();
			int t = ticks(player, () -> inv.count(ModItems.AMNESIA_WORM) == 0);
			check.accept(t == life, what + " starts the clock over, got " + t);
		});

		// on the ground, however long they were carried before
		ItemEntity item = new ItemEntity(world, 0, 0, 0, worms(2));
		java.util.function.IntSupplier lies = () -> { int t = 0; while (!item.isRemoved() && t < 999) { AmnesiaWorms.dropped(item, now++); t++; } return t; };
		for (int t = 0; t < 150; t++) AmnesiaWorms.dropped(item, now++);
		item.setStack(worms(3)); // as when two lots merge
		int lay = lies.getAsInt();
		check.accept(lay == Tuning.WORM_DROPPED * 20 + 1, "dropped worms last 10 seconds, from the last that joined them, got " + lay);
		ItemStack old = worms(2);
		old.set(org.devines.paratech.ModComponents.WORM_AGE, 300);
		inv.setStack(0, old);
		pass(player, 1);
		check.accept(inv.getStack(0).getComponentChanges().isEmpty(), "worms from before lose their old data");
		inv.clear();

		ItemStack shovel = new ItemStack(Items.IRON_SHOVEL), silk = shovel.copy();
		silk.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.SILK_TOUCH), 1);
		int n = 5_000;
		double rate = drops(world, Blocks.DIRT, shovel, n) / (double) n;
		check.accept(Math.abs(rate - Tuning.WORM_CHANCE) < 0.02, "a tenth of all dirt has a worm, got " + rate);
		check.accept(drops(world, Blocks.DIRT, silk, 1_000) == 0, "none with silk touch");
		for (Block b : new Block[]{Blocks.GRASS_BLOCK, Blocks.COARSE_DIRT, Blocks.ROOTED_DIRT, Blocks.MYCELIUM, Blocks.PODZOL}) check.accept(drops(world, b, shovel, 500) == 0, "none from " + b);
	}

	/** Three worms make an essence in either grid, and while the clock runs. */
	private static void crafted(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		var own = player.currentScreenHandler;
		player.getInventory().clear();
		try {
			for (ScreenHandler screen : new ScreenHandler[]{own, new CraftingScreenHandler(1, player.getInventory(), ScreenHandlerContext.create(world, world.getSpawnPos()))}) {
				String where = screen == own ? "the inventory" : "a crafting table";
				player.currentScreenHandler = screen;
				List<Slot> grid = screen.slots.stream().filter(s -> s.inventory instanceof CraftingInventory).toList();
				java.util.function.Supplier<ItemStack> result = () -> screen.getSlot(0).getStack();
				grid.getFirst().setStack(worms(3));
				check.accept(result.get().isEmpty(), "a stack of three in one slot of " + where + " is one ingredient, not three");
				for (int i = 0; i < 3; i++) grid.get(i).setStack(worms(i + 1));
				check.accept(result.get().isOf(ModItems.AMNESIA_WORM_ESSENCE) && result.get().getCount() == 1, "three worms make one essence in " + where + ", got " + result.get());
				screen.onSlotClick(0, 0, SlotActionType.PICKUP, player);
				check.accept(screen.getCursorStack().isOf(ModItems.AMNESIA_WORM_ESSENCE) && grid.get(0).getStack().isEmpty() && grid.get(1).getStack().getCount() == 1 && grid.get(2).getStack().getCount() == 2
					&& result.get().isEmpty(), "which takes one from each slot of " + where);
				screen.setCursorStack(ItemStack.EMPTY);
				for (int i = 0; i < 3; i++) grid.get(i).setStack(worms(1));
				pass(player, 100);
				check.accept(result.get().isOf(ModItems.AMNESIA_WORM_ESSENCE), "the clock running doesn't take the offer in " + where + " away");
				pass(player, Tuning.WORM_CARRIED * 20);
				check.accept(grid.get(2).getStack().isEmpty() && result.get().isEmpty(), "but the worms vanishing from " + where + " does");
				for (Slot s : grid) s.setStack(ItemStack.EMPTY);
			}
		} finally { player.currentScreenHandler = own; }
	}

	private static int drops(ServerWorld world, Block block, ItemStack tool, int times) {
		int n = 0;
		for (int i = 0; i < times; i++) for (ItemStack s : Block.getDroppedStacks(block.getDefaultState(), world, world.getSpawnPos(), null, null, tool)) if (AmnesiaWorms.is(s)) n += s.getCount();
		return n;
	}

	private static void essence(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		int cured = 0, n = 2_000;
		boolean hurts = true;
		for (int i = 0; i < n; i++) {
			for (Cognitohazard h : Cognitohazard.values()) if (h.low()) Cognitohazards.give(player, h); else Cognitohazards.clear(player, h);
			int had = count(player);
			player.setHealth(player.getMaxHealth());
			player.timeUntilRegen = 0;
			AmnesiaEssenceItem.drink(world, player);
			hurts &= Math.abs(player.getMaxHealth() - player.getHealth() - 2) < 1e-3 && had - count(player) <= 1;
			cured += had - count(player);
		}
		player.setHealth(player.getMaxHealth());
		check.accept(hurts, "essence always costs one heart, and clears one hazard at most");
		check.accept(Math.abs(cured / (double) n - 0.5) < 0.05, "and works half the time, got " + cured + " of " + n);
		check.accept(ModItems.AMNESIA_WORM_ESSENCE.getDefaultStack().finishUsing(world, mob(world)).isEmpty(), "it is used up, and leaves no bottle: none went in");
	}

	// ---- the micro-factory ------------------------------------------------------------------------------------------------

	/** Every block of a built factory against the layout; the first that differs, or null. */
	private static String differs(ServerWorld world, BuiltPiece piece, BlockRotation rotation) {
		for (BlockPos p : BlockPos.iterate(-MicroFactoryLayout.WIDE, 0, -1, MicroFactoryLayout.WIDE, MicroFactoryLayout.ROOF, MicroFactoryLayout.Z1)) {
			BlockState want = MicroFactoryLayout.at(p, rotation), got = world.getBlockState(piece.toWorld(p));
			if (want != null && !want.equals(got)) return p.toShortString() + " is " + got + ", not " + want;
		}
		return null;
	}

	private static void factory(Rig r, BiConsumer<Boolean, String> check) {
		// the layout: closed but for the door, and always the same things in the same places
		int doors = 0, open = 0;
		for (BlockPos p : BlockPos.iterate(-MicroFactoryLayout.WIDE, 0, 0, MicroFactoryLayout.WIDE, MicroFactoryLayout.ROOF, MicroFactoryLayout.Z1)) {
			BlockState s = MicroFactoryLayout.at(p.getX(), p.getY(), p.getZ());
			boolean shell = Math.abs(p.getX()) == MicroFactoryLayout.WIDE || p.getY() == 0 || p.getY() == MicroFactoryLayout.ROOF || p.getZ() == 0 || p.getZ() == MicroFactoryLayout.Z1;
			if (s.getBlock() instanceof DoorBlock) doors++; else if (shell && !s.isOpaqueFullCube()) open++;
		}
		check.accept(doors == 2 && open == 0, "a micro-factory is closed but for its door, " + open + " holes");

		BlockPos floor = r.at(3, 0, -1);
		BuiltPiece piece = new BuiltPiece(BuiltStructure.Kind.MICRO_FACTORY, floor, Rigs.turn(r), 0);
		check.accept(differs(r.world, piece, Rigs.turn(r)) == null, "after a while nothing in it has changed: " + differs(r.world, piece, Rigs.turn(r)));
		ProcessingExperimentBlockEntity rigged = (ProcessingExperimentBlockEntity) r.world.getBlockEntity(piece.toWorld(MicroFactoryLayout.EXPERIMENT));
		Processed half = new Processed(Tuning.FACTORY_IRON, Tuning.FACTORY_STEEL, Tuning.FACTORY_SCRANTONUM, 0);
		check.accept(rigged.processed().equals(half) && rigged.getEnergy() == 0 && !half.allCogs(), "its experiment is half done and has no power");

		MicroFactoryChecks.run(r, piece, check);

		// built a chunk at a time, every way round, with many seeds
		BlockPos middle = r.at(14, 0, -1);
		int[] kinds = {99, 0};
		for (int seed = 0; seed < 24; seed++) {
			BlockRotation rotation = BlockRotation.values()[seed % 4];
			BuiltPiece turned = new BuiltPiece(BuiltStructure.Kind.MICRO_FACTORY, middle, rotation, seed);
			BlockBox box = turned.getBoundingBox();
			for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) r.world.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			for (int cx = box.getMinX() >> 4; cx <= box.getMaxX() >> 4; cx++) for (int cz = box.getMinZ() >> 4; cz <= box.getMaxZ() >> 4; cz++)
				turned.build(r.world, new BlockBox(cx << 4, r.world.getBottomY(), cz << 4, (cx << 4) + 15, 320, (cz << 4) + 15));
			String wrong = differs(r.world, turned, rotation);
			check.accept(wrong == null, "a factory turned " + rotation + " is whole: " + wrong);
			check.accept(r.world.getBlockEntity(turned.toWorld(MicroFactoryLayout.EXPERIMENT)) instanceof ProcessingExperimentBlockEntity e && e.processed().equals(half), "with its experiment in its place");
			for (BlockPos b : MicroFactoryLayout.BARRELS) check.accept(r.world.getBlockEntity(turned.toWorld(b)) instanceof StorageBlockEntity s && !s.entries.getFirst().variant.isBlank() && s.entries.getFirst().amount >= 16, "a full barrel at " + b.toShortString());
			if (!(r.world.getBlockEntity(turned.toWorld(MicroFactoryLayout.CATALOG)) instanceof StorageBlockEntity catalog)) { check.accept(false, "no catalog"); continue; }
			int n = (int) catalog.entries.stream().filter(e -> !e.variant.isBlank() && e.amount > 0).count();
			kinds[0] = Math.min(kinds[0], n);
			kinds[1] = Math.max(kinds[1], n);
			check.accept(MicroFactoryLayout.contents(MicroFactoryLayout.CATALOG, seed).equals(MicroFactoryLayout.contents(MicroFactoryLayout.CATALOG, seed)), "the same seed gives the same");
		}
		check.accept(kinds[0] >= 4 && kinds[1] > kinds[0], "catalogs hold several things, and not all the same: " + kinds[0] + " to " + kinds[1]);
	}

	/** Where worldgen would put them, for several world seeds, against the ground over every bit of roof. */
	private static void placement(ServerWorld world, BiConsumer<Boolean, String> check) {
		var structures = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE);
		var entry = structures.getOrThrow(net.minecraft.registry.RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("micro_factory")));
		var chunks = world.getChunkManager();
		var generator = chunks.getChunkGenerator();
		BlockPos inside = MemeticCommands.microFactory(world, world.getSpawnPos());
		check.accept(inside != null && world.getBlockState(inside).isAir() && world.getBlockState(inside.up()).isAir() && world.getBlockState(inside.down()).isOf(Blocks.POLISHED_ANDESITE)
			&& Direction.Type.HORIZONTAL.stream().anyMatch(d -> world.getBlockState(inside.offset(d, 2)).isOf(Blocks.IRON_DOOR)), "the finder goes inside a micro-factory by its door, got " + inside);
		long begin = System.nanoTime();
		int placed = 0, thinnest = 999, lowest = 999, highest = -999, tries = 48;
		for (int i = 0; i < tries; i++) {
			ChunkPos at = new ChunkPos(i * 37 - 2_000, i * 53 % 1_009 - 500);
			var start = entry.value().createStructureStart(entry, world.getRegistryKey(), world.getRegistryManager(), generator, generator.getBiomeSource(), chunks.getNoiseConfig(), world.getStructureTemplateManager(), i, at, 0, world, b -> true);
			if (!start.hasChildren()) continue;
			placed++;
			BlockBox box = start.getChildren().getFirst().getBoundingBox();
			lowest = Math.min(lowest, box.getMinY());
			highest = Math.max(highest, box.getMinY());
			if (placed <= 12) for (int x = box.getMinX(); x <= box.getMaxX(); x += 2) for (int z = box.getMinZ(); z <= box.getMaxZ(); z += 2)
				thinnest = Math.min(thinnest, generator.getHeightInGround(x, z, Heightmap.Type.OCEAN_FLOOR_WG, world, chunks.getNoiseConfig()) - box.getMaxY());
		}
		Paratech.LOGGER.info("micro-factories: {} of {} spots do, floors at y {} to {}, at least {} blocks of ground over the roof ({} ms)", placed, tries, lowest, highest, thinnest, (System.nanoTime() - begin) / 1_000_000);
		check.accept(placed > tries * 0.8, "most spots do for a micro-factory, got " + placed + " of " + tries);
		check.accept(thinnest >= Tuning.FACTORY_COVER / 2, "always well under the ground, at least " + thinnest);
		check.accept(lowest >= world.getBottomY() + Tuning.FACTORY_BOTTOM && highest <= Tuning.FACTORY_TOP, "between bedrock and " + Tuning.FACTORY_TOP + ", got " + lowest + " to " + highest);
	}

	private MemeticSelftest() {}
}
