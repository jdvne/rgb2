package org.devines.briars.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.ShapeContext;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.MovementType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.briars.Briar;
import org.devines.briars.Briars;
import org.devines.briars.BriarsCommand;
import org.devines.briars.CactusThorns;
import org.devines.briars.CrownOfThorns;
import org.devines.briars.Harvest;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.BriarPatchBlock;
import org.devines.briars.block.KudzuBlock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The self-test's part for harvested briars (issues #61 and #62): cutting them, the bald cactus, the briar patch, the crown of thorns and Thornproof. */
public final class ThornItemChecks {
	public static void run(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		FakePlayer player = FakePlayer.get(world);
		ItemStack held = player.getMainHandStack();
		try {
			BriarsCommand.clear(world, origin, 10);
			BriarsCommand.floor(world, origin, 10, Blocks.GRASS_BLOCK);
			plants(world, origin, player, check);
			cactus(world, origin, player, check);
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			patch(world, origin, check);
			crown(world, origin, check);
			thornproof(world, origin, check);
			scenes(world, origin.up(2), check);
		} finally {
			player.setStackInHand(Hand.MAIN_HAND, held);
			for (Entity e : world.getOtherEntities(null, new Box(origin).expand(12))) if (!e.isPlayer()) e.discard();
		}
		check.accept(BriarsCommand.craft(world, ModBlocks.BRIAR, ModBlocks.BRIAR, ModBlocks.BRIAR, ModBlocks.BRIAR, Items.AIR, ModBlocks.BRIAR).isOf(ModBlocks.CROWN_OF_THORNS),
			"5 briars in a helmet's shape make a crown of thorns");
		check.accept(BriarsCommand.craft(world, ModBlocks.BRIAR, ModBlocks.BRIAR, ModBlocks.BRIAR).isOf(ModBlocks.BRIAR_PATCH_ITEM), "3 briars in a row make briar patches");
	}

	/** The /briars commands' setups come out whole: nothing in them falls, breaks or is destroyed as they are built. */
	private static void scenes(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		BlockPos start = origin.south(7); // the scenes are at most 12 deep, toward north
		ThornItemsCommand.cacti(world, start, Direction.NORTH);
		int bald = count(world, origin, s -> s.isOf(Blocks.CACTUS) && !s.get(CactusThorns.THORNS)), all = count(world, origin, s -> s.isOf(Blocks.CACTUS));
		check.accept(all == 8 && bald == 2, "the cactus row has 8 blocks, 2 bald, got " + all + " and " + bald);
		ThornItemsCommand.gauntlet(world, start, Direction.NORTH);
		int thorny = count(world, origin, s -> Harvest.isThorny(s) || s.isOf(Blocks.SWEET_BERRY_BUSH) || s.isOf(ModBlocks.BRIAR_PATCH));
		check.accept(thorny == 7 * 3 + 2, "the Thornproof path has 23 thorny blocks, got " + thorny);
		ThornItemsCommand.strewn(world, start, Direction.NORTH);
		int patches = count(world, origin, s -> s.isOf(ModBlocks.BRIAR_PATCH));
		check.accept(patches == 4 + 18, "22 blocks are strewn with briar patches, got " + patches);
		ThornItemsCommand.pond(world, start, Direction.NORTH);
		int water = count(world, origin, s -> s.isOf(Blocks.WATER));
		KudzuBlock.fastForward(world, origin, 8, 20);
		check.accept(water == 7 * 11 * 2 && count(world, origin, s -> s.isOf(Blocks.WATER)) == water, "the pond is whole and stays so, had " + water + " blocks of water");
		ThornItemsCommand.hedge(world, start, Direction.NORTH);
		int cows = world.getEntitiesByType(EntityType.COW, new Box(origin).expand(8), e -> true).size();
		check.accept(cows == 3, "the hedge has 3 cows behind it, got " + cows);
		BriarsCommand.clear(world, origin.down(2), 10);
		for (BlockPos p : BlockPos.iterate(origin.add(-8, -3, -8), origin.add(8, 6, 8))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private static int count(ServerWorld world, BlockPos origin, Predicate<BlockState> what) {
		int n = 0;
		for (BlockPos p : BlockPos.iterate(origin.add(-8, -3, -8), origin.add(8, 6, 8))) if (what.test(world.getBlockState(p))) n++;
		return n;
	}

	private static ActionResult use(ServerWorld world, FakePlayer player, BlockPos pos) {
		return Harvest.use(player, world, Hand.MAIN_HAND, new BlockHitResult(Vec3d.ofCenter(pos), Direction.SOUTH, pos, false));
	}

	/** Takes the {@code item}s lying around {@code pos}; returns how many. */
	private static int take(ServerWorld world, BlockPos pos, Item item) {
		int n = 0;
		for (ItemEntity e : world.getEntitiesByType(EntityType.ITEM, new Box(pos).expand(2), e -> e.getStack().isOf(item))) {
			n += e.getStack().getCount();
			e.discard();
		}
		return n;
	}

	private static boolean harvestSize(int n) { return n >= Thorns.HARVEST_MIN && n <= Thorns.HARVEST_MAX; }

	private static void plants(ServerWorld world, BlockPos origin, FakePlayer player, BiConsumer<Boolean, String> check) {
		List<BlockState> plants = new ArrayList<>(List.of(ModBlocks.THISTLE.getDefaultState()));
		for (Briar b : Briar.values()) for (int age : new int[] {0, 3}) plants.add(ModBlocks.bush(b).getDefaultState().with(BriarBushBlock.AGE, age));
		for (BlockState plant : plants) {
			world.setBlockState(origin, plant, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
			check.accept(use(world, player, origin) == ActionResult.PASS && world.getBlockState(origin).equals(plant), "only an axe harvests " + plant);
			ItemStack axe = new ItemStack(Items.IRON_AXE);
			player.setStackInHand(Hand.MAIN_HAND, axe);
			check.accept(use(world, player, origin).isAccepted() && world.getBlockState(origin).isAir(), "an axe cuts down " + plant);
			int briars = take(world, origin, ModBlocks.BRIAR);
			check.accept(harvestSize(briars) && axe.getDamage() == 1, plant + " gives 1 to 3 briars for one use of the axe, gave " + briars + " for " + axe.getDamage());
			if (plant.getBlock() instanceof BriarBushBlock bush) {
				int berries = take(world, origin, ModBlocks.berry(bush.briar));
				check.accept(berries > 0 == (plant.get(BriarBushBlock.AGE) == 3), "cutting " + plant + " drops the berries it had, " + berries);
			}
		}
	}

	private static void cactus(ServerWorld world, BlockPos origin, FakePlayer player, BiConsumer<Boolean, String> check) {
		BlockState thorned = Blocks.CACTUS.getDefaultState(), bald = thorned.with(CactusThorns.THORNS, false);
		check.accept(thorned.get(CactusThorns.THORNS), "a new cactus has thorns");
		world.setBlockState(origin.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_LISTENERS);
		for (int y = 0; y < 3; y++) world.setBlockState(origin.up(y), thorned.with(CactusBlock.AGE, 9), Block.NOTIFY_LISTENERS);

		// the middle one loses its thorns, and the others don't
		BlockPos middle = origin.up();
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
		check.accept(use(world, player, middle).isAccepted() && world.getBlockState(middle).equals(bald), "an axe takes a cactus's thorns off, got " + world.getBlockState(middle));
		int briars = take(world, middle, ModBlocks.BRIAR);
		check.accept(harvestSize(briars) && player.getMainHandStack().getDamage() == 1, "that gives 1 to 3 briars for one use of the axe, gave " + briars);
		check.accept(use(world, player, middle) == ActionResult.PASS && take(world, middle, ModBlocks.BRIAR) == 0, "a bald cactus has no more to give");
		check.accept(world.getBlockState(origin).get(CactusThorns.THORNS) && world.getBlockState(origin.up(2)).get(CactusThorns.THORNS), "the cactus above and below keep theirs");

		// touching
		check.accept(touch(world, middle) == 0 && touch(world, origin) > 0, "a bald cactus doesn't hurt, one with thorns does");
		ItemEntity item = new ItemEntity(world, middle.getX(), middle.getY(), middle.getZ(), new ItemStack(Items.DIRT));
		world.getBlockState(middle).onEntityCollision(world, middle, item);
		check.accept(!item.isRemoved(), "a bald cactus doesn't destroy items");

		// still a cactus
		for (int y = 0; y < 3; y++) world.setBlockState(origin.up(y), bald, Block.NOTIFY_LISTENERS);
		check.accept(world.getBlockState(origin.up(2)).canPlaceAt(world, origin.up(2)) && thorned.canPlaceAt(world, origin.up(2)) && thorned.canPlaceAt(world, origin.up(3)),
			"cactus stands on bald cactus");
		check.accept(bald.getCollisionShape(world, origin, ShapeContext.absent()).equals(thorned.getCollisionShape(world, origin, ShapeContext.absent())), "a bald cactus is as solid");
		check.accept(Block.getDroppedStacks(bald, world, origin, null).stream().anyMatch(s -> s.isOf(Items.CACTUS)), "a bald cactus drops a cactus");
		world.setBlockState(origin.east(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		check.accept(!bald.canPlaceAt(world, origin), "a block beside it breaks a bald cactus too");
		world.setBlockState(origin.east(), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);

		// the thorns come back after as many random ticks as a cactus takes to grow a block, wherever it is in the column; growing goes on
		for (int height = 1; height <= 3; height++) {
			for (int y = 0; y < 4; y++) world.setBlockState(origin.up(y), y < height ? bald : Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			ticks(world, origin, height, CactusBlock.MAX_AGE);
			for (int y = 0; y < height; y++) check.accept(!world.getBlockState(origin.up(y)).get(CactusThorns.THORNS), "no thorns yet one tick early, block " + y + " of " + height);
			check.accept(!world.getBlockState(origin.up(height)).isOf(Blocks.CACTUS), "nor has it grown, at height " + height);
			ticks(world, origin, height, 1);
			for (int y = 0; y < height; y++) check.accept(world.getBlockState(origin.up(y)).equals(thorned), "thorns are back when a cactus would grow, block " + y + " of " + height
				+ ": " + world.getBlockState(origin.up(y)));
			check.accept(world.getBlockState(origin.up(height)).isOf(Blocks.CACTUS) == height < 3, "a bald cactus grows as any other, from height " + height);
		}
		for (int y = 3; y >= 0; y--) world.setBlockState(origin.up(y), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	private static void ticks(ServerWorld world, BlockPos foot, int height, int n) {
		for (int i = 0; i < n; i++) for (int y = 0; y < height; y++) world.getBlockState(foot.up(y)).randomTick(world, foot.up(y), world.getRandom());
	}

	private static float touch(ServerWorld world, BlockPos pos) {
		MobEntity cow = mob(world, EntityType.COW, pos);
		world.getBlockState(pos).onEntityCollision(world, pos, cow);
		return cow.getMaxHealth() - cow.getHealth();
	}

	/** Not in the world: only its own ticks and collisions, when a check asks for them. */
	private static MobEntity mob(ServerWorld world, EntityType<? extends MobEntity> type, BlockPos pos) {
		MobEntity mob = type.create(world, SpawnReason.COMMAND);
		mob.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
		return mob;
	}

	private static void patch(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		BlockState patch = ModBlocks.BRIAR_PATCH.getDefaultState();
		check.accept(patch.canPlaceAt(world, origin), "a briar patch lies on grass");
		world.setBlockState(origin.down(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		check.accept(patch.canPlaceAt(world, origin), "and on stone");
		world.setBlockState(origin.down(), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		check.accept(!patch.canPlaceAt(world, origin), "but not on nothing");
		world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
		for (int n = 1; n <= 4; n++) {
			int got = Block.getDroppedStacks(patch.with(BriarPatchBlock.FLOWER_AMOUNT, n), world, origin, null).stream().mapToInt(ItemStack::getCount).sum();
			check.accept(got == n, n + " pieces of briar patch drop as many, got " + got);
		}
		world.setBlockState(origin, patch.with(BriarPatchBlock.FLOWER_AMOUNT, 4), Block.NOTIFY_LISTENERS);
		float over = cross(world, origin, 0), above = cross(world, origin, 0.5);
		check.accept(over == Thorns.PATCH_DAMAGE && above == 0, "walking over a briar patch does " + Thorns.PATCH_DAMAGE + ", did " + over + "; passing half a block over it nothing, did " + above);
		check.accept(Thorns.PATCH_DAMAGE > Math.max(Thorns.WALK_DAMAGE, Thorns.THISTLE_DAMAGE), "a briar patch hurts more than any plant");
		world.setBlockState(origin, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	/** What it costs a cow to take a step across the block at {@code pos}, its feet {@code up} over the floor. */
	private static float cross(ServerWorld world, BlockPos pos, double up) {
		MobEntity cow = mob(world, EntityType.COW, pos);
		cow.setNoGravity(true);
		cow.refreshPositionAndAngles(pos.getX() + 0.4, pos.getY() + up, pos.getZ() + 0.5, 0, 0);
		cow.move(MovementType.SELF, new Vec3d(0.2, 0, 0));
		cow.tickBlockCollision();
		return cow.getMaxHealth() - cow.getHealth();
	}

	private static void crown(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		ItemStack crown = new ItemStack(ModBlocks.CROWN_OF_THORNS);
		var equippable = crown.get(DataComponentTypes.EQUIPPABLE);
		check.accept(equippable != null && equippable.slot() == EquipmentSlot.HEAD, "a crown of thorns goes on the head");
		check.accept(crown.canRepairWith(new ItemStack(ModBlocks.BRIAR)), "briars repair the crown");

		// it pricks: about once in CROWN_PRICK_CHANCE ticks, half a heart, whatever armor there is; and only on a head
		MobEntity husk = mob(world, EntityType.HUSK, origin);
		husk.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.NETHERITE_CHESTPLATE));
		husk.equipStack(EquipmentSlot.MAINHAND, crown.copy());
		check.accept(pricks(world, husk, 10, check) == 0, "a crown in the hand doesn't prick");
		husk.equipStack(EquipmentSlot.HEAD, crown.copy());
		int n = pricks(world, husk, 40, check);
		check.accept(n >= 15 && n <= 80, "a crown pricks its wearer about once in " + Thorns.CROWN_PRICK_CHANCE + " ticks, did " + n + " times in 40 of those");

		// it strikes back as Thorns does, on its own
		MobEntity cow = mob(world, EntityType.COW, origin.east());
		int hits = 200, struck = 0;
		for (int i = 0; i < hits; i++) {
			cow.setHealth(cow.getMaxHealth());
			cow.timeUntilRegen = 0;
			husk.getEquippedStack(EquipmentSlot.HEAD).setDamage(0);
			EnchantmentHelper.onTargetDamaged(world, husk, world.getDamageSources().mobAttack(cow));
			if (cow.getHealth() < cow.getMaxHealth()) struck++;
		}
		int percent = 100 * struck / hits, want = 15 * Thorns.CROWN_THORNS_LEVEL;
		check.accept(Math.abs(percent - want) <= 15, "a crown strikes back at " + want + "% of attackers, at " + percent + "%");
		check.accept(cow.getRecentDamageSource() != null && cow.getRecentDamageSource().isOf(DamageTypes.THORNS), "...with Thorns damage");
	}

	private static void thornproof(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		RegistryEntry<Enchantment> thornproof = CrownOfThorns.enchantment(world, Briars.THORNPROOF);
		check.accept(thornproof != null, "Thornproof is registered");
		if (thornproof == null) return;
		check.accept(thornproof.value().getMaxLevel() == 1, "Thornproof has one level");
		for (var way : List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.TRADEABLE, EnchantmentTags.ON_RANDOM_LOOT))
			check.accept(thornproof.isIn(way), "Thornproof can be had by " + way.id());
		for (Item item : List.of(Items.DIAMOND_BOOTS, Items.LEATHER_LEGGINGS, Items.BOOK, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE)) {
			boolean wanted = item != Items.DIAMOND_HELMET && item != Items.DIAMOND_CHESTPLATE;
			boolean offered = EnchantmentHelper.getPossibleEntries(20, new ItemStack(item), Stream.of(thornproof)).size() == 1;
			check.accept(offered == wanted, "an enchanting table " + (wanted ? "offers" : "doesn't offer") + " Thornproof on " + item);
		}

		var sources = world.getDamageSources();
		for (Item armor : new Item[] {Items.IRON_BOOTS, Items.IRON_LEGGINGS, null}) {
			boolean safe = armor != null;
			String who = safe ? "in Thornproof " + armor : "without Thornproof";
			for (DamageSource prick : List.of(sources.create(Briars.BRIAR), sources.create(Briars.CROWN), sources.cactus(), sources.sweetBerryBush()))
				check.accept(proofed(world, origin, armor, thornproof).damage(world, prick, 1) != safe, prick.getName() + (safe ? " does nothing " : " hurts ") + who);
			for (DamageSource other : List.of(sources.create(Briars.BRIAR_BERRY), sources.generic(), sources.fall()))
				check.accept(proofed(world, origin, armor, thornproof).damage(world, other, 5), other.getName() + " still hurts " + who);
			world.setBlockState(origin, ModBlocks.BRIAR_PATCH.getDefaultState().with(BriarPatchBlock.FLOWER_AMOUNT, 4), Block.NOTIFY_LISTENERS);
			LivingEntity walker = proofed(world, origin, armor, thornproof);
			walker.move(MovementType.SELF, new Vec3d(0.2, 0, 0));
			walker.tickBlockCollision();
			check.accept(walker.getHealth() == walker.getMaxHealth() == safe, "walking over a briar patch " + who + " leaves " + walker.getHealth() + " health");
			world.setBlockState(origin, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
	}

	/** A husk wearing {@code armor} with Thornproof, or nothing if null. */
	private static MobEntity proofed(ServerWorld world, BlockPos origin, Item armor, RegistryEntry<Enchantment> thornproof) {
		MobEntity husk = mob(world, EntityType.HUSK, origin);
		if (armor == null) return husk;
		ItemStack stack = new ItemStack(armor);
		stack.addEnchantment(thornproof, 1);
		husk.equipStack(stack.get(DataComponentTypes.EQUIPPABLE).slot(), stack);
		return husk;
	}

	/** Runs the crown's ticks for {@code rounds} times {@link Thorns#CROWN_PRICK_CHANCE}; returns how often it pricked. */
	private static int pricks(ServerWorld world, LivingEntity who, int rounds, BiConsumer<Boolean, String> check) {
		int n = 0;
		for (int i = 0; i < rounds * Thorns.CROWN_PRICK_CHANCE; i++) {
			who.timeUntilRegen = 0;
			CrownOfThorns.tick(world, who);
			float lost = who.getMaxHealth() - who.getHealth();
			if (lost == 0) continue;
			if (n++ == 0) check.accept(lost == Thorns.CROWN_PRICK_DAMAGE, "a crown's prick does " + Thorns.CROWN_PRICK_DAMAGE + ", did " + lost);
			who.setHealth(who.getMaxHealth());
		}
		return n;
	}

	private ThornItemChecks() {}
}
