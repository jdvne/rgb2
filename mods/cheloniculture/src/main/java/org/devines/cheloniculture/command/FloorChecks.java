package org.devines.cheloniculture.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.PistonBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtHelper;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.FloorFilling;
import org.devines.cheloniculture.automation.ModAutomation;
import org.devines.cheloniculture.automation.NurseryBlock;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.NurseryRealm;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.List;
import java.util.function.BiConsumer;

/** Selftest for filling, swapping, emptying and breaking nursery floors, and for the floors of old worlds. */
final class FloorChecks {
	private final ServerWorld world;
	private final BlockPos at;
	private final BiConsumer<Boolean, String> check;
	private final FakePlayer player;

	private FloorChecks(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.at = at;
		this.check = check;
		this.player = FakePlayer.get(world);
	}

	static void run(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		FloorChecks t = new FloorChecks(world, at, check);
		GameMode mode = t.player.interactionManager.getGameMode();
		boolean modify = t.player.getAbilities().allowModifyWorld;
		t.player.changeGameMode(GameMode.SURVIVAL);
		try {
			t.data();
			t.filling();
			t.swapping();
			t.permissions();
			t.breaking();
			t.nursery();
			t.changingFormed();
			t.oldWorlds();
		} finally {
			t.reset();
			t.player.changeGameMode(mode);
			t.player.getAbilities().allowModifyWorld = modify;
		}
	}

	// ---- helpers -----------------------------------------------------------------------------------------------------

	private void reset() {
		ChelonicultureCommand.clearBox(world, at.add(-2, -2, -2), at.add(3, 3, 3));
		sweep();
		player.getInventory().clear();
	}

	private void sweep() {
		for (var e : world.getEntitiesByClass(net.minecraft.entity.Entity.class, new Box(at).expand(8), e -> e instanceof ItemEntity || e instanceof TurtleEntity)) e.discard();
	}

	/** A right click, the way the server handles one, on the top of the block. */
	private void click(BlockPos pos, ItemStack held) {
		player.getInventory().selectedSlot = 0;
		player.setStackInHand(Hand.MAIN_HAND, held);
		player.interactionManager.interactBlock(player, world, player.getMainHandStack(), Hand.MAIN_HAND, new BlockHitResult(Vec3d.ofCenter(pos).add(0, 0.5, 0), Direction.UP, pos, false));
	}

	private void click(BlockPos pos, Item held) { click(pos, new ItemStack(held)); }

	private int has(Item item) { return player.getInventory().count(item); }

	private int dropped(Item item) {
		return world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(8), e -> e.getStack().isOf(item)).stream().mapToInt(e -> e.getStack().getCount()).sum();
	}

	private int droppedInAll() {
		return world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(8), e -> true).stream().mapToInt(e -> e.getStack().getCount()).sum();
	}

	private boolean is(BlockPos pos, Block block) { return world.getBlockState(pos).isOf(block); }

	private void floor(Block block) {
		reset();
		world.setBlockState(at, block.getDefaultState());
	}

	// ---- the checks --------------------------------------------------------------------------------------------------

	private void data() {
		var recipes = world.getServer().getRecipeManager();
		check.accept(recipes.get(RegistryKey.of(RegistryKeys.RECIPE, Identifier.of(Cheloniculture.MOD_ID, "nursery_floor"))).isPresent(), "the nursery floor has a recipe");
		var unlock = world.getServer().getAdvancementLoader().get(Identifier.of(Cheloniculture.MOD_ID, "unlock_recipes"));
		check.accept(unlock != null && unlock.value().rewards().recipes().stream().allMatch(k -> recipes.get(k).isPresent()), "every unlocked recipe exists");
		var hidden = TagKey.of(RegistryKeys.ITEM, Identifier.of("c", "hidden_from_recipe_viewers"));
		for (FloorFilling f : FloorFilling.values()) {
			Item old = f.block().asItem();
			check.accept(recipes.values().stream().noneMatch(r -> r.id().getValue().equals(Registries.ITEM.getId(old))), "no recipe for a floor already filled: " + f);
			check.accept(!ModAutomation.ITEMS.contains(old) && new ItemStack(old).isIn(hidden), "filled floors are in no creative tab or recipe viewer: " + f);
		}
		check.accept(ModAutomation.ITEMS.contains(ModAutomation.NURSERY_FLOOR.asItem()), "the empty floor is in the creative tab");
	}

	private void filling() {
		for (FloorFilling f : FloorFilling.values()) {
			floor(ModAutomation.NURSERY_FLOOR);
			click(at, f.item);
			check.accept(is(at, f.block()), f + " fills an empty floor");
			check.accept(has(f.item) == 0 && has(Items.BUCKET) == (f.fluid ? 1 : 0), f + ": filling uses it up, and a bucket comes back empty");
			check.accept(world.getBlockState(at.up()).isAir(), f + ": nothing is placed on top");

			click(at, f.item);
			check.accept(is(at, f.block()) && has(f.item) == 1 && world.getBlockState(at.up()).isAir(), f + " on a floor full of it does nothing");

			// and out again
			player.getInventory().clear();
			if (f.fluid) {
				click(at, Items.BUCKET);
				check.accept(is(at, ModAutomation.NURSERY_FLOOR) && has(f.item) == 1 && has(Items.BUCKET) == 0, f + ": an empty bucket takes it back");
			} else {
				click(at, Items.IRON_SHOVEL);
				check.accept(is(at, ModAutomation.NURSERY_FLOOR) && has(f.item) == 1 && player.getMainHandStack().getDamage() == 1, f + ": a shovel takes it back, for one use");
			}

			player.changeGameMode(GameMode.CREATIVE);
			floor(ModAutomation.NURSERY_FLOOR);
			click(at, f.item);
			check.accept(is(at, f.block()) && has(f.item) == 1 && has(Items.BUCKET) == 0, f + ": creative uses nothing up");
			player.changeGameMode(GameMode.SURVIVAL);
		}

		floor(ModAutomation.NURSERY_FLOOR);
		click(at, new ItemStack(Items.SAND, 5));
		check.accept(has(Items.SAND) == 4, "one sand per floor");
		world.setBlockState(at, ModAutomation.NURSERY_FLOOR.getDefaultState().with(Properties.WATERLOGGED, true));
		click(at, Items.SAND);
		check.accept(world.getBlockState(at).get(Properties.WATERLOGGED), "a floor under water stays under water when it is filled");
		floor(ModAutomation.NURSERY_FLOOR);
		click(at, Items.STONE);
		check.accept(is(at, ModAutomation.NURSERY_FLOOR) && is(at.up(), Blocks.STONE), "any other block is built against a floor as usual");
	}

	/** Every filling over every other: the old one comes back, except a fluid with no bucket to go into. */
	private void swapping() {
		for (FloorFilling old : FloorFilling.values()) for (FloorFilling f : FloorFilling.values()) {
			if (old == f) continue;
			floor(old.block());
			click(at, f.item);
			boolean back = !old.fluid || f.fluid;
			check.accept(is(at, f.block()) && has(f.item) == 0 && has(old.item) == (back ? 1 : 0) && has(Items.BUCKET) == (f.fluid && !old.fluid ? 1 : 0) && droppedInAll() == 0,
				f + " over " + old + " swaps them: got back " + has(old.item) + " and " + has(Items.BUCKET) + " buckets");
		}
		floor(ModAutomation.NURSERY_DRY);
		player.changeGameMode(GameMode.CREATIVE);
		click(at, Items.SOUL_SAND);
		check.accept(is(at, ModAutomation.NURSERY_SOUL) && has(Items.SAND) == 0, "a swap in creative gives nothing");
		player.changeGameMode(GameMode.SURVIVAL);
	}

	/** Adventure mode: only with an item whose can_place_on names the floor, as for any block or bucket. */
	private void permissions() {
		player.getAbilities().allowModifyWorld = false;
		for (FloorFilling f : FloorFilling.values()) {
			floor(ModAutomation.NURSERY_FLOOR);
			click(at, f.item);
			check.accept(is(at, ModAutomation.NURSERY_FLOOR) && has(f.item) == 1, "adventure mode: " + f + " does not fill a floor");
		}
		floor(ModAutomation.NURSERY_WET);
		click(at, Items.BUCKET);
		check.accept(is(at, ModAutomation.NURSERY_WET), "adventure mode: a bucket does not empty a floor");
		ItemStack allowed = new ItemStack(Items.SAND);
		allowed.set(DataComponentTypes.CAN_PLACE_ON, new net.minecraft.item.BlockPredicatesChecker(List.of(
			net.minecraft.predicate.BlockPredicate.Builder.create().blocks(Registries.BLOCK, ModAutomation.NURSERY_FLOOR).build()), true));
		floor(ModAutomation.NURSERY_FLOOR);
		click(at, allowed);
		check.accept(is(at, ModAutomation.NURSERY_DRY), "adventure mode: sand that can be placed on a nursery floor fills it");
		player.getAbilities().allowModifyWorld = true;
	}

	private void breaking() {
		for (int i = -1; i < FloorFilling.values().length; i++) {
			FloorFilling f = i < 0 ? null : FloorFilling.values()[i];
			Block block = f == null ? ModAutomation.NURSERY_FLOOR : f.block();
			boolean solid = f != null && !f.fluid;
			floor(block);
			world.breakBlock(at, true);
			check.accept(world.getBlockState(at).isAir() && dropped(ModAutomation.NURSERY_FLOOR.asItem()) == 1 && droppedInAll() == (solid ? 2 : 1) && (!solid || dropped(f.item) == 1),
				"breaking a floor of " + f + " drops the plain floor" + (solid ? " and its filling" : "") + ", and leaves no fluid: " + droppedInAll() + " items");

			BlockState state = block.getDefaultState();
			boolean all = true;
			for (int n = 0; n < 20; n++) {
				var blown = state.getDroppedStacks(new LootWorldContext.Builder(world).add(LootContextParameters.ORIGIN, Vec3d.ofCenter(at))
					.add(LootContextParameters.TOOL, ItemStack.EMPTY).add(LootContextParameters.EXPLOSION_RADIUS, 6f));
				all &= blown.stream().mapToInt(ItemStack::getCount).sum() == (solid ? 2 : 1);
			}
			check.accept(all, "an explosion loses nothing of a floor of " + f);
			if (f != null) check.accept(!PistonBlock.isMovable(state, world, at, Direction.EAST, true, Direction.EAST), "pistons don't move a floor of " + f);
			check.accept(state.getPickStack(world, at, false).isOf(ModAutomation.NURSERY_FLOOR.asItem()), "picking a floor of " + f + " gives the plain one");
		}
	}

	/** Filled by hand, one click a floor: it forms on the last one and not before, in the realm of its fillings. */
	private void nursery() {
		for (NurseryRealm realm : NurseryRealm.values()) {
			reset();
			FloorCommands.buildEmpty(world, at);
			check.accept(!formed() && NurseryBlock.problem(world, at) == NurseryBlock.Problem.EMPTY, "four empty floors are no nursery, and that is what it says");
			List<BlockPos> floors = floors();
			for (int i = 0; i < 4; i++) {
				check.accept(!formed(), realm + ": no nursery with " + (4 - i) + " floors to fill");
				click(floors.get(i), FloorFilling.of(i < 2 ? realm.dry() : realm.wet()).item);
			}
			check.accept(formed() && world.getBlockEntity(at) instanceof NurseryBlockEntity n && n.realm() == realm, realm + ": the last filling makes the nursery");
		}

		reset();
		FloorCommands.buildEmpty(world, at);
		for (BlockPos p : floors()) click(p, Items.SAND);
		check.accept(!formed() && NurseryBlock.problem(world, at) == NurseryBlock.Problem.MIXED, "four floors of sand are no nursery, and it says the fillings are wrong");
		click(floors().get(0), Items.WATER_BUCKET);
		click(floors().get(3), Items.WATER_BUCKET);
		check.accept(formed(), "swapping two of them for water makes one, whichever two");

		reset();
		world.setBlockState(at, ModAutomation.NURSERY_DRY.getDefaultState());
		check.accept(NurseryBlock.problem(world, at) == NurseryBlock.Problem.SHAPE, "a lone floor says what to build");
	}

	private void changingFormed() {
		// its own materials and tools are left alone: they open the screen
		reset();
		ChelonicultureCommand.buildNursery(world, at);
		for (Item item : List.of(Items.SAND, Items.WATER_BUCKET, Items.BUCKET, Items.IRON_SHOVEL)) for (BlockPos p : floors()) {
			BlockState before = world.getBlockState(p);
			player.getInventory().clear();
			click(p, item);
			check.accept(formed() && world.getBlockState(p) == before && has(item) == 1, "a formed nursery's floor ignores " + item);
		}
		click(at.up(), Items.SOUL_SAND);
		check.accept(formed() && has(Items.SOUL_SAND) == 1, "a filling on a frame or the controller does nothing to the nursery");

		// with something inside, a floor can't be changed
		var nursery = (NurseryBlockEntity) world.getBlockEntity(at);
		nursery.receive(Cargo.of(StoredTurtle.of(Genetics.wild(TurtleTypes.SOFT, world.getRandom()).withBred(true), true)));
		player.getInventory().clear();
		click(at, Items.SOUL_SAND);
		check.accept(formed() && nursery.babyCount() == 1 && has(Items.SOUL_SAND) == 1, "a nursery with a baby in it keeps its floors");
		nursery.takeTurtle();
		nursery.setStack(0, new ItemStack(Items.TURTLE_SCUTE));
		click(at, Items.SOUL_SAND);
		check.accept(formed() && has(Items.SOUL_SAND) == 1, "so does one with items in it");
		nursery.clear();

		// empty, another dimension's material takes it apart, and once all four match it forms again
		check.accept(nursery.upgrade(), "climate nursery for the floor test");
		player.getInventory().clear();
		int i = 0, sand = 0, water = 0, buckets = 0;
		for (BlockPos p : floors()) {
			click(p, i++ < 2 ? Items.SOUL_SAND : Items.LAVA_BUCKET);
			sand += has(Items.SAND);
			water += has(Items.WATER_BUCKET);
			buckets += has(Items.BUCKET);
			player.getInventory().clear(); // what came back may be in the hand the next click fills
		}
		check.accept(formed() && world.getBlockEntity(at) instanceof NurseryBlockEntity n && n.realm() == NurseryRealm.NETHER, "four clicks turn an empty Overworld nursery into a Nether one");
		check.accept(dropped(ModItems.NURSERY_CLIMATE_KIT) == 1 && droppedInAll() == 1 && sand == 2 && water == 2 && buckets == 0,
			"and give back its climate kit, sand and water, once each: " + droppedInAll() + " dropped, " + sand + " sand, " + water + " water, " + buckets + " buckets");

		// breaking one floor of a formed nursery drops that floor alone; the others keep their filling
		sweep();
		world.breakBlock(floors().get(0), true);
		check.accept(!formed() && dropped(ModAutomation.NURSERY_FLOOR.asItem()) == 1 && dropped(Items.SOUL_SAND) == 1 && droppedInAll() == 2
			&& is(floors().get(1), ModAutomation.NURSERY_SOUL) && is(floors().get(2), ModAutomation.NURSERY_LAVA) && is(floors().get(3), ModAutomation.NURSERY_LAVA),
			"breaking a formed nursery's floor drops that floor and its filling only");
	}

	/** Saves from when each floor was a block and item of its own. */
	private void oldWorlds() {
		for (String name : List.of("dry", "wet", "soul", "lava", "end")) {
			String id = "cheloniculture:nursery_" + name + "_floor";
			FloorFilling f = FloorFilling.of(Registries.BLOCK.get(Identifier.of(id)));
			check.accept(f != null, "the block " + id + " still loads, as a filled floor");
			if (f == null) continue;
			reset();

			// a block as a chunk stores it
			NbtCompound properties = new NbtCompound(), saved = new NbtCompound();
			for (String[] p : new String[][] {{"formed", "false"}, {"corner", "0"}, {"waterlogged", "true"}, {"lava", "false"}, {"climate", "false"}, {"light", "0"}, {"substrate", "none"}})
				properties.putString(p[0], p[1]);
			saved.putString("Name", id);
			saved.put("Properties", properties);
			BlockState state = NbtHelper.toBlockState(Registries.BLOCK, saved);
			check.accept(state.isOf(f.block()) && state.get(NurseryBlock.WATERLOGGED), id + " loads from a chunk with its properties");

			// a stack as a chest stores it
			NbtCompound item = new NbtCompound();
			item.putString("id", id);
			item.putInt("count", 40);
			ItemStack stack = ItemStack.fromNbtOrEmpty(world.getRegistryManager(), item);
			check.accept(stack.getCount() == 40, id + " loads from a chest");
			for (int slot : new int[] {3, 20, net.minecraft.entity.player.PlayerInventory.OFF_HAND_SLOT}) {
				player.getInventory().clear();
				player.getInventory().setStack(slot, stack.copy());
				player.getInventory().updateItems();
				player.getInventory().updateItems(); // a second time changes nothing
				check.accept(player.getInventory().getStack(slot).isOf(ModAutomation.NURSERY_FLOOR.asItem()) && has(ModAutomation.NURSERY_FLOOR.asItem()) == 40
					&& has(stack.getItem()) == 0 && has(f.item) == (f.fluid ? 0 : 40), id + " in slot " + slot + " turns into 40 plain floors" + (f.fluid ? "" : " and 40 fillings"));
			}
			// no room: the filling lands at your feet
			player.getInventory().clear();
			for (int slot = 0; slot < 36; slot++) player.getInventory().setStack(slot, new ItemStack(Items.IRON_SHOVEL));
			player.getInventory().setStack(5, stack.copy());
			player.refreshPositionAndAngles(Vec3d.ofCenter(at), 0, 0);
			player.getInventory().updateItems();
			check.accept(has(ModAutomation.NURSERY_FLOOR.asItem()) == 40 && dropped(f.item) == (f.fluid ? 0 : 40), id + " with a full inventory: the filling drops, " + dropped(f.item));
		}
	}

	private List<BlockPos> floors() { return List.of(at, at.add(1, 0, 0), at.add(0, 0, 1), at.add(1, 0, 1)); }

	private boolean formed() {
		BlockState s = world.getBlockState(at);
		return s.getBlock() instanceof NurseryBlock && s.get(NurseryBlock.FORMED);
	}
}
