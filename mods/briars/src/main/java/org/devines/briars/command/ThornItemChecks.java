package org.devines.briars.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CactusBlock;
import net.minecraft.block.ComposterBlock;
import net.minecraft.block.PistonBlock;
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
import net.minecraft.entity.ai.pathing.LandPathNodeMaker;
import net.minecraft.entity.ai.pathing.PathNodeType;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.AutomaticItemPlacementContext;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.EnchantmentTags;
import net.minecraft.registry.tag.ItemTags;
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
import org.devines.briars.Bushwhacker;
import org.devines.briars.CrownOfThorns;
import org.devines.briars.Harvest;
import org.devines.briars.ModBlocks;
import org.devines.briars.Thorns;
import org.devines.briars.block.BriarBushBlock;
import org.devines.briars.block.BriarPatchBlock;
import org.devines.briars.block.KudzuBlock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

/** The self-test's part for harvested briars (issues #61 and #62): cutting them, the dethorned cactus, the briar patch, the crown of thorns and Bushwhacker. */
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
			bushwhacker(world, origin, check);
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
		int bald = count(world, origin, s -> s.isOf(ModBlocks.DETHORNED_CACTUS)), cacti = count(world, origin, s -> s.isOf(Blocks.CACTUS));
		check.accept(cacti == 6 && bald == 2, "the cactus row has 6 cactus and 2 dethorned, got " + cacti + " and " + bald);
		ThornItemsCommand.gauntlet(world, start, Direction.NORTH);
		int thorny = count(world, origin, s -> Harvest.isThorny(s) || s.isOf(Blocks.SWEET_BERRY_BUSH) || s.isOf(ModBlocks.BRIAR_PATCH));
		check.accept(thorny == 7 * 3 + 2, "the Bushwhacker path has 23 thorny blocks, got " + thorny);
		int kudzu = count(world, origin, KudzuBlock::isKudzu);
		check.accept(kudzu == 9, "...and 9 of kudzu, got " + kudzu);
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
		BlockState thorned = Blocks.CACTUS.getDefaultState(), bald = ModBlocks.DETHORNED_CACTUS.getDefaultState();
		check.accept(thorned.getProperties().size() == 1, "vanilla's cactus is plain: " + thorned);
		column(world, origin, thorned.with(CactusBlock.AGE, 9), thorned.with(CactusBlock.AGE, 9), thorned.with(CactusBlock.AGE, 9));

		// the middle one loses its thorns, and the others don't
		BlockPos middle = origin.up();
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
		check.accept(use(world, player, middle).isAccepted() && world.getBlockState(middle).equals(bald), "an axe makes a cactus a dethorned one, age 0, got " + world.getBlockState(middle));
		int briars = take(world, middle, ModBlocks.BRIAR);
		check.accept(harvestSize(briars) && player.getMainHandStack().getDamage() == 1, "that gives 1 to 3 briars for one use of the axe, gave " + briars);
		check.accept(use(world, player, middle) == ActionResult.PASS && world.getBlockState(middle).equals(bald) && take(world, middle, ModBlocks.BRIAR) == 0
			&& player.getMainHandStack().getDamage() == 1, "an axe does nothing to a dethorned cactus");
		check.accept(world.getBlockState(origin).isOf(Blocks.CACTUS) && world.getBlockState(origin.up(2)).isOf(Blocks.CACTUS), "the cactus above and below keep their thorns");

		// touching
		check.accept(touch(world, middle) == 0 && touch(world, origin) > 0, "a dethorned cactus doesn't hurt, one with thorns does");
		ItemEntity item = new ItemEntity(world, middle.getX(), middle.getY(), middle.getZ(), new ItemStack(Items.DIRT));
		world.getBlockState(middle).onEntityCollision(world, middle, item);
		check.accept(!item.isRemoved(), "a dethorned cactus doesn't destroy items");
		MobEntity cow = mob(world, EntityType.COW, origin.south());
		world.getPathNodeTypeCache().invalidate(middle); // the game does so itself, but not in a chunk that isn't ticking
		check.accept(LandPathNodeMaker.getLandNodeType(cow, middle) == PathNodeType.BLOCKED, "mobs take a dethorned cactus for a plain obstacle, "
			+ LandPathNodeMaker.getLandNodeType(cow, middle));

		// otherwise a cactus, to everything that asks
		check.accept(bald.getCollisionShape(world, origin, ShapeContext.absent()).equals(thorned.getCollisionShape(world, origin, ShapeContext.absent()))
			&& bald.getOutlineShape(world, origin).equals(thorned.getOutlineShape(world, origin)), "a dethorned cactus has a cactus's shape");
		check.accept(bald.getHardness(world, origin) == thorned.getHardness(world, origin) && bald.getSoundGroup() == thorned.getSoundGroup()
			&& bald.getPistonBehavior() == thorned.getPistonBehavior() && bald.isBurnable() == thorned.isBurnable()
			&& bald.getMapColor(world, origin) == thorned.getMapColor(world, origin), "a dethorned cactus breaks, sounds, burns and is pushed as a cactus");
		check.accept(thorned.streamTags().allMatch(bald::isIn), "a dethorned cactus has a cactus's block tags");
		ItemStack one = new ItemStack(ModBlocks.DETHORNED_CACTUS_ITEM);
		check.accept(new ItemStack(Items.CACTUS).streamTags().allMatch(one::isIn) && one.isIn(ItemTags.CAMEL_FOOD), "a dethorned cactus has a cactus's item tags, camel food too: " + new ItemStack(Items.CACTUS).streamTags().toList() + " " + one.streamTags().toList());
		check.accept(ComposterBlock.ITEM_TO_LEVEL_INCREASE_CHANCE.getFloat(one.getItem()) == ComposterBlock.ITEM_TO_LEVEL_INCREASE_CHANCE.getFloat(Items.CACTUS),
			"a dethorned cactus composts as a cactus");
		check.accept(BriarsCommand.cook(world, RecipeType.SMELTING, one.getItem()).isOf(Items.GREEN_DYE), "a dethorned cactus smelts into green dye");
		check.accept(bald.getPickStack(world, origin, false).isOf(one.getItem()), "picking a dethorned cactus gives one");

		// every way it can break gives the dethorned item and no other
		column(world, origin, bald, thorned);
		world.breakBlock(origin, true, player);
		dropsOnlyItself(world, origin, "broken by hand", check);
		world.getBlockState(origin.up()).scheduledTick(world, origin.up(), world.random);
		check.accept(world.getBlockState(origin.up()).isAir() && take(world, origin.up(), Items.CACTUS) == 1, "the cactus that stood on it falls, as a cactus");
		column(world, origin, thorned, bald);
		world.setBlockState(origin, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		world.getBlockState(origin.up()).scheduledTick(world, origin.up(), world.random);
		dropsOnlyItself(world, origin.up(), "without support", check);
		column(world, origin, bald);
		world.setBlockState(origin.east(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		world.getBlockState(origin).scheduledTick(world, origin, world.random);
		dropsOnlyItself(world, origin, "with a neighbor", check);
		column(world, origin, bald);
		world.setBlockState(origin.east(), Blocks.PISTON.getDefaultState().with(PistonBlock.FACING, Direction.WEST), Block.NOTIFY_LISTENERS);
		world.setBlockState(origin.east(2), Blocks.REDSTONE_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
		boolean pushed = world.getBlockState(origin.east()).onSyncedBlockEvent(world, origin.east(), 0, Direction.WEST.getId());
		check.accept(pushed && !world.getBlockState(origin).isOf(ModBlocks.DETHORNED_CACTUS), "a piston pushes into it");
		for (BlockPos p : List.of(origin, origin.east(2), origin.east())) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		dropsOnlyItself(world, origin, "pushed by a piston", check);

		// placing it again starts from zero, so breaking and placing never beats waiting: a stone on top keeps the cactus from growing
		column(world, origin, bald.with(CactusBlock.AGE, CactusBlock.MAX_AGE));
		world.breakBlock(origin, true, player);
		check.accept(take(world, origin, one.getItem()) == 1 && place(world, origin) && world.getBlockState(origin).equals(bald), "placed again it is dethorned, and starts over: " + world.getBlockState(origin));
		int[] cuts = new int[3];
		for (int way = 0; way < cuts.length; way++) { // 0 waits, 1 breaks and places it every tick, 2 now and then
			column(world, origin, thorned, Blocks.STONE.getDefaultState());
			for (int tick = 0; tick < 3 * (CactusBlock.MAX_AGE + 1); tick++) {
				if (world.getBlockState(origin).isOf(Blocks.CACTUS)) {
					player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
					use(world, player, origin);
					if (take(world, origin, ModBlocks.BRIAR) > 0) cuts[way]++;
				}
				if (way == 1 || way == 2 && tick % 20 == 7) {
					world.breakBlock(origin, true, player);
					place(world, origin);
				}
				ticks(world, origin, 1, 1);
			}
		}
		check.accept(cuts[0] == 3 && cuts[1] == 1 && cuts[2] <= cuts[0], "breaking and placing gives no more briars than waiting: " + Arrays.toString(cuts) + " cuts in 48 ticks");
		take(world, origin, one.getItem());

		// the thorns come back after as many random ticks as a cactus takes to grow a block, wherever it is in the column; growing goes on
		for (int height = 1; height <= 3; height++) {
			column(world, origin, Collections.nCopies(height, bald).toArray(BlockState[]::new));
			ticks(world, origin, height, CactusBlock.MAX_AGE);
			for (int y = 0; y < height; y++) check.accept(world.getBlockState(origin.up(y)).isOf(ModBlocks.DETHORNED_CACTUS), "no thorns yet one tick early, block " + y + " of " + height);
			check.accept(world.getBlockState(origin.up(height)).isAir(), "nor has it grown, at height " + height);
			ticks(world, origin, height, 1);
			for (int y = 0; y < height; y++) check.accept(world.getBlockState(origin.up(y)).equals(thorned), "it is a cactus again when one would grow, age 0, block " + y + " of " + height
				+ ": " + world.getBlockState(origin.up(y)));
			check.accept(world.getBlockState(origin.up(height)).isOf(Blocks.CACTUS) == height < 3, "a dethorned cactus grows as any other, from height " + height);
		}

		// any mix is one column: it stands, and its top grows to three high and no further
		for (int height = 1; height <= 3; height++) for (int mix = 0; mix < 1 << height; mix++) {
			BlockState[] blocks = new BlockState[height];
			for (int y = 0; y < height; y++) blocks[y] = (mix >> y & 1) == 0 ? thorned : bald;
			blocks[height - 1] = blocks[height - 1].with(CactusBlock.AGE, CactusBlock.MAX_AGE);
			column(world, origin, blocks);
			boolean stands = thorned.canPlaceAt(world, origin.up(height)) && bald.canPlaceAt(world, origin.up(height));
			for (int y = 0; y < height; y++) stands &= world.getBlockState(origin.up(y)).canPlaceAt(world, origin.up(y));
			BlockPos top = origin.up(height - 1);
			world.getBlockState(top).randomTick(world, top, world.random);
			boolean grew = world.getBlockState(top.up()).isOf(Blocks.CACTUS);
			check.accept(stands && grew == height < 3 && world.getBlockState(top).isOf(Blocks.CACTUS), "a mixed column stands and grows to three: " + Arrays.toString(blocks) + ", grew " + grew);
		}
		column(world, origin);
		world.setBlockState(origin.down(), Blocks.GRASS_BLOCK.getDefaultState(), Block.NOTIFY_LISTENERS);
	}

	/** Sand at {@code foot}'s feet and {@code blocks} on it, with air above and beside them. */
	private static void column(ServerWorld world, BlockPos foot, BlockState... blocks) {
		for (int y = 4; y >= 0; y--) for (BlockPos p : List.of(foot.up(y), foot.up(y).east()))
			world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		world.setBlockState(foot.down(), Blocks.SAND.getDefaultState(), Block.NOTIFY_LISTENERS);
		for (int y = 0; y < blocks.length; y++) world.setBlockState(foot.up(y), blocks[y], Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private static void dropsOnlyItself(ServerWorld world, BlockPos pos, String how, BiConsumer<Boolean, String> check) {
		int itself = take(world, pos, ModBlocks.DETHORNED_CACTUS_ITEM), cactus = take(world, pos, Items.CACTUS), briars = take(world, pos, ModBlocks.BRIAR);
		check.accept(!world.getBlockState(pos).isOf(ModBlocks.DETHORNED_CACTUS) && itself == 1 && cactus == 0 && briars == 0,
			"a dethorned cactus " + how + " drops itself: " + itself + ", " + cactus + " cactus, " + briars + " briars");
	}

	/** Places a dethorned cactus through its item, as a player or a dispenser would. */
	private static boolean place(ServerWorld world, BlockPos pos) {
		return ((BlockItem) ModBlocks.DETHORNED_CACTUS_ITEM).place(new AutomaticItemPlacementContext(world, pos, Direction.DOWN,
			new ItemStack(ModBlocks.DETHORNED_CACTUS_ITEM), Direction.UP)).isAccepted();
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
		check.accept(equippable != null && equippable.cameraOverlay().isEmpty(), "a crown of thorns puts nothing over the wearer's view");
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

	private static void bushwhacker(ServerWorld world, BlockPos origin, BiConsumer<Boolean, String> check) {
		RegistryEntry<Enchantment> bushwhacker = CrownOfThorns.enchantment(world, Briars.BUSHWHACKER);
		check.accept(bushwhacker != null, "Bushwhacker is registered");
		if (bushwhacker == null) return;
		check.accept(bushwhacker.value().getMaxLevel() == 1, "Bushwhacker has one level");
		for (var way : List.of(EnchantmentTags.IN_ENCHANTING_TABLE, EnchantmentTags.TRADEABLE, EnchantmentTags.ON_RANDOM_LOOT))
			check.accept(bushwhacker.isIn(way), "Bushwhacker can be had by " + way.id());
		for (Item item : List.of(Items.DIAMOND_BOOTS, Items.LEATHER_LEGGINGS, Items.BOOK, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE)) {
			boolean wanted = item != Items.DIAMOND_HELMET && item != Items.DIAMOND_CHESTPLATE;
			boolean offered = EnchantmentHelper.getPossibleEntries(20, new ItemStack(item), Stream.of(bushwhacker)).size() == 1;
			check.accept(offered == wanted, "an enchanting table " + (wanted ? "offers" : "doesn't offer") + " Bushwhacker on " + item);
		}

		var sources = world.getDamageSources();
		for (Item armor : new Item[] {Items.IRON_BOOTS, Items.IRON_LEGGINGS, null}) {
			boolean safe = armor != null;
			String who = safe ? "in Bushwhacker " + armor : "without Bushwhacker";
			for (DamageSource prick : List.of(sources.create(Briars.BRIAR), sources.create(Briars.CROWN), sources.cactus(), sources.sweetBerryBush()))
				check.accept(proofed(world, origin, armor, bushwhacker).damage(world, prick, 1) != safe, prick.getName() + (safe ? " does nothing " : " hurts ") + who);
			for (DamageSource other : List.of(sources.create(Briars.BRIAR_BERRY), sources.generic(), sources.fall()))
				check.accept(proofed(world, origin, armor, bushwhacker).damage(world, other, 5), other.getName() + " still hurts " + who);
			world.setBlockState(origin, ModBlocks.BRIAR_PATCH.getDefaultState().with(BriarPatchBlock.FLOWER_AMOUNT, 4), Block.NOTIFY_LISTENERS);
			LivingEntity walker = proofed(world, origin, armor, bushwhacker);
			walker.move(MovementType.SELF, new Vec3d(0.2, 0, 0));
			walker.tickBlockCollision();
			check.accept(walker.getHealth() == walker.getMaxHealth() == safe, "walking over a briar patch " + who + " leaves " + walker.getHealth() + " health");
			world.setBlockState(origin, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		}
		fullSpeed(world, origin, bushwhacker, check);
	}

	/** Walking speed through each kind of brush, for a player who moves as on their own client: slower without the enchantment, as on bare ground with it. */
	private static void fullSpeed(ServerWorld world, BlockPos origin, RegistryEntry<Enchantment> bushwhacker, BiConsumer<Boolean, String> check) {
		double open = walked(world, origin, Blocks.AIR.getDefaultState(), null, bushwhacker);
		check.accept(open > 3, "a player walks over 3 blocks in the open in " + WALK_TICKS + " ticks, " + open);
		for (BlockState brush : ThornItemsCommand.brush()) {
			check.accept(brush.isIn(Bushwhacker.BRUSH), brush + " is in #briars:brush");
			double slowed = walked(world, origin, brush, null, bushwhacker);
			check.accept(slowed < open * 0.95, brush + " slows a player without Bushwhacker, " + slowed + " blocks to " + open + " in the open");
			for (Item armor : List.of(Items.IRON_BOOTS, Items.IRON_LEGGINGS)) {
				double free = walked(world, origin, brush, armor, bushwhacker);
				check.accept(Math.abs(free - open) < open * 0.02, brush + " doesn't slow a player in Bushwhacker " + armor + ", " + free + " blocks to " + open + " in the open");
			}
		}
		for (BlockState other : List.of(Blocks.COBWEB.getDefaultState(), ModBlocks.QUICKSAND.getDefaultState())) {
			check.accept(!other.isIn(Bushwhacker.BRUSH), other + " isn't brush");
			double held = walked(world, origin, other, Items.IRON_BOOTS, bushwhacker);
			check.accept(held < open * 0.5, "Bushwhacker does nothing against " + other + ", " + held + " blocks to " + open);
		}
	}

	private static final int WALK_TICKS = 30;

	/** How far a player gets along a strip of {@code through}, wearing {@code armor} with Bushwhacker, or nothing if null. */
	private static double walked(ServerWorld world, BlockPos origin, BlockState through, Item armor, RegistryEntry<Enchantment> bushwhacker) {
		List<BlockPos> strip = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(origin.add(-1, 0, -4), origin.add(1, 0, 6))) strip.add(p.toImmutable());
		for (BlockPos p : strip) world.setBlockState(p, through, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		double top = through.isOf(ModBlocks.QUICKSAND) ? 0 : Math.max(0, through.getCollisionShape(world, origin).getMax(Direction.Axis.Y));
		var walker = new QuicksandChecks.Walker(world, origin.getX() + 0.5, origin.getY() + top, origin.getZ() - 3);
		if (armor != null) {
			ItemStack stack = enchanted(armor, bushwhacker);
			walker.equipStack(stack.get(DataComponentTypes.EQUIPPABLE).slot(), stack);
		}
		double from = walker.getZ();
		walker.walk(1, false, false, WALK_TICKS, i -> false);
		for (BlockPos p : strip) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		return walker.getZ() - from;
	}

	private static ItemStack enchanted(Item armor, RegistryEntry<Enchantment> bushwhacker) {
		ItemStack stack = new ItemStack(armor);
		stack.addEnchantment(bushwhacker, 1);
		return stack;
	}

	/** A husk wearing {@code armor} with Bushwhacker, or nothing if null. */
	private static MobEntity proofed(ServerWorld world, BlockPos origin, Item armor, RegistryEntry<Enchantment> bushwhacker) {
		MobEntity husk = mob(world, EntityType.HUSK, origin);
		if (armor == null) return husk;
		ItemStack stack = enchanted(armor, bushwhacker);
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
