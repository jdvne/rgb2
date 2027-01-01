package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.BeehiveBlock;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.entity.BeehiveBlockEntity;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.CampfireBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.JukeboxBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.BeeEntity;
import net.minecraft.entity.passive.DonkeyEntity;
import net.minecraft.entity.passive.HorseEntity;
import net.minecraft.entity.passive.SalmonEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTables;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.CraftingRecipeInput;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModComponents;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.DamageMachineBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.PlacingMachineBlockEntity;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.mixin.KillerAccessor;
import org.devines.paratech.storage.StorageBlockEntity;

import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for breaking things that hold things, pouring buckets, and metal blocks. Runs close to spawn, where entities can be found. */
final class MachineSelftest {
	static void run(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		Rig r = new Rig(world, at, Direction.SOUTH);
		try {
			blocks(world, check);
			Rigs.build(r, "breaking_full");
			full(r, check);
			contents(r, check);
			tidy(r);
			Rigs.build(r, "placing_buckets");
			Rig.fastForward(world, r.at(5, 0, 0), 10, 120);
			buckets(r, check);
			tidy(r);
			Rigs.build(r, "damage");
			damage(r, check);
		} finally { tidy(r); }
	}

	private static void tidy(Rig r) {
		for (BlockPos p : BlockPos.iterate(r.at(0, -5, -1), r.at(8, 6, 4))) {
			if (r.world.getBlockEntity(p) instanceof Inventory inv) inv.clear();
			r.world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		}
		for (Entity e : r.world.getOtherEntities(null, new Box(r.at(4, 0, 0)).expand(12))) if (!e.isPlayer()) e.discard();
	}

	private static void blocks(ServerWorld world, BiConsumer<Boolean, String> check) {
		Block[] blocks = {ModBlocks.ELECTRONUM_BLOCK, ModBlocks.CARBON_STEEL_BLOCK, ModBlocks.BLURITE_BLOCK, ModBlocks.SCRANTONUM_BLOCK, ModBlocks.BALANCE_BLOCK};
		Item[] ingots = {ModItems.ELECTRONUM_INGOT, ModItems.CARBON_STEEL_INGOT, ModItems.BLURITE_INGOT, ModItems.SCRANTONUM_INGOT, ModItems.BALANCE_INGOT};
		for (int i = 0; i < blocks.length; i++) {
			ItemStack block = craft(world, 3, new ItemStack(ingots[i])), back = craft(world, 1, new ItemStack(blocks[i]));
			check.accept(ItemStack.areEqual(block, new ItemStack(blocks[i])) && ItemStack.areEqual(back, new ItemStack(ingots[i], 9)), "nine " + ingots[i] + " make a block and back, got " + block + " and " + back);
			var drops = Block.getDroppedStacks(blocks[i].getDefaultState(), world, BlockPos.ORIGIN, null, null, new ItemStack(Items.STONE_PICKAXE));
			check.accept(blocks[i].getDefaultState().isIn(BlockTags.PICKAXE_MINEABLE) && drops.size() == 1 && drops.getFirst().isOf(blocks[i].asItem()), blocks[i] + " is mined with a pickaxe and drops itself, got " + drops);
		}
	}

	private static ItemStack craft(ServerWorld world, int size, ItemStack each) {
		var input = CraftingRecipeInput.create(size, size, Collections.nCopies(size * size, each));
		return world.getRecipeManager().getFirstMatch(RecipeType.CRAFTING, input, world).map(m -> m.value().craft(input, world.getRegistryManager())).orElse(ItemStack.EMPTY);
	}

	// ---- breaking -------------------------------------------------------------------------------------------------------

	private static List<ItemEntity> lying(Rig r) { return r.world.getEntitiesByClass(ItemEntity.class, new Box(r.at(4, 1, 0)).expand(4), e -> true); }
	private static int lying(Rig r, Item item) { return lying(r).stream().filter(e -> e.getStack().isOf(item)).mapToInt(e -> e.getStack().getCount()).sum(); }
	private static int energy(Rig r) { return r.be(4, 0, 0, MachineBlockEntity.class).getEnergy() + r.be(5, 0, 0, MachineBlockEntity.class).getEnergy(); }

	private static void full(Rig r, BiConsumer<Boolean, String> check) {
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		int before = energy(r), all = 27 * 64;
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 300);
		check.accept(r.world.getBlockEntity(r.at(4, 1, 0)) instanceof ChestBlockEntity chest && chest.count(Items.COBBLESTONE) == all && machine.status() == BreakingMachineBlockEntity.Status.FULL
			&& machine.count(Items.DIRT) == 1 && lying(r).isEmpty() && energy(r) == before, "a full chest waits until the machine is empty, and costs nothing, got " + machine.status());
		machine.clear();
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 60);
		check.accept(r.get(4, 1, 0).isAir() && energy(r) == before - Rf.BREAK_COST, "then it breaks");
		check.accept(machine.count(Items.CHEST) == 1 && machine.count(Items.COBBLESTONE) == 8 * 64 && lying(r, Items.COBBLESTONE) == all - 8 * 64 && lying(r, Items.CHEST) == 0,
			"keeps nine stacks and drops the rest, got " + machine.count(Items.COBBLESTONE) + " kept and " + lying(r, Items.COBBLESTONE) + " dropped");
	}

	/** Put a block in front of the empty machine, fill it, let it be broken, and check that exactly these come out, all kept. */
	private static void breaks(Rig r, Block block, java.util.function.Consumer<BlockEntity> fill, BiConsumer<Boolean, String> check, ItemStack... want) {
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		machine.clear();
		machine.setEnergy(Rf.BREAKER_MAX);
		lying(r).forEach(Entity::discard);
		r.set(4, 1, 0, block);
		fill.accept(r.world.getBlockEntity(r.at(4, 1, 0)));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 600);
		List<ItemStack> got = java.util.stream.IntStream.range(0, machine.size()).mapToObj(machine::getStack).filter(s -> !s.isEmpty()).toList();
		boolean same = got.size() == want.length;
		for (ItemStack w : want) same &= got.stream().anyMatch(g -> ItemStack.areEqual(g, w));
		check.accept(same && r.get(4, 1, 0).isAir() && lying(r).isEmpty(), block + " breaks into " + List.of(want) + ", got " + got + " and " + lying(r).size() + " on the ground");
	}

	private static void contents(Rig r, BiConsumer<Boolean, String> check) {
		ItemStack gems = new ItemStack(Items.DIAMOND, 5), chest = new ItemStack(Items.CHEST);
		breaks(r, Blocks.CHEST, be -> ((Inventory) be).setStack(3, gems.copy()), check, chest, gems);
		breaks(r, Blocks.SHULKER_BOX, be -> ((Inventory) be).setStack(0, gems.copy()), check, Rigs.packed());
		breaks(r, Blocks.FURNACE, be -> ((Inventory) be).setStack(1, new ItemStack(Items.COAL, 7)), check, new ItemStack(Items.FURNACE), new ItemStack(Items.COAL, 7));
		breaks(r, Blocks.CHISELED_BOOKSHELF, be -> ((Inventory) be).setStack(2, new ItemStack(Items.BOOK)), check, new ItemStack(Items.BOOK));
		breaks(r, Blocks.JUKEBOX, be -> { // the song over: while it plays it is a redstone signal, which stops the machine
			((JukeboxBlockEntity) be).setDisc(new ItemStack(Items.MUSIC_DISC_CAT));
			((JukeboxBlockEntity) be).getManager().stopPlaying(r.world, be.getCachedState());
		}, check, new ItemStack(Items.JUKEBOX), new ItemStack(Items.MUSIC_DISC_CAT));
		breaks(r, Blocks.LECTERN, be -> {
			r.world.setBlockState(be.getPos(), be.getCachedState().with(net.minecraft.block.LecternBlock.HAS_BOOK, true));
			((LecternBlockEntity) be).setBook(new ItemStack(Items.WRITABLE_BOOK));
		}, check, new ItemStack(Items.LECTERN), new ItemStack(Items.WRITABLE_BOOK));
		breaks(r, Blocks.CAMPFIRE, be -> ((CampfireBlockEntity) be).getItemsBeingCooked().set(0, new ItemStack(Items.BEEF)), check, new ItemStack(Items.CHARCOAL, 2), new ItemStack(Items.BEEF));
		breaks(r, Blocks.SPAWNER, be -> {}, check);
		breaks(r, ModBlocks.ELECTRONUM_BATTERY_BANK, be -> ((MachineBlockEntity) be).setEnergy(12_345), check, Rigs.charged());
		breaks(r, ModBlocks.PROCESSING_EXPERIMENT, be -> { ((ProcessingExperimentBlockEntity) be).setEnergy(500); ((Inventory) be).setStack(0, new ItemStack(ModItems.IRON_COG, 9)); }, check, new ItemStack(ModBlocks.PROCESSING_EXPERIMENT));

		// a machine in front uses the power it is given, so one that flickers mustn't keep the breaker starting over
		breaks(r, ModBlocks.ALLOY_MACHINE, be -> {}, check, new ItemStack(ModBlocks.ALLOY_MACHINE));

		int barrel = 4_096;
		BreakingMachineBlockEntity machine = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		machine.clear();
		r.set(4, 1, 0, ModBlocks.BARREL_CONTAINER);
		try (var tx = net.fabricmc.fabric.api.transfer.v1.transaction.Transaction.openOuter()) {
			r.be(4, 1, 0, StorageBlockEntity.class).storage.insert(net.fabricmc.fabric.api.transfer.v1.item.ItemVariant.of(Items.REDSTONE), barrel, tx);
			tx.commit();
		}
		machine.setStack(0, new ItemStack(Items.DIRT));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 200);
		check.accept(r.get(4, 1, 0).isOf(ModBlocks.BARREL_CONTAINER) && r.be(4, 1, 0, StorageBlockEntity.class).contents().stream().mapToInt(ItemStack::getCount).sum() == barrel, "a full barrel container waits too");
		machine.clear();
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 200);
		check.accept(machine.count(Items.REDSTONE) + lying(r, Items.REDSTONE) == barrel && machine.count(ModBlocks.BARREL_CONTAINER.asItem()) == 1, "and loses none of its 4,096, got " + machine.count(Items.REDSTONE) + " and " + lying(r, Items.REDSTONE));

		// a chest nobody has opened yet still has its loot
		machine.clear();
		lying(r).forEach(Entity::discard);
		r.set(4, 1, 0, Blocks.CHEST);
		r.be(4, 1, 0, ChestBlockEntity.class).setLootTable(LootTables.SIMPLE_DUNGEON_CHEST, 42);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 200);
		long found = java.util.stream.IntStream.range(0, machine.size()).filter(i -> !machine.getStack(i).isEmpty()).count();
		check.accept(r.get(4, 1, 0).isAir() && found + lying(r).size() > 2, "a loot chest gives its loot, got " + found + " stacks");

		// bees fly out rather than vanish
		machine.clear();
		lying(r).forEach(Entity::discard);
		r.set(4, 1, 0, Blocks.BEEHIVE.getDefaultState().with(BeehiveBlock.FACING, r.right));
		r.be(4, 1, 0, BeehiveBlockEntity.class).addBee(BeehiveBlockEntity.BeeData.create(0));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 60);
		int bees = r.world.getEntitiesByClass(BeeEntity.class, new Box(r.at(4, 1, 0)).expand(6), e -> true).size();
		check.accept(r.get(4, 1, 0).isAir() && machine.count(Items.BEEHIVE) == 1 && bees == 1, "a hive lets its bee out, got " + bees);
		machine.clear();
	}

	// ---- placing buckets ------------------------------------------------------------------------------------------------

	private static void buckets(Rig r, BiConsumer<Boolean, String> check) {
		PlacingMachineBlockEntity machine = r.be(4, 0, 0, PlacingMachineBlockEntity.class);
		int out = r.be(6, 0, 0, ChestBlockEntity.class).count(Items.BUCKET);
		var fish = r.world.getEntitiesByClass(SalmonEntity.class, new Box(r.at(4, 1, 0)).expand(3), e -> true);
		check.accept(r.get(4, 1, 0).isOf(Blocks.WATER) && fish.size() == 1 && out == 3 && machine.isEmpty(), "three buckets go into the same water, one with a salmon, and a tube takes the empties, got " + fish.size() + " salmon and " + out + " buckets");
		fish.forEach(Entity::discard); // blocks can't go where it is
		r.set(5, 0, 0, Blocks.AIR);
		r.set(4, -1, 0, Blocks.AIR);
		r.set(4, 0, 1, Blocks.AIR);

		pour(r, Blocks.AIR, Items.LAVA_BUCKET, Blocks.LAVA, true, check);
		pour(r, Blocks.LAVA, Items.LAVA_BUCKET, Blocks.LAVA, true, check);
		pour(r, Blocks.AIR, Items.POWDER_SNOW_BUCKET, Blocks.POWDER_SNOW, true, check);
		pour(r, Blocks.POWDER_SNOW, Items.POWDER_SNOW_BUCKET, Blocks.POWDER_SNOW, false, check);
		pour(r, Blocks.STONE, Items.WATER_BUCKET, Blocks.STONE, false, check);
		pour(r, Blocks.STONE_SLAB, Items.LAVA_BUCKET, Blocks.STONE_SLAB, false, check);
		pour(r, Blocks.STONE_SLAB, Items.WATER_BUCKET, Blocks.STONE_SLAB, true, check);
		check.accept(r.get(4, 1, 0).get(SlabBlock.WATERLOGGED), "water goes into a slab");

		// sixteen empties are all it holds: then buckets wait, but blocks don't
		machine.clear();
		r.set(4, 1, 0, Blocks.AIR);
		machine.setStack(PlacingMachineBlockEntity.SLOT_BUCKETS, new ItemStack(Items.BUCKET, 16));
		machine.setStack(0, new ItemStack(Items.WATER_BUCKET));
		machine.setStack(1, new ItemStack(Items.POWDER_SNOW_BUCKET));
		int before = machine.getEnergy();
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 100);
		check.accept(r.get(4, 1, 0).isAir() && machine.status() == PlacingMachineBlockEntity.Status.BUCKETS && machine.getEnergy() == before && machine.count(Items.WATER_BUCKET) == 1, "with sixteen empty buckets the full ones wait, got " + machine.status());
		machine.setStack(2, new ItemStack(Items.STONE));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 30);
		check.accept(r.get(4, 1, 0).isOf(Blocks.STONE) && machine.count(Items.BUCKET) == 16, "but a block is still placed");

		check.accept(machine.isValid(0, new ItemStack(Items.WATER_BUCKET)) && machine.isValid(0, new ItemStack(Items.AXOLOTL_BUCKET)) && !machine.isValid(PlacingMachineBlockEntity.SLOT_BUCKETS, new ItemStack(Items.WATER_BUCKET))
			&& machine.canExtract(PlacingMachineBlockEntity.SLOT_BUCKETS, new ItemStack(Items.BUCKET), Direction.DOWN) && !machine.canExtract(0, new ItemStack(Items.WATER_BUCKET), Direction.DOWN), "it takes full buckets and gives empty ones");
		machine.clear();
	}

	private static void pour(Rig r, Block there, Item bucket, Block after, boolean used, BiConsumer<Boolean, String> check) {
		PlacingMachineBlockEntity machine = r.be(4, 0, 0, PlacingMachineBlockEntity.class);
		machine.clear();
		machine.setEnergy(Rf.PLACER_MAX);
		r.set(4, 1, 0, there);
		machine.setStack(0, new ItemStack(bucket));
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 45);
		check.accept(r.get(4, 1, 0).isOf(after) && machine.count(Items.BUCKET) == (used ? 1 : 0) && machine.count(bucket) == (used ? 0 : 1) && Rf.PLACER_MAX - machine.getEnergy() == (used ? Rf.PLACE_COST : 0),
			bucket + " onto " + there + ": " + r.get(4, 1, 0) + " with " + machine.getStack(0) + " and " + machine.count(Items.BUCKET) + " empty");
	}

	// ---- damage ---------------------------------------------------------------------------------------------------------

	private static List<MobEntity> mobs(Rig r) { return r.world.getEntitiesByClass(MobEntity.class, new Box(r.at(4, 1, 0)), e -> e.isAlive()); }
	private static int orbs(Rig r) { return r.world.getEntitiesByClass(ExperienceOrbEntity.class, new Box(r.at(4, 1, 0)).expand(4), e -> true).stream().mapToInt(ExperienceOrbEntity::getExperienceAmount).sum(); }

	/** So many seconds of it. Time doesn't pass for the mobs here, so their moment of safety after a blow is ended by hand. */
	private static void blows(Rig r, int count) {
		for (int i = 0; i < count; i++) {
			mobs(r).forEach(m -> m.timeUntilRegen = 0);
			Rig.fastForward(r.world, r.at(5, 0, 0), 10, Rf.DAMAGE_TICKS);
		}
	}

	private static void damage(Rig r, BiConsumer<Boolean, String> check) {
		DamageMachineBlockEntity machine = r.be(4, 0, 0, DamageMachineBlockEntity.class);
		ChestBlockEntity chest = r.be(4, -2, 0, ChestBlockEntity.class);
		machine.setEnergy(Rf.DAMAGE_COST);
		int before = energy(r);
		mobs(r).forEach(m -> m.timeUntilRegen = 0);
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, 1);
		List<MobEntity> hurt = mobs(r).stream().filter(m -> m.getHealth() < m.getMaxHealth()).toList();
		check.accept(hurt.size() == 1 && hurt.getFirst().getHealth() == 10 && energy(r) == before - Rf.DAMAGE_COST, "one blow takes ten points from one mob and 500 RF, got " + hurt.size() + " hurt");
		check.accept(hurt.stream().allMatch(m -> m.getAttacker() == null && ((KillerAccessor) m).paratech$attackingPlayer() == null), "a mob that lives blames nobody");
		Rig.fastForward(r.world, r.at(5, 0, 0), 10, Rf.DAMAGE_TICKS - 1);
		check.accept(energy(r) == before - Rf.DAMAGE_COST, "the next comes a second later");
		blows(r, 14);
		int rods = chest.count(Items.BLAZE_ROD) + machine.count(Items.BLAZE_ROD);
		check.accept(mobs(r).isEmpty() && energy(r) == before - 12 * Rf.DAMAGE_COST, "six blazes take twelve blows, got " + mobs(r).size() + " left and " + (before - energy(r)) + " RF used");
		check.accept(rods > 0 && rods <= 6 && machine.experience() == 60 && lying(r).isEmpty() && orbs(r) == 0, "they drop rods and 10 experience each, as for a player, all of it kept, got " + rods + " and " + machine.experience() + ", with " + lying(r).size() + " and " + orbs(r) + " outside");

		FakePlayer player = FakePlayer.get(r.world);
		int had = player.totalExperience;
		machine.takeExperience(player);
		machine.takeExperience(player);
		check.accept(player.totalExperience == had + 60 && machine.experience() == 0, "a player takes the experience once");

		// neither pets nor armor stands, for nothing
		r.set(4, -1, 0, Blocks.AIR);
		machine.clear();
		WolfEntity wolf = (WolfEntity) Rigs.monster(r, EntityType.WOLF, 4, 1);
		wolf.setTamed(true, true);
		HorseEntity horse = (HorseEntity) Rigs.monster(r, EntityType.HORSE, 4, 1);
		horse.setTame(true);
		ArmorStandEntity stand = EntityType.ARMOR_STAND.create(r.world, SpawnReason.COMMAND);
		stand.refreshPositionAndAngles(wolf.getX(), wolf.getY(), wolf.getZ(), 0, 0);
		r.world.spawnEntity(stand);
		int now = energy(r);
		blows(r, 3);
		check.accept(wolf.getHealth() == wolf.getMaxHealth() && horse.getHealth() == horse.getMaxHealth() && stand.isAlive() && energy(r) == now && machine.status() == DamageMachineBlockEntity.Status.NOTHING, "it leaves pets and armor stands alone, got " + machine.status());
		wolf.discard();
		horse.discard();
		stand.discard();

		// no blow without a free slot; what one slot can't hold lies where the mob was
		DonkeyEntity donkey = (DonkeyEntity) Rigs.monster(r, EntityType.DONKEY, 4, 1);
		donkey.getStackReference(499).set(new ItemStack(Items.CHEST));
		donkey.getStackReference(500).set(new ItemStack(Items.EMERALD, 7));
		donkey.setHealth(1);
		for (int i = 0; i < machine.size(); i++) machine.setStack(i, new ItemStack(Items.DIRT, 64));
		now = energy(r);
		blows(r, 2);
		check.accept(donkey.isAlive() && energy(r) == now && machine.status() == DamageMachineBlockEntity.Status.FULL, "it waits for a free slot, got " + machine.status());
		machine.setStack(0, ItemStack.EMPTY);
		blows(r, 1);
		int kept = machine.count(Items.EMERALD) + machine.count(Items.CHEST), out = lying(r, Items.EMERALD) + lying(r, Items.CHEST);
		check.accept(!donkey.isAlive() && kept + out == 8 && out > 0 && !machine.getStack(0).isEmpty(), "what doesn't fit isn't lost, got " + kept + " kept and " + out + " outside");

		// its power, a signal, and breaking it
		machine.clear();
		r.set(5, 0, 0, Blocks.AIR);
		machine.setEnergy(Rf.DAMAGE_COST - 1);
		MobEntity pig = Rigs.monster(r, EntityType.PIG, 4, 1);
		blows(r, 2);
		check.accept(pig.getHealth() == pig.getMaxHealth() && machine.status() == DamageMachineBlockEntity.Status.POWER, "499 RF is not enough, got " + machine.status());
		machine.setEnergy(Rf.DAMAGE_MAX);
		r.set(5, 0, 0, Blocks.REDSTONE_BLOCK);
		blows(r, 2);
		check.accept(pig.getHealth() == pig.getMaxHealth() && machine.status() == DamageMachineBlockEntity.Status.REDSTONE, "redstone stops it, got " + machine.status());
		r.set(5, 0, 0, Blocks.AIR);
		blows(r, 1);
		int held = machine.experience(), lay = orbs(r);
		r.world.breakBlock(r.at(4, 0, 0), true);
		check.accept(!pig.isAlive() && held > 0 && orbs(r) == lay + held, "broken, it lets out its experience, got " + (orbs(r) - lay) + " of " + held);
	}

	private MachineSelftest() {}
}
