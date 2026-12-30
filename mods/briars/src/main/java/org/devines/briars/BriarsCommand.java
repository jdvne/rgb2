package org.devines.briars;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.MultifaceBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.item.ItemGroup;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.GlobalPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.KudzuBlock;
import org.devines.briars.command.AvoidChecks;
import org.devines.briars.command.KudzuWaterChecks;
import org.devines.briars.command.QuicksandChecks;
import org.devines.briars.command.QuicksandCommand;
import org.devines.briars.command.ThornItemChecks;
import org.devines.briars.command.ThornItemsCommand;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;

/**
 * /briars (op only): {@code patch} (every briar at every stage, in front of you), {@code kudzu} (a kudzu plot: grass, a
 * tree, a log pillar and a planks hut, with one patch of kudzu), {@code spread [rounds]} (fast-forwards nearby kudzu),
 * {@code grow} (grows nearby briars to full), {@code quicksand} ({@link QuicksandCommand}), harvested thorns ({@link ThornItemsCommand}), {@code find <bush>|kudzu|quicksand} and {@code selftest}, which {@code ./dev smoke} runs.
 */
public final class BriarsCommand {
	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		var briars = CommandManager.literal(Briars.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("patch").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				patch(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
				c.getSource().sendFeedback(() -> Text.translatable("command.briars.patch"), false);
				return 1;
			}))
			.then(CommandManager.literal("terraces").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				terraces(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
				c.getSource().sendFeedback(() -> Text.translatable("command.briars.terraces"), false);
				return 1;
			}))
			.then(CommandManager.literal("bed").executes(c -> bed(c.getSource(), true))
				.then(CommandManager.literal("clean").executes(c -> bed(c.getSource(), false)))
				.then(CommandManager.literal("villager").executes(c -> {
					bed(c.getSource(), true);
					ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
					bedVillager(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
					c.getSource().sendFeedback(() -> Text.translatable("command.briars.bed.villager"), false);
					return 1;
				})))
			.then(CommandManager.literal("kudzu").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				kudzuPlot(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
				c.getSource().sendFeedback(() -> Text.translatable("command.briars.kudzu"), false);
				return 1;
			}))
			.then(CommandManager.literal("spread").executes(c -> spread(c.getSource(), 20))
				.then(CommandManager.argument("rounds", IntegerArgumentType.integer(1, 500)).executes(c -> spread(c.getSource(), IntegerArgumentType.getInteger(c, "rounds")))))
			.then(CommandManager.literal("grow").executes(c -> {
				int n = grow(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()), 16);
				c.getSource().sendFeedback(() -> Text.translatable("command.briars.grow", n), false);
				return 1;
			}))
			.then(QuicksandCommand.node())
			.then(find())
			.then(CommandManager.literal("selftest").executes(c -> selftest(c.getSource())));
		ThornItemsCommand.add(briars);
		dispatcher.register(briars);
	}

	/** {@code find <briar>|kudzu}: one literal per briar, named for its bush. */
	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<ServerCommandSource> find() {
		var find = CommandManager.literal("find");
		for (Briar briar : Briar.values())
			find.then(CommandManager.literal(briar.bush).executes(c -> find(c.getSource(), b -> briar.biomes.stream().anyMatch(b::matchesKey))));
		find.then(QuicksandCommand.find());
		return find.then(CommandManager.literal("kudzu").executes(c -> find(c.getSource(), b -> ModWorld.KUDZU_BIOMES.stream().anyMatch(b::matchesKey))));
	}

	/** Teleports you (high up: fly down) to a matching biome about 3000 blocks east, where chunks are new. */
	private static int find(ServerCommandSource src, Predicate<RegistryEntry<Biome>> want) throws CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		var found = world.locateBiome(want, player.getBlockPos().add(3000, 0, 0), 6400, 32, 64);
		if (found == null) { src.sendError(Text.translatable("command.briars.find.none")); return 0; }
		BlockPos at = found.getFirst();
		player.teleport(world, at.getX() + 0.5, 150, at.getZ() + 0.5, java.util.Set.of(), player.getYaw(), 60, true);
		src.sendFeedback(() -> Text.translatable("command.briars.find", found.getSecond().getIdAsString()), false);
		return 1;
	}

	/** Places blocks relative to an origin: {@code f} blocks forward, {@code r} right, {@code u} up. */
	private record At(ServerWorld world, BlockPos origin, Direction forward, Direction right) {
		At(ServerWorld world, BlockPos origin, Direction forward) { this(world, origin, forward, forward.rotateYClockwise()); }
		BlockPos at(int f, int r, int u) { return origin.offset(forward, f).offset(right, r).up(u); }
		void set(int f, int r, int u, BlockState s) { world.setBlockState(at(f, r, u), s, Block.NOTIFY_ALL); }
		void set(int f, int r, int u, Block b) { set(f, r, u, b.getDefaultState()); }
	}

	/** A row of thistles, then a row per briar (on sand for the prickly pear), stages 0 to 3 left to right. */
	static void patch(ServerWorld world, BlockPos origin, Direction forward) {
		At a = new At(world, origin, forward);
		for (int f = 1; f <= 10; f++) for (int r = -4; r <= 4; r++) {
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u < 4; u++) a.set(f, r, u, Blocks.AIR);
		}
		Briar[] all = Briar.values();
		for (int i = 0; i < all.length; i++) for (int age = 0; age <= BriarBushBlock.MAX_AGE; age++) {
			int f = 2 + i * 2, r = -3 + age * 2;
			if (all[i].desert) a.set(f, r, -1, Blocks.SAND);
			a.set(f, r, 0, ModBlocks.bush(all[i]).getDefaultState().with(BriarBushBlock.AGE, age));
		}		for (int r = -3; r <= 3; r += 2) a.set(1, r, 0, ModBlocks.THISTLE);
	}

	/** Grass stepping down a block at a time, with a one-block pit, all under kudzu, mats and dense mats: for lighting checks. */
	static void terraces(ServerWorld world, BlockPos origin, Direction forward) {
		At a = new At(world, origin, forward);
		for (int f = 1; f <= 12; f++) for (int r = -6; r <= 6; r++) {
			int ground = -1 - Math.min(f / 4, 2); // three steps down, each 4 deep
			if (Math.abs(r) <= 1 && f >= 5 && f <= 7) ground -= 1; // a pit in the middle step
			for (int u = -5; u < 6; u++) a.set(f, r, u, u < ground ? Blocks.DIRT.getDefaultState() : u == ground ? Blocks.GRASS_BLOCK.getDefaultState() : Blocks.AIR.getDefaultState());
			Block top = (r + 6) % 3 == 0 ? ModBlocks.DENSE_KUDZU_MAT : (r + 6) % 3 == 1 ? ModBlocks.KUDZU_MAT : null;
			if (top != null) a.set(f, r, ground + 1, top);
			else a.set(f, r, ground + 1, ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true));
		}
		// a bare stone wall at the far end, three high: the dense mats at its foot send kudzu up it (/briars spread)
		for (int r = -6; r <= 6; r++) for (int u = -5; u < 6; u++) a.set(13, r, u, u <= 0 ? Blocks.STONE.getDefaultState() : Blocks.AIR.getDefaultState());
		// the mats climb the steps' walls where kudzu lies on top (the tops are diagonal to them, so set it here)
		for (int f = 1; f <= 12; f++) for (int r = -6; r <= 6; r++) for (int u = -5; u < 1; u++) {
			BlockPos p = a.at(f, r, u);
			BlockState s = world.getBlockState(p);
			if (s.getBlock() instanceof org.devines.briars.block.KudzuMatBlock) world.setBlockState(p, org.devines.briars.block.KudzuMatBlock.placed(s.getBlock(), world, p), Block.NOTIFY_LISTENERS);
		}
	}

	private static int bed(ServerCommandSource src, boolean overgrown) throws CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		bedScene(src.getWorld(), player.getBlockPos(), player.getHorizontalFacing(), overgrown);
		src.sendFeedback(() -> Text.translatable(overgrown ? "command.briars.bed" : "command.briars.bed.clean"), false);
		return 1;
	}

	/** A red bed on grass, pointing away from you, with (or without) kudzu on the ground beside it: the kudzu bed easter egg. */
	static void bedScene(ServerWorld world, BlockPos origin, Direction forward, boolean overgrown) {
		At a = new At(world, origin, forward);
		for (int f = 1; f <= 7; f++) for (int r = -3; r <= 3; r++) {
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u < 4; u++) a.set(f, r, u, Blocks.AIR);
		}
		BlockState bed = Blocks.RED_BED.getDefaultState().with(net.minecraft.block.BedBlock.FACING, forward);
		world.setBlockState(a.at(3, 0, 0), bed.with(net.minecraft.block.BedBlock.PART, net.minecraft.block.enums.BedPart.FOOT), Block.NOTIFY_LISTENERS);
		world.setBlockState(a.at(4, 0, 0), bed.with(net.minecraft.block.BedBlock.PART, net.minecraft.block.enums.BedPart.HEAD), Block.NOTIFY_LISTENERS);
		if (!overgrown) return;
		BlockState ground = ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true);
		for (int[] fr : new int[][] {{4, 1}, {5, 1}, {5, 0}, {6, 0}, {6, -1}, {4, 2}}) a.set(fr[0], fr[1], 0, ground);
	}

	/** A villager standing beside {@link #bedScene}'s bed, which is its home: at night it lies down at once. */
	static VillagerEntity bedVillager(ServerWorld world, BlockPos origin, Direction forward) {
		At a = new At(world, origin, forward);
		VillagerEntity villager = EntityType.VILLAGER.create(world, SpawnReason.COMMAND);
		Vec3d at = Vec3d.ofBottomCenter(a.at(3, -1, 0));
		villager.refreshPositionAndAngles(at.x, at.y, at.z, 0, 0);
		villager.setPersistent();
		villager.getBrain().remember(MemoryModuleType.HOME, GlobalPos.create(world.getRegistryKey(), a.at(4, 0, 0)));
		world.spawnEntity(villager);
		return villager;
	}

	/** Grass 17 wide with an oak, a log pillar and a planks hut; kudzu starts on the ground in the middle. */
	static void kudzuPlot(ServerWorld world, BlockPos origin, Direction forward) {
		At a = new At(world, origin, forward);
		for (int f = 1; f <= 17; f++) for (int r = -8; r <= 8; r++) {
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u < 9; u++) a.set(f, r, u, Blocks.AIR);
			if ((f + r) % 3 == 0) a.set(f, r, 0, Blocks.SHORT_GRASS);
		}
		// an oak on the left
		for (int u = 0; u < 5; u++) a.set(12, -5, u, Blocks.OAK_LOG);
		for (int df = -2; df <= 2; df++) for (int dr = -2; dr <= 2; dr++) for (int u = 3; u <= 5; u++)
			if (Math.abs(df) + Math.abs(dr) < 4 && !(df == 0 && dr == 0 && u < 5)) a.set(12 + df, -5 + dr, u, Blocks.OAK_LEAVES);
		// a stone pillar, and a planks hut with a glass window, on the right
		for (int u = 0; u < 4; u++) a.set(5, 4, u, Blocks.STONE);
		for (int f = 10; f <= 14; f++) for (int r = 3; r <= 7; r++) for (int u = 0; u < 4; u++) {
			boolean wall = f == 10 || f == 14 || r == 3 || r == 7 || u == 3;
			a.set(f, r, u, wall ? Blocks.OAK_PLANKS.getDefaultState() : Blocks.AIR.getDefaultState());
		}
		a.set(10, 5, 1, Blocks.GLASS);
		a.set(10, 5, 0, Blocks.AIR);
		a.set(9, 0, 0, ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true));
	}

	/** Fast-forwards {@code rounds} random ticks of every kudzu block and mat within 24 blocks, as the world would. */
	private static int spread(ServerCommandSource src, int rounds) {
		ServerWorld world = src.getWorld();
		BlockPos center = BlockPos.ofFloored(src.getPosition());
		if (!world.getGameRules().getBoolean(Briars.KUDZU_SPREADS)) {
			src.sendError(Text.translatable("command.briars.spread.off"));
			return 0;
		}
		KudzuBlock.fastForward(world, center, 24, rounds);
		int kudzu = countAround(world, center, 24, ModBlocks.KUDZU), mats = countAround(world, center, 24, ModBlocks.KUDZU_MAT),
			dense = countAround(world, center, 24, ModBlocks.DENSE_KUDZU_MAT), rooted = countAround(world, center, 24, Blocks.ROOTED_DIRT);
		src.sendFeedback(() -> Text.translatable("command.briars.spread", rounds, kudzu, mats, dense, rooted), false);
		return 1;
	}

	static int countAround(ServerWorld world, BlockPos center, int radius, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-radius, -9, -radius), center.add(radius, 16, radius))) if (world.getBlockState(p).isOf(block)) n++;
		return n;
	}

	static List<BlockPos> kudzuAround(ServerWorld world, BlockPos center, int radius) {
		List<BlockPos> out = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(center.add(-radius, -8, -radius), center.add(radius, 16, radius)))
			if (world.getBlockState(p).isOf(ModBlocks.KUDZU)) out.add(p.toImmutable());
		return out;
	}

	/** Grows every briar within {@code radius} to full; returns how many. */
	static int grow(ServerWorld world, BlockPos center, int radius) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-radius, -6, -radius), center.add(radius, 8, radius))) {
			BlockState s = world.getBlockState(p);
			if (s.getBlock() instanceof BriarBushBlock && s.get(BriarBushBlock.AGE) < BriarBushBlock.MAX_AGE) {
				world.setBlockState(p, s.with(BriarBushBlock.AGE, BriarBushBlock.MAX_AGE), Block.NOTIFY_LISTENERS);
				n++;
			}
		}
		return n;
	}

	/** Kudzu takes villagers in their beds too, in their own time, with the same ways out. */
	private static void villagerBeds(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		long time = world.getTimeOfDay();
		world.setTimeOfDay(18000);
		BlockPos start = origin.south(4), head = start.north(4);
		try {
			for (String how : List.of("overgrown", "clean", "woken", "off")) {
				clear(world, origin, 8);
				floor(world, origin, 8, Blocks.GRASS_BLOCK);
				bedScene(world, start, Direction.NORTH, !how.equals("clean"));
				VillagerEntity villager = bedVillager(world, start, Direction.NORTH);
				for (int i = 0; i < 40 && !villager.isSleeping(); i++) { villager.age++; villager.tick(); }
				check.accept(villager.isSleeping(), "a villager at night goes to sleep in its bed (" + how + ")");
				if (how.equals("off")) world.getGameRules().get(Briars.KUDZU_SPREADS).set(false, world.getServer());
				KudzuBed.findVillagers(world);
				for (int i = 1; i < Thorns.CONSUME_TICKS; i++) KudzuBed.creepOverVillagers(world);
				check.accept(villager.isAlive() && villager.isSleeping(), "the kudzu takes its time over a villager (" + how + ")");
				if (how.equals("woken")) villager.wakeUp();
				KudzuBed.creepOverVillagers(world);
				boolean covered = world.getBlockState(head.up()).isOf(ModBlocks.KUDZU_SHROUD);
				if (how.equals("overgrown")) {
					check.accept(!villager.isAlive() && covered, "a villager asleep next to kudzu is killed by it, and its bed covered");
					check.accept(villager.getRecentDamageSource() != null && villager.getRecentDamageSource().isOf(Briars.KUDZU), "...by the kudzu");
				} else check.accept(villager.isAlive() && !covered, "a villager is safe: " + how);
				world.getGameRules().get(Briars.KUDZU_SPREADS).set(true, world.getServer());
				villager.discard();
			}
		} finally {
			world.setTimeOfDay(time);
		}
	}

	private static int selftest(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		ServerWorld world = src.getServer().getOverworld();
		// high over spawn, north of where the other mods' self tests build
		BlockPos origin = new BlockPos(world.getSpawnPos().getX(), 280, world.getSpawnPos().getZ() - 40);
		Box box = new Box(origin).expand(16, 12, 16);
		boolean spreadRule = world.getGameRules().getBoolean(Briars.KUDZU_SPREADS);
		try {
			var damageTypes = world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE);
			check.accept(damageTypes.contains(Briars.BRIAR) && damageTypes.contains(Briars.BRIAR_BERRY), "briar damage types are registered");

			creativeTab(world, check);
			noDescriptions(world, check);

			// berries: plant their bush, worth nothing, carry their curse
			for (Briar b : Briar.values()) {
				var berry = ModBlocks.berry(b);
				check.accept(berry instanceof net.minecraft.item.BlockItem bi && bi.getBlock() == ModBlocks.bush(b), b.berry + " plants " + b.bush);
				var food = berry.getComponents().get(DataComponentTypes.FOOD);
				check.accept(food != null && food.nutrition() == 0 && food.saturation() == 0 && food.canAlwaysEat(), b.berry + " is worth nothing and always edible");
				int effects = berry.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size();
				check.accept(effects == (b.curse == null ? 0 : 1), b.berry + " has its curse");
			}
			check.accept(BriarBushBlock.isSafeTool(new ItemStack(Items.SHEARS)) && BriarBushBlock.isSafeTool(new ItemStack(Items.IRON_AXE))
				&& BriarBushBlock.isSafeTool(new ItemStack(Items.WOODEN_SWORD)) && !BriarBushBlock.isSafeTool(ItemStack.EMPTY)
				&& !BriarBushBlock.isSafeTool(new ItemStack(Items.IRON_PICKAXE)), "shears, axes and swords are safe; hands and picks prick");

			// bushes: soil, drops, picking
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			BlockState bramble = ModBlocks.bush(Briar.BRAMBLE).getDefaultState();
			check.accept(bramble.canPlaceAt(world, origin), "brambles grow on grass");
			world.setBlockState(origin.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(!bramble.canPlaceAt(world, origin) && ModBlocks.bush(Briar.PRICKLY_PEAR).getDefaultState().canPlaceAt(world, origin),
				"prickly pears grow on sand, brambles don't");
			world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (Briar b : Briar.values()) {
				BlockState ripe = ModBlocks.bush(b).getDefaultState().with(BriarBushBlock.AGE, 3);
				int n = count(Block.getDroppedStacks(ripe, world, origin, null), ModBlocks.berry(b));
				check.accept(n >= 2 && n <= 3, "a grown " + b.bush + " drops 2-3 " + b.berry + ", got " + n);
				check.accept(Block.getDroppedStacks(ModBlocks.bush(b).getDefaultState().with(BriarBushBlock.AGE, 1), world, origin, null).isEmpty(),
					"a young " + b.bush + " drops nothing");
			}
			world.setBlockState(origin, bramble.with(BriarBushBlock.AGE, 3), Block.NOTIFY_LISTENERS);
			BriarBushBlock.pick(world, origin, world.getBlockState(origin), null);
			check.accept(world.getBlockState(origin).get(BriarBushBlock.AGE) == 1, "picking cuts a bush back to stage 1");
			check.accept(world.getEntitiesByType(EntityType.ITEM, new Box(origin).expand(2), i -> i.getStack().isOf(ModBlocks.berry(Briar.BRAMBLE))).size() == 1,
				"picking drops brambleberries");
			discardItems(world, box);

			// pain: a prick, and each berry, hurt (one pig each, so damage cooldowns don't hide anything)
			PigEntity pig = pig(world, origin.add(4, 0, 4));
			float before = pig.getHealth();
			BriarBushBlock.prick(world, pig);
			check.accept(before - pig.getHealth() == Thorns.PRICK_DAMAGE, "a prick does " + Thorns.PRICK_DAMAGE + ", did " + (before - pig.getHealth()));
			pig.discard();
			for (Briar b : Briar.values()) {
				PigEntity eater = pig(world, origin.add(4, 0, 4));
				float hp = eater.getHealth();
				ItemStack stack = new ItemStack(ModBlocks.berry(b), 2);
				stack.getItem().finishUsing(stack, world, eater);
				check.accept(hp - eater.getHealth() == b.eatDamage, "eating " + b.berry + " does " + b.eatDamage + ", did " + (hp - eater.getHealth()));
				check.accept(b.curse == null || eater.hasStatusEffect(b.curse.get().getEffectType()), "eating " + b.berry + " curses you");
				eater.discard();
			}

			// kudzu: what it covers
check.accept(KudzuBlock.covers(Blocks.GRASS_BLOCK.getDefaultState()) && KudzuBlock.covers(Blocks.OAK_LOG.getDefaultState())
				&& KudzuBlock.covers(Blocks.OAK_PLANKS.getDefaultState()) && KudzuBlock.covers(Blocks.STONE_BRICKS.getDefaultState()), "kudzu covers ground, trees and builds alike");
			check.accept(!KudzuBlock.covers(Blocks.ICE.getDefaultState()) && !KudzuBlock.covers(Blocks.MAGMA_BLOCK.getDefaultState()), "kudzu won't grow on ice or magma");
			check.accept(Block.getDroppedStacks(ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true), world, origin, null).isEmpty(),
				"kudzu drops nothing without shears");

			// kudzu: spreads over grass (smothering short grass), up the log and onto the planks
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			for (int dx = -6; dx <= 6; dx += 3) for (int dz = -6; dz <= 6; dz += 3) world.setBlockState(origin.add(dx, 0, dz), Blocks.SHORT_GRASS.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int dx = 3; dx <= 6; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 0; y < 3; y++) world.setBlockState(origin.add(dx, y, dz), Blocks.OAK_PLANKS.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (int y = 0; y < 4; y++) world.setBlockState(origin.add(-3, y, 0), Blocks.OAK_LOG.getDefaultState(), Block.NOTIFY_LISTENERS);
			BlockState seed = ModBlocks.KUDZU.getDefaultState().with(MultifaceBlock.getProperty(Direction.DOWN), true);
			world.setBlockState(origin, seed, Block.NOTIFY_LISTENERS);
			world.getGameRules().get(Briars.KUDZU_SPREADS).set(false, world.getServer());
			world.getBlockState(origin).randomTick(world, origin, world.getRandom());
			check.accept(kudzuAround(world, origin, 10).size() == 1, "with doKudzuSpread off, kudzu stays put");
			world.getGameRules().get(Briars.KUDZU_SPREADS).set(true, world.getServer());
			KudzuBlock kudzuBlock = (KudzuBlock) ModBlocks.KUDZU;
			for (int round = 1; round <= 40; round++) for (BlockPos p : kudzuAround(world, origin, 10)) kudzuBlock.spread(world, p, world.getRandom(), 3);
			List<BlockPos> grown = kudzuAround(world, origin, 10);
			check.accept(grown.size() > 30, "kudzu spreads: " + grown.size() + " blocks after 40 rounds of 3 tries");
			boolean onLog = false, onPlanks = false;
			for (BlockPos p : grown) for (Direction d : Direction.values()) if (MultifaceBlock.hasDirection(world.getBlockState(p), d)) {
				BlockState under = world.getBlockState(p.offset(d));
				if (under.isOf(Blocks.OAK_LOG)) onLog = true;
				if (under.isOf(Blocks.OAK_PLANKS)) onPlanks = true;
			}
			check.accept(onLog, "kudzu climbs the log");
			check.accept(onPlanks, "kudzu climbs the planks too");
			check.accept(grown.stream().anyMatch(p -> p.getY() == origin.getY() && (p.getX() - origin.getX()) % 3 == 0 && (p.getZ() - origin.getZ()) % 3 == 0 && !p.equals(origin)),
				"kudzu grows over short grass");

			// kudzu kills the grass it lies on: its roots leave rooted dirt
			BlockPos onGrass = grown.stream().filter(p -> MultifaceBlock.hasDirection(world.getBlockState(p), Direction.DOWN)
				&& world.getBlockState(p.down()).isOf(Blocks.GRASS_BLOCK)).findFirst().orElse(null);
			check.accept(onGrass != null && KudzuBlock.rootGround(world, onGrass) && world.getBlockState(onGrass.down()).isOf(Blocks.ROOTED_DIRT),
				"kudzu on grass roots it into rooted dirt");
			check.accept(KudzuBlock.covers(Blocks.ROOTED_DIRT.getDefaultState()), "kudzu still covers rooted dirt");

			// thistles: on grass, nothing without shears
			check.accept(Block.getDroppedStacks(ModBlocks.THISTLE.getDefaultState(), world, origin, null).isEmpty(), "a thistle drops nothing by hand");
			check.accept(count(Block.getDroppedStacks(ModBlocks.THISTLE.getDefaultState(), world, origin, null, null, new ItemStack(Items.SHEARS)), ModBlocks.THISTLE_ITEM) == 1,
				"shears get the thistle");

			// the berries people really prepare
			check.accept(craft(world, ModBlocks.berry(Briar.BRAMBLE), ModBlocks.berry(Briar.BRAMBLE), ModBlocks.berry(Briar.BRAMBLE), Items.SUGAR, Items.GLASS_BOTTLE)
				.isOf(ModBlocks.BRAMBLE_JAM), "3 brambleberries + sugar + bottle = bramble jam");
			check.accept(craft(world, ModBlocks.berry(Briar.GOOSEBERRY), ModBlocks.berry(Briar.GOOSEBERRY), ModBlocks.berry(Briar.GOOSEBERRY), Items.SUGAR, Items.GLASS_BOTTLE)
				.isOf(ModBlocks.GOOSEBERRY_JAM), "3 gooseberries + sugar + bottle = gooseberry jam");
			for (var type : List.of(net.minecraft.recipe.RecipeType.SMELTING, net.minecraft.recipe.RecipeType.SMOKING, net.minecraft.recipe.RecipeType.CAMPFIRE_COOKING))
				check.accept(cook(world, type, ModBlocks.berry(Briar.PRICKLY_PEAR)).isOf(ModBlocks.SINGED_PRICKLY_PEAR), "a prickly pear singes (" + type + ")");
			for (var food : List.of(ModBlocks.BRAMBLE_JAM, ModBlocks.GOOSEBERRY_JAM, ModBlocks.SINGED_PRICKLY_PEAR)) {
				var fc = food.getComponents().get(DataComponentTypes.FOOD);
				check.accept(fc != null && fc.nutrition() > 0 && !(food instanceof org.devines.briars.item.BriarBerryItem), food + " is safe food");
			}

			// mats: kudzu on the ground builds up into a mat, then a dense mat (solid); both need their ground
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			world.setBlockState(origin, seed, Block.NOTIFY_LISTENERS);
			check.accept(KudzuBlock.thicken(world, origin) && world.getBlockState(origin).isOf(ModBlocks.KUDZU_MAT), "ground kudzu thickens into a mat");
			check.accept(world.getBlockState(origin).getCollisionShape(world, origin).isEmpty(), "you wade through a kudzu mat");
			check.accept(KudzuBlock.rootGround(world, origin) && world.getBlockState(origin.down()).isOf(Blocks.ROOTED_DIRT), "a mat roots the grass under it");
			world.setBlockState(origin, ModBlocks.DENSE_KUDZU_MAT.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(world.getBlockState(origin).getCollisionShape(world, origin).getMax(Direction.Axis.Y) == 0.25
				&& world.getBlockState(origin).getOutlineShape(world, origin).getMax(Direction.Axis.Y) == 0.5, "a dense mat looks half a block thick and holds you a quarter");
			check.accept(org.devines.briars.block.KudzuMatBlock.seedNeighbor(world, origin, world.getRandom()) && countAround(world, origin, 2, ModBlocks.KUDZU) == 1,
				"a mat sends kudzu next door");
			world.setBlockState(origin.down(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
			check.accept(world.getBlockState(origin).isAir(), "a mat goes with its ground");
			BlockState wallKudzu = seed.with(MultifaceBlock.getProperty(Direction.NORTH), true);
			world.setBlockState(origin.north(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin, wallKudzu, Block.NOTIFY_LISTENERS);
			check.accept(!KudzuBlock.thicken(world, origin), "kudzu that also climbs a wall doesn't turn into a mat");
			// a dense mat against a wall climbs it: kudzu up the wall above, and its own side of the wall covered to meet it
			world.setBlockState(origin.north().up(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin, org.devines.briars.block.KudzuMatBlock.placed(ModBlocks.DENSE_KUDZU_MAT, world, origin), Block.NOTIFY_ALL);
			check.accept(!world.getBlockState(origin).get(org.devines.briars.block.KudzuMatBlock.NORTH), "a mat leaves a bare wall bare");
			check.accept(org.devines.briars.block.KudzuMatBlock.climb(world, origin, Direction.NORTH)
				&& MultifaceBlock.hasDirection(world.getBlockState(origin.up()), Direction.NORTH), "a dense mat sends kudzu up the wall beside it");
			check.accept(world.getBlockState(origin).get(org.devines.briars.block.KudzuMatBlock.NORTH), "the mat climbs its side of a wall kudzu has climbed");
			world.setBlockState(origin.up(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
			check.accept(!world.getBlockState(origin).get(org.devines.briars.block.KudzuMatBlock.NORTH), "and lets go when that kudzu is gone");

			// the kudzu bed: kudzu never grows onto a bed, but a bed with kudzu next to it is deadly, and gets covered
			clear(world, origin, 8);
			floor(world, origin, 8, Blocks.GRASS_BLOCK);
			BlockState bed = Blocks.RED_BED.getDefaultState().with(net.minecraft.block.BedBlock.FACING, Direction.NORTH);
			world.setBlockState(origin, bed.with(net.minecraft.block.BedBlock.PART, net.minecraft.block.enums.BedPart.FOOT), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin.north(), bed.with(net.minecraft.block.BedBlock.PART, net.minecraft.block.enums.BedPart.HEAD), Block.NOTIFY_LISTENERS);
			check.accept(!KudzuBlock.covers(bed), "kudzu never grows on beds");
			check.accept(!org.devines.briars.KudzuBed.overgrown(world, origin.north()), "a bed with nothing growing by it is safe");
			check.accept(!org.devines.briars.KudzuBed.nightWillSkip(world), "with nobody asleep, no night is being skipped");
			world.setBlockState(origin.east().south(), seed, Block.NOTIFY_LISTENERS);
			check.accept(org.devines.briars.KudzuBed.overgrown(world, origin.north()), "kudzu by the foot (diagonally) makes the whole bed overgrown");
			KudzuBlock.fastForward(world, origin, 6, 40);
			check.accept(!world.getBlockState(origin.up()).isOf(ModBlocks.KUDZU) && !world.getBlockState(origin.north().up()).isOf(ModBlocks.KUDZU),
				"spreading kudzu leaves the bed itself uncovered");
			check.accept(org.devines.briars.KudzuBed.shroud(world, origin.north()) == 2 && world.getBlockState(origin.up()).isOf(ModBlocks.KUDZU_SHROUD)
				&& world.getBlockState(origin.north().up()).isOf(ModBlocks.KUDZU_SHROUD), "a consumed sleeper's bed is covered, both halves");
			world.setBlockState(origin.east().south(), Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
			for (BlockPos p : BlockPos.iterate(origin.add(-6, -1, -6), origin.add(6, 4, 6)))
				if (KudzuBlock.isKudzu(world.getBlockState(p))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(org.devines.briars.KudzuBed.overgrown(world, origin.north()), "and its shroud keeps it deadly until it is cleared");
			world.setBlockState(origin, Blocks.AIR.getDefaultState(), Block.NOTIFY_ALL);
			check.accept(world.getBlockState(origin.up()).isAir() && world.getBlockState(origin.north().up()).isAir(), "the shroud goes with the bed");

			villagerBeds(world, origin, check);

			// the real pace: one kudzu, the world's own random ticks (logged for tuning)
			clear(world, origin, 12);
			floor(world, origin, 12, Blocks.GRASS_BLOCK);
			world.setBlockState(origin, seed, Block.NOTIFY_LISTENERS);
			StringBuilder curve = new StringBuilder();
			for (int round = 10; round <= 80; round += 10) {
				KudzuBlock.fastForward(world, origin, 12, 10);
				int k = countAround(world, origin, 12, ModBlocks.KUDZU), m = countAround(world, origin, 12, ModBlocks.KUDZU_MAT),
					d = countAround(world, origin, 12, ModBlocks.DENSE_KUDZU_MAT), g = countAround(world, origin, 12, Blocks.ROOTED_DIRT);
				curve.append(String.format(" %d:%d/%d/%d/%d", round, k, m, d, g));
			}
			Briars.LOGGER.info("kudzu pace (random ticks each: kudzu/mat/dense/rooted dirt):{}", curve);
			int family = countAround(world, origin, 12, ModBlocks.KUDZU) + countAround(world, origin, 12, ModBlocks.KUDZU_MAT)
				+ countAround(world, origin, 12, ModBlocks.DENSE_KUDZU_MAT);
			check.accept(family > 5, "kudzu grows on its own random ticks (" + family + " after 80)");
			check.accept(countAround(world, origin, 12, ModBlocks.KUDZU_MAT) + countAround(world, origin, 12, ModBlocks.DENSE_KUDZU_MAT) > 0,
				"left alone, kudzu builds up into mats");
			check.accept(countAround(world, origin, 12, Blocks.ROOTED_DIRT) > 0, "left alone, kudzu roots the grass into rooted dirt");

			// under a roof (or in a cave) kudzu stays put
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			world.setBlockState(origin.up(3), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin, seed, Block.NOTIFY_LISTENERS);
			for (int round = 0; round < 20; round++) world.getBlockState(origin).randomTick(world, origin, world.getRandom());
			check.accept(countAround(world, origin, 10, ModBlocks.KUDZU) + countAround(world, origin, 10, ModBlocks.KUDZU_MAT)
				+ countAround(world, origin, 10, ModBlocks.DENSE_KUDZU_MAT) == 1 && !KudzuBlock.underSky(world, origin), "kudzu under a roof doesn't spread");

			KudzuWaterChecks.run(world, origin, check);
			AvoidChecks.run(world, origin, check);
			ThornItemChecks.run(world, origin, check);
			QuicksandChecks.run(world, origin, check);

			// world generation
			for (Briar b : Briar.values()) {
				clear(world, origin, 10);
				floor(world, origin, 10, b.desert ? Blocks.SAND : Blocks.GRASS_BLOCK);
				check.accept(feature(world, b.bush + "_patch", origin) && countBlocks(world, origin, ModBlocks.bush(b)) >= 3, "the " + b.bush + " patch generates");
			}
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			// about one thistle patch in a hundred comes out nearly empty, so grow two
			check.accept(feature(world, "thistle_patch", origin) | feature(world, "thistle_patch", origin) && countBlocks(world, origin, ModBlocks.THISTLE) >= 3, "the thistle patch generates");
			clear(world, origin, 10);
			floor(world, origin, 10, Blocks.GRASS_BLOCK);
			check.accept(feature(world, "kudzu_patch", origin) && countBlocks(world, origin, ModBlocks.KUDZU) >= 10, "the kudzu patch generates");
			var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE);
			check.accept(placed.contains(ModWorld.KUDZU_PATCH) && placed.contains(ModWorld.THISTLE_PATCH) && java.util.Arrays.stream(Briar.values()).allMatch(b -> placed.contains(ModWorld.briarPatch(b))),
				"placed features are registered");
		} catch (RuntimeException ex) {
			Briars.LOGGER.error("selftest threw", ex);
			failures.add("threw " + ex);
		} finally {
			world.getGameRules().get(Briars.KUDZU_SPREADS).set(spreadRule, world.getServer());
			for (Entity e : world.getOtherEntities(null, box)) if (!(e instanceof ServerPlayerEntity)) e.discard();
			for (BlockPos p : BlockPos.iterate(origin.add(-14, -2, -14), origin.add(14, 10, 14)))
				world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			discardItems(world, box);
		}
		String result = failures.isEmpty() ? "BRIARS_SELFTEST PASS (" + checks[0] + " checks)" : "BRIARS_SELFTEST FAIL: " + String.join("; ", failures);
		Briars.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	/** Every Briars item is in the creative tab once, but for {@link ModBlocks#NOT_IN_TAB}. */
	private static void creativeTab(ServerWorld world, BiConsumer<Boolean, String> check) {
		var tab = Registries.ITEM_GROUP.getValueOrThrow(ModBlocks.TAB);
		tab.updateEntries(new ItemGroup.DisplayContext(world.getEnabledFeatures(), true, world.getRegistryManager()));
		for (var item : Registries.ITEM) {
			if (!Registries.ITEM.getId(item).getNamespace().equals(Briars.MOD_ID)) continue;
			long times = tab.getDisplayStacks().stream().filter(s -> s.isOf(item)).count();
			int wanted = ModBlocks.NOT_IN_TAB.contains(item) ? 0 : 1;
			check.accept(times == wanted, item + " is in the creative tab " + times + " times, not " + wanted);
		}
		check.accept(tab.getIcon().isOf(ModBlocks.berry(Briar.BRAMBLE)), "the creative tab has its icon");
	}

	/** An item says only what it holds: fresh, none of them has a text under its name. How a thing works belongs in docs/ or REI. */
	private static void noDescriptions(ServerWorld world, BiConsumer<Boolean, String> check) {
		for (net.minecraft.item.Item item : Registries.ITEM) {
			if (!Registries.ITEM.getId(item).getNamespace().equals(Briars.MOD_ID)) continue;
			List<Text> lines = new ArrayList<>();
			item.appendTooltip(new ItemStack(item), net.minecraft.item.Item.TooltipContext.create(world), lines, net.minecraft.item.tooltip.TooltipType.BASIC);
			var lore = item.getComponents().get(net.minecraft.component.DataComponentTypes.LORE);
			if (lore != null) lines.addAll(lore.lines());
			check.accept(lines.isEmpty(), item + " needs no description, got " + lines);
		}
	}

	public static ItemStack craft(ServerWorld world, net.minecraft.item.ItemConvertible... items) {
		List<ItemStack> stacks = new ArrayList<>();
		for (var i : items) stacks.add(new ItemStack(i));
		while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
		var in = net.minecraft.recipe.input.CraftingRecipeInput.create(3, 3, stacks);
		return world.getRecipeManager().getFirstMatch(net.minecraft.recipe.RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	public static ItemStack cook(ServerWorld world, net.minecraft.recipe.RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type, net.minecraft.item.Item raw) {
		var in = new net.minecraft.recipe.input.SingleStackRecipeInput(new ItemStack(raw));
		return world.getRecipeManager().getFirstMatch(type, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static PigEntity pig(ServerWorld world, BlockPos at) {
		PigEntity pig = EntityType.PIG.spawn(world, at, SpawnReason.COMMAND);
		if (pig == null) throw new IllegalStateException("could not spawn a pig");
		pig.setAiDisabled(true);
		return pig;
	}

	public static void clear(ServerWorld world, BlockPos origin, int r) {
		for (BlockPos p : BlockPos.iterate(origin.add(-r, -1, -r), origin.add(r, 8, r))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	public static void floor(ServerWorld world, BlockPos origin, int r, Block block) {
		for (BlockPos p : BlockPos.iterate(origin.add(-r, -1, -r), origin.add(r, -1, r))) world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static void discardItems(ServerWorld world, Box box) {
		for (Entity e : world.getEntitiesByType(EntityType.ITEM, box, i -> true)) e.discard();
	}

	private static int count(List<ItemStack> stacks, net.minecraft.item.Item item) {
		return stacks.stream().filter(s -> s.isOf(item)).mapToInt(ItemStack::getCount).sum();
	}

	private static boolean feature(ServerWorld world, String name, BlockPos at) {
		ConfiguredFeature<?, ?> f = world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE).get(ModWorld.configured(name));
		return f != null && f.generate(world, world.getChunkManager().getChunkGenerator(), world.getRandom(), at);
	}

	private static int countBlocks(ServerWorld world, BlockPos center, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-10, -2, -10), center.add(10, 10, 10))) if (world.getBlockState(p).isOf(block)) n++;
		return n;
	}

	private BriarsCommand() {}
}
