package org.devines.eateverything;

import org.devines.packcore.PackCore;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FarmlandBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.world.biome.BiomeKeys;
import net.minecraft.world.gen.feature.ConfiguredFeature;
import org.devines.eateverything.block.FourStageCropBlock;
import org.devines.eateverything.block.PeppercornVineBlock;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * /eateverything (op only): {@code pen} (every animal that drops food, in a glass box around you), {@code villagers} (villagers,
 * illagers and a ravager in a row), {@code garden}
 * (coleslaw's crops, wild plants and peppercorn vines), {@code kit} (coleslaw's other ingredients), {@code grow} (ripen
 * every crop and vine nearby) and {@code selftest}, which {@code ./dev smoke} runs.
 */
public final class EatCommand {
	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		dispatcher.register(CommandManager.literal(EatEverything.MOD_ID).requires(s -> s.hasPermissionLevel(2))
			.then(CommandManager.literal("pen").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				pen(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing(), player);
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.pen"), false);
				return 1;
			}))
			.then(CommandManager.literal("villagers").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				villagers(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing(), player);
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.villagers"), false);
				return 1;
			}))
			.then(CommandManager.literal("garden").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				garden(c.getSource().getWorld(), player.getBlockPos(), player.getHorizontalFacing());
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.garden"), false);
				return 1;
			}))
			.then(CommandManager.literal("kit").executes(c -> {
				ServerPlayerEntity player = c.getSource().getPlayerOrThrow();
				kit().forEach(player.getInventory()::offerOrDrop);
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.kit"), false);
				return 1;
			}))
			.then(CommandManager.literal("grow").executes(c -> {
				int[] n = grow(c.getSource().getWorld(), BlockPos.ofFloored(c.getSource().getPosition()), 16);
				c.getSource().sendFeedback(() -> Text.translatable("command.eateverything.grow", n[0], n[1]), false);
				return 1;
			}))
			.then(CommandManager.literal("find").then(CommandManager.literal("vines").executes(c -> find(c.getSource(), true)))
				.then(CommandManager.literal("wild").executes(c -> find(c.getSource(), false))))
			.then(CommandManager.literal("selftest").executes(c -> selftest(c.getSource()))));
	}

	/**
	 * Teleports you (high up, so fly down) to a jungle or swamp ({@code vines}) or plains or meadow ({@code wild}) about
	 * 3000 blocks east, where the chunks are new and so have this mod's plants.
	 */
	private static int find(ServerCommandSource src, boolean vines) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerPlayerEntity player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		java.util.function.Predicate<net.minecraft.registry.entry.RegistryEntry<net.minecraft.world.biome.Biome>> want = vines
			? b -> b.matchesKey(BiomeKeys.JUNGLE) || b.matchesKey(BiomeKeys.SPARSE_JUNGLE) || b.matchesKey(BiomeKeys.SWAMP) || b.matchesKey(BiomeKeys.MANGROVE_SWAMP)
			: b -> b.matchesKey(BiomeKeys.PLAINS) || b.matchesKey(BiomeKeys.MEADOW) || b.matchesKey(BiomeKeys.SUNFLOWER_PLAINS);
		var found = world.locateBiome(want, player.getBlockPos().add(3000, 0, 0), 6400, 32, 64);
		if (found == null) { src.sendError(Text.translatable("command.eateverything.find.none")); return 0; }
		BlockPos at = found.getFirst();
		player.teleport(world, at.getX() + 0.5, 140, at.getZ() + 0.5, java.util.Set.of(), player.getYaw(), 60, true);
		src.sendFeedback(() -> Text.translatable("command.eateverything.find", found.getSecond().getIdAsString()), false);
		return 1;
	}

	/** Extra self-test checks added by synergies: each gets the world, a scratch spot and {@code check(ok, message)}. */
	public static final List<TriConsumer> EXTRA_CHECKS = new ArrayList<>();

	@FunctionalInterface
	public interface TriConsumer { void run(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check); }

	/** Places blocks relative to an origin: {@code f} blocks forward, {@code r} right, {@code u} up. */
	private record At(ServerWorld world, BlockPos origin, Direction forward, Direction right) {
		At(ServerWorld world, BlockPos origin, Direction forward) { this(world, origin, forward, forward.rotateYClockwise()); }
		BlockPos at(int f, int r, int u) { return origin.offset(forward, f).offset(right, r).up(u); }
		void set(int f, int r, int u, BlockState s) {
			if (s.contains(Properties.HORIZONTAL_FACING)) s = s.with(Properties.HORIZONTAL_FACING, forward.getOpposite());
			world.setBlockState(at(f, r, u), s, Block.NOTIFY_ALL);
		}
		void set(int f, int r, int u, Block b) { set(f, r, u, b.getDefaultState()); }
	}

	/** Land animals, then swimmers (spawned in the pool). Hostile ones vanish on Peaceful. */
	static final List<EntityType<?>> LAND = List.of(EntityType.PARROT, EntityType.BAT, EntityType.BEE, EntityType.FOX, EntityType.CAT,
		EntityType.OCELOT, EntityType.WOLF, EntityType.GOAT, EntityType.LLAMA, EntityType.TRADER_LLAMA, EntityType.HORSE, EntityType.DONKEY,
		EntityType.MULE, EntityType.CAMEL, EntityType.ARMADILLO, EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.SNIFFER,
		EntityType.STRIDER, EntityType.FROG, EntityType.TURTLE, EntityType.SILVERFISH, EntityType.ENDERMITE, EntityType.SPIDER,
		EntityType.CAVE_SPIDER, EntityType.RAVAGER);
	static final List<EntityType<?>> SWIMMERS = List.of(EntityType.SQUID, EntityType.GLOW_SQUID, EntityType.DOLPHIN, EntityType.AXOLOTL);

	/** A 15x15 glass box around you: grass, a pool at the far left, one of every animal, a smoker and a campfire. */
	static void pen(ServerWorld world, BlockPos origin, Direction forward, @Nullable ServerPlayerEntity player) {
		At a = new At(world, origin, forward);
		for (int f = -2; f <= 12; f++) for (int r = -7; r <= 7; r++) {
			boolean wall = f == -2 || f == 12 || r == -7 || r == 7;
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u <= 4; u++) a.set(f, r, u, wall || u == 4 ? Blocks.GLASS.getDefaultState() : Blocks.AIR.getDefaultState());
		}
		for (int f = 6; f <= 11; f++) for (int r = -6; r <= -1; r++) {
			a.set(f, r, -3, Blocks.SMOOTH_STONE.getDefaultState());
			a.set(f, r, -2, Blocks.WATER.getDefaultState());
			a.set(f, r, -1, Blocks.WATER.getDefaultState());
		}
		for (int i = 0; i < SWIMMERS.size(); i++) spawn(world, SWIMMERS.get(i), a.at(7 + i, -3 - (i % 2) * 2, -2));
		List<BlockPos> spots = new ArrayList<>();
		for (int f = 1; f <= 5; f += 2) for (int r = -6; r <= 6; r += 2) spots.add(a.at(f, r, 0));
		for (int f = 7; f <= 11; f += 2) for (int r = 1; r <= 5; r += 2) spots.add(a.at(f, r, 0));
		for (int i = 0; i < LAND.size(); i++) spawn(world, LAND.get(i), spots.get(i));
		a.set(-1, -1, 0, Blocks.SMOKER.getDefaultState());
		a.set(-1, 1, 0, Blocks.CAMPFIRE.getDefaultState());
		if (player != null) for (ItemStack s : List.of(new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.COAL, 16))) player.getInventory().offerOrDrop(s);
	}

	/** Everyone off whom testifibrisket comes, and a ravager, without their wits so that they stand still, with a smoker and a campfire. */
	static void villagers(ServerWorld world, BlockPos origin, Direction forward, ServerPlayerEntity player) {
		At a = new At(world, origin, forward);
		for (int f = -1; f <= 7; f++) for (int r = -8; r <= 8; r++) {
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u <= 4; u++) a.set(f, r, u, Blocks.AIR);
		}
		List<EntityType<? extends MobEntity>> row = List.of(EntityType.VILLAGER, EntityType.WANDERING_TRADER, EntityType.PILLAGER, EntityType.VINDICATOR,
			EntityType.EVOKER, EntityType.ILLUSIONER, EntityType.RAVAGER);
		for (int i = 0; i < row.size(); i++) {
			MobEntity mob = row.get(i).spawn(world, a.at(5, -6 + i * 2, 0), SpawnReason.COMMAND);
			if (mob == null) continue;
			mob.setPersistent();
			mob.setAiDisabled(true);
			mob.refreshPositionAndAngles(mob.getX(), mob.getY(), mob.getZ(), forward.getOpposite().getPositiveHorizontalDegrees(), 0);
		}
		a.set(2, -2, 0, Blocks.SMOKER);
		a.set(2, 2, 0, Blocks.CAMPFIRE);
		ItemStack looting = new ItemStack(Items.NETHERITE_SWORD), fire = new ItemStack(Items.NETHERITE_SWORD);
		var enchantments = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		looting.addEnchantment(enchantments.getOrThrow(Enchantments.LOOTING), 3);
		fire.addEnchantment(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), 2);
		for (ItemStack s : List.of(looting, fire, new ItemStack(Items.COAL, 16))) player.getInventory().offerOrDrop(s);
	}

	private static void spawn(ServerWorld world, EntityType<?> type, BlockPos at) {
		Entity e = type.spawn(world, at, SpawnReason.COMMAND);
		if (e instanceof MobEntity mob) mob.setPersistent();
	}

	/** Farmland with every stage of mustard and cabbage, wild plants on grass, peppercorn vines on a log, a brewing stand. */
	static void garden(ServerWorld world, BlockPos origin, Direction forward) {
		At a = new At(world, origin, forward);
		for (int f = 1; f <= 8; f++) for (int r = -5; r <= 5; r++) {
			a.set(f, r, -1, Blocks.GRASS_BLOCK);
			for (int u = 0; u < 7; u++) a.set(f, r, u, Blocks.AIR);
		}
		for (int i = 0; i < 4; i++) {
			a.set(2 + i, -4, -1, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
			a.set(2 + i, -4, 0, ModBlocks.MUSTARD_CROP.getDefaultState().with(FourStageCropBlock.AGE, i));
			a.set(2 + i, -3, -1, Blocks.FARMLAND.getDefaultState().with(FarmlandBlock.MOISTURE, 7));
			a.set(2 + i, -3, 0, ModBlocks.CABBAGE_CROP.getDefaultState().with(FourStageCropBlock.AGE, i));
		}
		a.set(3, -2, -1, Blocks.WATER);
		for (int i = 0; i < 3; i++) { a.set(2 + i, 0, 0, ModBlocks.WILD_MUSTARD); a.set(2 + i, 1, 0, ModBlocks.WILD_CABBAGE); }
		for (int u = 0; u < 6; u++) a.set(6, 3, u, Blocks.JUNGLE_LOG);
		// vines on the log's near side (facing back toward you), half of them ripe
		for (int u = 1; u < 6; u++) world.setBlockState(a.at(5, 3, u), ModBlocks.PEPPERCORN_VINE.getDefaultState()
			.with(VineBlock.getFacingProperty(forward), true).with(PeppercornVineBlock.RIPE, u % 2 == 0), Block.NOTIFY_ALL);
		a.set(1, 4, 0, Blocks.BREWING_STAND);
		a.set(1, 5, 0, Blocks.CRAFTING_TABLE);
	}

	/** Coleslaw's ingredients that are not grown or picked (cabbage, mustard seeds and peppercorns come from the garden). */
	static List<ItemStack> kit() {
		return List.of(new ItemStack(Items.HONEY_BOTTLE, 3), new ItemStack(Items.SUGAR, 2), new ItemStack(Items.BROWN_MUSHROOM, 2), new ItemStack(Items.BLAZE_POWDER, 4), new ItemStack(Items.PUMPKIN_SEEDS, 2),
			new ItemStack(Items.MELON_SEEDS, 2), new ItemStack(Items.GLASS_BOTTLE, 2), new ItemStack(Items.EGG), new ItemStack(Items.CARROT),
			new ItemStack(Items.SUGAR), new ItemStack(Items.BOWL));
	}

	/** Grows every Eat Everything crop within {@code radius} to full and ripens every peppercorn vine; returns {crops, vines}. */
	static int[] grow(ServerWorld world, BlockPos center, int radius) {
		int[] n = {0, 0};
		for (BlockPos p : BlockPos.iterate(center.add(-radius, -6, -radius), center.add(radius, 8, radius))) {
			BlockState s = world.getBlockState(p);
			if (s.getBlock() instanceof FourStageCropBlock && s.get(FourStageCropBlock.AGE) < FourStageCropBlock.MAX_AGE) {
				world.setBlockState(p, s.with(FourStageCropBlock.AGE, FourStageCropBlock.MAX_AGE), Block.NOTIFY_LISTENERS); n[0]++;
			} else if (s.isOf(ModBlocks.PEPPERCORN_VINE) && !s.get(PeppercornVineBlock.RIPE)) {
				world.setBlockState(p, s.with(PeppercornVineBlock.RIPE, true), Block.NOTIFY_LISTENERS); n[1]++;
			}
		}
		return n;
	}

	private static int selftest(ServerCommandSource src) {
		List<String> failures = new ArrayList<>();
		int[] checks = {0};
		BiConsumer<Boolean, String> check = (ok, msg) -> { checks[0]++; if (!ok) failures.add(msg); };
		ServerWorld world = src.getServer().getOverworld();
		// right over spawn, so the area is loaded; a little west of where rubies's self test builds
		BlockPos origin = new BlockPos(world.getSpawnPos().getX() - 20, 280, world.getSpawnPos().getZ());
		Box box = new Box(origin).expand(14, 8, 14);
		try {
			// foods
			check.accept(nutrition(ModFoods.CALAMARI) == 5 && nutrition(ModFoods.COOKED_PARROT) == 6, "calamari fills 5, cooked parrot 6");
			check.accept(ModFoods.RAW_PARROT.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size() == 1, "raw parrot may give Hunger");
			int best = foods().stream().filter(i -> i != ModFoods.COLESLAW).mapToInt(EatCommand::nutrition).max().orElse(0);
			check.accept(nutrition(ModFoods.COLESLAW) > best, "coleslaw fills more than any other food (" + nutrition(ModFoods.COLESLAW) + " vs " + best + ")");
			check.accept(ModFoods.COLESLAW.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size() == 1, "coleslaw gives its effects");
			check.accept(ModFoods.ENDERMITE.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size() == 1, "endermite teleports you");
			for (Item[] pair : ModFoods.COOKS) for (var type : List.of(RecipeType.SMELTING, RecipeType.SMOKING, RecipeType.CAMPFIRE_COOKING)) {
				check.accept(cook(world, type, pair[0]).isOf(pair[1]), pair[0] + " cooks into " + pair[1] + " (" + type + ")");
				check.accept(nutrition(pair[1]) > nutrition(pair[0]), pair[1] + " fills more than " + pair[0]);
			}
			// every listed animal's loot table gives its food; dying on fire gives the cooked one
			for (ModFoods.Drop d : ModFoods.DROPS) {
				Entity e = d.type() == EntityType.PLAYER ? net.fabricmc.fabric.api.entity.FakePlayer.get(world) : d.type().create(world, SpawnReason.COMMAND);
				if (e == null) { check.accept(false, "could not create " + d.type()); continue; }
				e.refreshPositionAndAngles(origin, 0, 0);
				int n = loot(world, e, d.item());
				check.accept(n >= d.min() && n <= d.max(), d.type().getUntranslatedName() + " drops " + d.min() + "-" + d.max() + " " + d.item() + ", got " + n);
				if (d.type() != EntityType.PLAYER) e.discard(); // the fake player is shared
			}
			// testifibrisket: villagers and traders plain, every illager brined; not witches or zombie villagers
			for (EntityType<?> type : net.minecraft.registry.Registries.ENTITY_TYPE) {
				Item meat = type == EntityType.VILLAGER || type == EntityType.WANDERING_TRADER ? ModFoods.RAW_TESTIFIBRISKET
					: type.isIn(EntityTypeTags.ILLAGER) ? ModFoods.RAW_BRINED_TESTIFIBRISKET : null;
				List<Item> gives = ModFoods.DROPS.stream().filter(d -> d.type() == type).map(ModFoods.Drop::item)
					.filter(i -> i == ModFoods.RAW_TESTIFIBRISKET || i == ModFoods.RAW_BRINED_TESTIFIBRISKET).toList();
				check.accept(gives.equals(meat == null ? List.of() : List.of(meat)), type + " drops " + (meat == null ? "no testifibrisket" : meat) + ", got " + gives);
			}
			Entity villager = EntityType.VILLAGER.create(world, SpawnReason.COMMAND);
			if (villager != null) {
				villager.refreshPositionAndAngles(origin, 0, 0);
				villager.setOnFireFor(5);
				world.spawnEntity(villager);
				villager.kill(world); // killed outright, since villagers had nothing to drop before
				int cooked = world.getEntitiesByType(EntityType.ITEM, new Box(origin).expand(3), i -> i.getStack().isOf(ModFoods.TESTIFIBRISKET)).stream().mapToInt(i -> i.getStack().getCount()).sum();
				check.accept(cooked >= 1 && cooked <= 2, "a villager that dies burning leaves 1-2 testifibrisket, got " + cooked);
				for (Entity e : world.getOtherEntities(null, new Box(origin).expand(3))) e.discard();
			}
			Entity horse = EntityType.HORSE.create(world, SpawnReason.COMMAND);
			if (horse != null) {
				horse.refreshPositionAndAngles(origin, 0, 0);
				horse.setOnFireFor(5);
				check.accept(loot(world, horse, ModFoods.HORSE_STEAK) >= 1 && loot(world, horse, ModFoods.RAW_HORSE) == 0, "a burning horse drops horse steak");
				horse.discard();
			}

			// brewing: water + honey = mead, water + mead = vinegar; both are drinks, not potions
			var brewing = world.getBrewingRecipeRegistry();
			check.accept(brewing.isValidIngredient(new ItemStack(ModFoods.YEAST)) && !brewing.isValidIngredient(new ItemStack(Items.HONEY_BOTTLE)), "yeast goes in the ingredient slot");
			check.accept(brewing.hasRecipe(new ItemStack(Items.HONEY_BOTTLE), new ItemStack(ModFoods.YEAST)), "a honey bottle has a yeast recipe");
			check.accept(brewing.craft(new ItemStack(ModFoods.YEAST), new ItemStack(Items.HONEY_BOTTLE)).isOf(ModFoods.MEAD), "honey bottle + yeast brews mead");
			check.accept(brewing.craft(new ItemStack(ModFoods.YEAST), new ItemStack(ModFoods.MEAD)).isOf(ModFoods.VINEGAR), "mead + yeast brews vinegar");
			check.accept(!brewing.hasRecipe(new ItemStack(ModFoods.VINEGAR), new ItemStack(ModFoods.YEAST)), "vinegar doesn't brew further");
			check.accept(ModBrewing.isBottle(new ItemStack(Items.HONEY_BOTTLE)) && ModBrewing.isBottle(new ItemStack(ModFoods.MEAD)), "honey and mead fit the bottle slots");
			var stand = new net.minecraft.block.entity.BrewingStandBlockEntity(origin, Blocks.BREWING_STAND.getDefaultState());
			stand.setWorld(world);
			check.accept(stand.isValid(0, new ItemStack(Items.HONEY_BOTTLE)) && stand.isValid(3, new ItemStack(ModFoods.YEAST)), "hoppers can load honey and yeast");
			check.accept(craft(world, Items.SUGAR, Items.BROWN_MUSHROOM).isOf(ModFoods.YEAST) && craft(world, Items.SUGAR, Items.RED_MUSHROOM).isOf(ModFoods.YEAST), "sugar + a mushroom = yeast");
			check.accept(ModFoods.MEAD.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects().size() == 1
				&& ModFoods.MEAD.getMaxCount() == 16 && ModFoods.VINEGAR.getMaxCount() == 16, "mead gives its effects; mead and vinegar stack like honey");
			check.accept(ModFoods.VINEGAR instanceof VinegarItem, "vinegar stings");
			check.accept(effectTicks(ModFoods.RAW_PARROT) == ModFoods.RAW && effectTicks(ModFoods.COOKED_FROG_LEGS) == ModFoods.COOKED, "raw effects last 3 s, cooked 10 s");

			// crafting: oil, mayonnaise, mustard, coleslaw (and the bottles come back)
			// the burr mill synergy replaces the hand oil, mustard and peppercorn-coleslaw recipes with milled ones (and checks that)
			boolean milled = PackCore.isEnabled("syn_eateverything_rubies");
			if (!milled) {
				check.accept(craft(world, Items.PUMPKIN_SEEDS, Items.PUMPKIN_SEEDS, Items.PUMPKIN_SEEDS, Items.GLASS_BOTTLE).isOf(ModFoods.OIL), "3 pumpkin seeds + bottle = oil");
				check.accept(craft(world, Items.MELON_SEEDS, Items.MELON_SEEDS, Items.MELON_SEEDS, Items.GLASS_BOTTLE).isOf(ModFoods.OIL), "3 melon seeds + bottle = oil");
				check.accept(craft(world, ModBlocks.MUSTARD_SEEDS, ModBlocks.MUSTARD_SEEDS, ModBlocks.MUSTARD_SEEDS, Items.GLASS_BOTTLE).isOf(ModFoods.MUSTARD), "3 mustard seeds + bottle = mustard");
			}
			check.accept(craft(world, ModFoods.RAW_BAT, Items.BROWN_MUSHROOM, Items.BOWL).isOf(ModFoods.BAT_SOUP), "raw bat + brown mushroom + bowl = bat soup");
			check.accept(craft(world, Items.EGG, ModFoods.OIL).isOf(ModFoods.MAYONNAISE), "egg + oil = mayonnaise");
			net.minecraft.item.Item pepper = milled
				? net.minecraft.registry.Registries.ITEM.get(net.minecraft.util.Identifier.of("syn_eateverything_rubies", "black_pepper")) : ModFoods.PEPPERCORNS;
			List<ItemStack> slaw = List.of(new ItemStack(ModFoods.CABBAGE), new ItemStack(Items.CARROT), new ItemStack(ModFoods.MAYONNAISE),
				new ItemStack(ModFoods.VINEGAR), new ItemStack(Items.SUGAR), new ItemStack(ModFoods.MUSTARD), new ItemStack(pepper),
				new ItemStack(Items.BOWL), ItemStack.EMPTY);
			CraftingRecipeInput slawIn = CraftingRecipeInput.create(3, 3, slaw);
			var slawRecipe = world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, slawIn, world);
			check.accept(slawRecipe.map(r -> r.value().craft(slawIn, world.getRegistryManager()).isOf(ModFoods.COLESLAW)).orElse(false), "the coleslaw recipe works");
			check.accept(slawRecipe.map(r -> r.value().getRecipeRemainders(slawIn).stream().filter(s -> s.isOf(Items.GLASS_BOTTLE)).count() == 3).orElse(false),
				"coleslaw gives back the mayonnaise, vinegar and mustard bottles");
			List<ItemStack> mead = new ArrayList<>(slaw); mead.set(3, new ItemStack(ModFoods.MEAD));
			check.accept(world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, CraftingRecipeInput.create(3, 3, mead), world).isEmpty(), "coleslaw needs vinegar, not mead");

			// plants: crops, wild plants and vines drop what they should
			BlockPos ground = origin.down();
			world.setBlockState(ground, Blocks.FARMLAND.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(count(drops(world, origin, ModBlocks.MUSTARD_CROP.getDefaultState().with(FourStageCropBlock.AGE, 3)), ModBlocks.MUSTARD_SEEDS) >= 1,
				"ripe mustard drops mustard seeds");
			check.accept(count(drops(world, origin, ModBlocks.CABBAGE_CROP.getDefaultState().with(FourStageCropBlock.AGE, 3)), ModFoods.CABBAGE) == 1,
				"ripe cabbage drops a cabbage");
			check.accept(count(drops(world, origin, ModBlocks.CABBAGE_CROP.getDefaultState()), ModFoods.CABBAGE) == 0
				&& count(drops(world, origin, ModBlocks.CABBAGE_CROP.getDefaultState()), ModBlocks.CABBAGE_SEEDS) == 1, "unripe cabbage drops just its seed");
			world.setBlockState(ground, Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(count(drops(world, origin, ModBlocks.WILD_MUSTARD.getDefaultState()), ModBlocks.MUSTARD_SEEDS) >= 1, "wild mustard drops mustard seeds");
			check.accept(count(drops(world, origin, ModBlocks.WILD_CABBAGE.getDefaultState()), ModBlocks.CABBAGE_SEEDS) >= 1, "wild cabbage drops cabbage seeds");
			BlockState vine = ModBlocks.PEPPERCORN_VINE.getDefaultState().with(VineBlock.NORTH, true);
			check.accept(count(drops(world, origin, vine.with(PeppercornVineBlock.RIPE, true)), ModFoods.PEPPERCORNS) >= 1, "a ripe peppercorn vine drops peppercorns");
			check.accept(drops(world, origin, vine).isEmpty(), "an unripe peppercorn vine drops nothing without shears");
			world.setBlockState(origin.north(), Blocks.JUNGLE_LOG.getDefaultState(), Block.NOTIFY_LISTENERS);
			world.setBlockState(origin, vine.with(PeppercornVineBlock.RIPE, true), Block.NOTIFY_LISTENERS);
			PeppercornVineBlock.pick(world, origin, world.getBlockState(origin), null);
			check.accept(!world.getBlockState(origin).get(PeppercornVineBlock.RIPE), "picking a vine makes it unripe");
			check.accept(world.getEntitiesByType(EntityType.ITEM, new Box(origin).expand(2), i -> i.getStack().isOf(ModFoods.PEPPERCORNS)).size() == 1, "picking drops peppercorns");
			check.accept(((PeppercornVineBlock) ModBlocks.PEPPERCORN_VINE).isFertilizable(world, origin, world.getBlockState(origin)), "bone meal can ripen a vine");
			check.accept(world.getBlockState(origin).isIn(net.minecraft.registry.tag.BlockTags.CLIMBABLE), "peppercorn vines are climbable");

			// world generation: the features exist and place their plants
			for (BlockPos p : BlockPos.iterate(origin.add(-8, -2, -8), origin.add(8, 6, 8))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
			for (BlockPos p : BlockPos.iterate(origin.add(-8, -1, -8), origin.add(8, -1, 8))) world.setBlockState(p, Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
			check.accept(growPatch(world, "wild_mustard", origin) && countBlocks(world, origin, ModBlocks.WILD_MUSTARD) > 0, "the wild mustard patch grows on grass");
			for (BlockPos p : BlockPos.iterate(origin.add(-8, 0, -8), origin.add(8, 6, 8))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS); // fresh ground: the mustard can fill every spot the cabbage tries
			check.accept(growPatch(world, "wild_cabbage", origin) && countBlocks(world, origin, ModBlocks.WILD_CABBAGE) > 0, "the wild cabbage patch grows on grass");
			for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) if ((dx + dz) % 2 == 0)
				for (int y = 0; y < 6; y++) world.setBlockState(origin.add(dx, y, dz), Blocks.JUNGLE_LOG.getDefaultState(), Block.NOTIFY_LISTENERS);
			boolean vines = false; // one go tries six random columns, and half of these are solid log
			for (int go = 0; go < 10 && !vines; go++) vines = feature(world, "peppercorn_vines", origin.up(6));
			check.accept(vines && countBlocks(world, origin, ModBlocks.PEPPERCORN_VINE) > 0, "peppercorn vines hang off trees");
			var placed = world.getRegistryManager().getOrThrow(RegistryKeys.PLACED_FEATURE);
			check.accept(placed.contains(ModWorld.WILD_MUSTARD) && placed.contains(ModWorld.WILD_CABBAGE) && placed.contains(ModWorld.PEPPERCORN_VINE), "placed features are registered");
			for (TriConsumer extra : EXTRA_CHECKS) extra.run(world, origin, check);
		} catch (RuntimeException ex) {
			EatEverything.LOGGER.error("selftest threw", ex);
			failures.add("threw " + ex);
		} finally {
			for (Entity e : world.getOtherEntities(null, box)) e.discard();
			for (BlockPos p : BlockPos.iterate(origin.add(-12, -3, -12), origin.add(12, 8, 12))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			for (Entity e : world.getOtherEntities(null, box)) e.discard();
		}
		String result = failures.isEmpty() ? "EAT_SELFTEST PASS (" + checks[0] + " checks)" : "EAT_SELFTEST FAIL: " + String.join("; ", failures);
		EatEverything.LOGGER.info(result);
		src.sendFeedback(() -> Text.literal(result), false);
		return failures.isEmpty() ? 1 : 0;
	}

	private static List<Item> foods() { return ModFoods.ALL.stream().filter(i -> i.getComponents().contains(DataComponentTypes.FOOD)).toList(); }

	/** How long the first effect a food can give lasts. */
	private static int effectTicks(Item item) {
		var effects = item.getComponents().get(DataComponentTypes.CONSUMABLE).onConsumeEffects();
		return effects.isEmpty() || !(effects.getFirst() instanceof net.minecraft.item.consume.ApplyEffectsConsumeEffect a) ? -1 : a.effects().getFirst().getDuration();
	}

	private static int nutrition(Item item) {
		var food = item.getComponents().get(DataComponentTypes.FOOD);
		return food == null ? 0 : food.nutrition();
	}

	private static ItemStack cook(ServerWorld world, RecipeType<? extends net.minecraft.recipe.AbstractCookingRecipe> type, Item raw) {
		SingleStackRecipeInput in = new SingleStackRecipeInput(new ItemStack(raw));
		return world.getRecipeManager().getFirstMatch(type, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	private static ItemStack craft(ServerWorld world, net.minecraft.item.ItemConvertible... items) {
		List<ItemStack> stacks = new ArrayList<>();
		for (var i : items) stacks.add(new ItemStack(i));
		while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
		CraftingRecipeInput in = CraftingRecipeInput.create(3, 3, stacks);
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, in, world).map(r -> r.value().craft(in, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	/** How many of {@code item} one roll of the entity's loot table gives, as if it was just killed. */
	private static int loot(ServerWorld world, Entity e, Item item) {
		var key = e.getLootTableKey();
		if (key.isEmpty()) return -1;
		LootWorldContext ctx = new LootWorldContext.Builder(world).add(LootContextParameters.THIS_ENTITY, e).add(LootContextParameters.ORIGIN, e.getPos())
			.add(LootContextParameters.DAMAGE_SOURCE, world.getDamageSources().generic()).build(LootContextTypes.ENTITY);
		return count(world.getServer().getReloadableRegistries().getLootTable(key.get()).generateLoot(ctx), item);
	}

	private static List<ItemStack> drops(ServerWorld world, BlockPos pos, BlockState state) {
		return Block.getDroppedStacks(state, world, pos, null);
	}

	private static int count(List<ItemStack> stacks, Item item) {
		return stacks.stream().filter(s -> s.isOf(item)).mapToInt(ItemStack::getCount).sum();
	}

	/** One wild patch in about fifty comes out empty by chance, so grow four. */
	private static boolean growPatch(ServerWorld world, String id, BlockPos origin) {
		boolean grew = false;
		for (int i = 0; i < 4; i++) grew |= feature(world, id, origin);
		return grew;
	}

	private static boolean feature(ServerWorld world, String name, BlockPos at) {
		ConfiguredFeature<?, ?> f = world.getRegistryManager().getOrThrow(RegistryKeys.CONFIGURED_FEATURE).get(ModWorld.configured(name));
		return f != null && f.generate(world, world.getChunkManager().getChunkGenerator(), world.getRandom(), at);
	}

	private static int countBlocks(ServerWorld world, BlockPos center, Block block) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(center.add(-8, -2, -8), center.add(8, 8, 8))) if (world.getBlockState(p).isOf(block)) n++;
		return n;
	}

	private EatCommand() {}
}
