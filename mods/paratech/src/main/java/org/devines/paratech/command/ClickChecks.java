package org.devines.paratech.command;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.LecternBlock;
import net.minecraft.block.RespawnAnchorBlock;
import net.minecraft.block.VaultBlock;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.BrushableBlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.JukeboxBlockEntity;
import net.minecraft.block.entity.LecternBlockEntity;
import net.minecraft.block.enums.BlockFace;
import net.minecraft.block.enums.DoubleBlockHalf;
import net.minecraft.block.enums.VaultState;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.decoration.ItemFrameEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.entity.passive.SheepEntity;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.registry.Registries;
import net.minecraft.state.property.Properties;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.village.VillagerProfession;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.BreakingMachineBlock;
import org.devines.paratech.machine.HandiworkMachineBlockEntity;
import org.devines.paratech.machine.HandiworkMachineBlockEntity.Click;
import org.devines.paratech.screen.HandiworkScreenHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

import static org.devines.paratech.machine.HandiworkMachineBlockEntity.SLOT_OFF_HAND;
import static org.devines.paratech.machine.WorkBlockEntity.SLOT_INPUT;
import static org.devines.paratech.machine.WorkBlockEntity.SLOT_OUTPUT;

/** The external handiwork machine: rigs of machines that face whoever looks at them, and the part of {@link Selftest} that clicks all sorts of things. */
final class ClickChecks {
	private static final String TURTLES = "cheloniculture";

	// ---- rigs --------------------------------------------------------------------------------------------------------------

	private static HandiworkMachineBlockEntity machine(Rig rig, int r, ItemStack main, ItemStack off) {
		if (rig.world.getBlockEntity(rig.at(5, r, 0)) instanceof HandiworkMachineBlockEntity old) old.clear();
		rig.set(5, r, 0, Blocks.AIR);
		rig.set(5, r, 0, ModBlocks.HANDIWORK_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, rig.forward.getOpposite()));
		HandiworkMachineBlockEntity machine = rig.be(5, r, 0, HandiworkMachineBlockEntity.class);
		machine.setExternal(true);
		machine.setStack(SLOT_INPUT, main);
		machine.setStack(SLOT_OFF_HAND, off);
		return machine;
	}

	private static HandiworkMachineBlockEntity station(Rig rig, int r, ItemStack main, ItemStack off) {
		rig.set(6, r, 0, ModBlocks.CREATIVE_GENERATOR);
		return machine(rig, r, main, off);
	}

	/** Left to right: a log to strip, suspicious sand with a diamond in it, dirt to till, a door that goes by the button beside its machine, a vault (stand within four blocks to wake it). */
	static List<ItemStack> blocks(Rig rig) {
		rig.clear(1, 7, -8, 8, 4);
		rig.set(4, -6, 0, Blocks.OAK_LOG);
		station(rig, -6, new ItemStack(Items.IRON_AXE), ItemStack.EMPTY);
		sand(rig, -3);
		station(rig, -3, new ItemStack(Items.BRUSH), ItemStack.EMPTY);
		rig.set(4, 0, 0, Blocks.DIRT);
		station(rig, 0, new ItemStack(Items.IRON_HOE), ItemStack.EMPTY);
		door(rig, 3);
		station(rig, 3, ItemStack.EMPTY, ItemStack.EMPTY).setOnSignal(true);
		rig.set(5, 4, 0, Blocks.STONE_BUTTON.getDefaultState().with(Properties.BLOCK_FACE, BlockFace.FLOOR));
		rig.set(4, 6, 0, Blocks.VAULT);
		station(rig, 6, new ItemStack(Items.TRIAL_KEY, 4), ItemStack.EMPTY);
		return List.of(new ItemStack(Items.OAK_LOG, 16), new ItemStack(Items.SHEARS), new ItemStack(Items.GLASS_BOTTLE, 16), new ItemStack(Items.BUCKET, 16), new ItemStack(Items.LEVER, 4));
	}

	private static void sand(Rig rig, int r) {
		rig.set(4, r, 0, Blocks.SUSPICIOUS_SAND);
		NbtCompound nbt = new NbtCompound();
		nbt.put("item", new ItemStack(Items.DIAMOND).toNbt(rig.world.getRegistryManager()));
		rig.be(4, r, 0, BrushableBlockEntity.class).read(nbt, rig.world.getRegistryManager());
	}

	private static void door(Rig rig, int r) {
		BlockState door = Blocks.OAK_DOOR.getDefaultState();
		rig.world.setBlockState(rig.at(4, r, 0), door.with(DoorBlock.FACING, rig.forward), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
		rig.world.setBlockState(rig.at(4, r, 1), door.with(DoorBlock.FACING, rig.forward).with(DoorBlock.HALF, DoubleBlockHalf.UPPER), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	/** Left to right, each in a glass pen: a sheep and shears, a cow and buckets, a pig and a saddle, and with Cheloniculture a turtle, tagging pliers and name tags. */
	static List<ItemStack> mobs(Rig rig) {
		rig.clear(1, 7, -8, 8, 4);
		pen(rig, -6, EntityType.SHEEP);
		station(rig, -6, new ItemStack(Items.SHEARS), ItemStack.EMPTY);
		pen(rig, -2, EntityType.COW);
		station(rig, -2, new ItemStack(Items.BUCKET, 4), ItemStack.EMPTY);
		pen(rig, 2, EntityType.PIG);
		station(rig, 2, new ItemStack(Items.SADDLE), ItemStack.EMPTY);
		if (turtles()) {
			pen(rig, 6, EntityType.TURTLE);
			station(rig, 6, pliers(), new ItemStack(Items.NAME_TAG, 2));
		}
		return List.of(new ItemStack(Items.SHEEP_SPAWN_EGG, 4), new ItemStack(Items.COW_SPAWN_EGG, 4), new ItemStack(Items.BUCKET, 16), new ItemStack(Items.WHEAT, 16), new ItemStack(Items.LEVER, 4));
	}

	private static boolean turtles() { return PackCore.isEnabled(TURTLES) && Registries.ITEM.containsId(Identifier.of(TURTLES, "tagging_pliers")); }
	private static ItemStack pliers() { return new ItemStack(Registries.ITEM.get(Identifier.of(TURTLES, "tagging_pliers"))); }

	private static void pen(Rig rig, int r, EntityType<? extends MobEntity> type) {
		for (int u = 0; u <= 1; u++) for (int[] at : new int[][]{{4, r - 1}, {4, r + 1}, {3, r}, {5, r}}) rig.set(at[0], at[1], u, Blocks.GLASS);
		rig.set(4, r, 2, Blocks.GLASS);
		Rigs.monster(rig, type, 4, r);
	}

	// ---- checks ------------------------------------------------------------------------------------------------------------

	/** What is in the machines' outputs, added up. */
	private static int got(HandiworkMachineBlockEntity machine, Item item) { return IntStream.range(SLOT_OUTPUT, SLOT_OFF_HAND).mapToObj(machine::getStack).filter(s -> s.isOf(item)).mapToInt(ItemStack::getCount).sum(); }
	private static boolean nothing(HandiworkMachineBlockEntity machine) { return IntStream.range(SLOT_OUTPUT, SLOT_OFF_HAND).allMatch(i -> machine.getStack(i).isEmpty()); }
	private static void run(HandiworkMachineBlockEntity machine, Rig r, int ticks) { for (int i = 0; i < ticks && !machine.isRemoved(); i++) machine.serverTick(r.world); }
	private static List<Entity> around(Rig r) { return r.world.getOtherEntities(null, new Box(r.at(4, 0, 0)).expand(9), e -> !(e instanceof PlayerEntity)); }
	private static int lying(Rig r) { return (int) around(r).stream().filter(e -> e instanceof ItemEntity).count(); }

	/** A fresh machine on the bench with power for four clicks; give it time for one. */
	private static HandiworkMachineBlockEntity once(Rig r, ItemStack main, ItemStack off) {
		around(r).stream().filter(e -> e instanceof ItemEntity).forEach(Entity::discard); // from what was there before
		HandiworkMachineBlockEntity machine = machine(r, 0, main, off);
		machine.setEnergy(1_000);
		run(machine, r, Rf.CLICK_TICKS);
		return machine;
	}

	private static HandiworkMachineBlockEntity once(Rig r, Item main) { return once(r, new ItemStack(main), ItemStack.EMPTY); }

	private static void paid(HandiworkMachineBlockEntity machine, int clicks, String what, BiConsumer<Boolean, String> check) {
		check.accept(machine.getEnergy() == 1_000 - 250 * clicks && machine.click() == (clicks == 0 ? Click.REFUSED : Click.WORKING), what + " is " + clicks + " clicks' worth, paid " + (1_000 - machine.getEnergy()) + ", " + machine.click());
	}

	/** A click that does nothing is free, and leaves what was in the machine. */
	private static void idle(Rig r, ItemStack main, String what, BiConsumer<Boolean, String> check) {
		ItemStack was = main.copy();
		HandiworkMachineBlockEntity machine = once(r, main, ItemStack.EMPTY);
		paid(machine, 0, what, check);
		check.accept(ItemStack.areEqual(machine.getStack(SLOT_INPUT), was) && nothing(machine) && lying(r) == 0, what + " changes nothing, got " + machine.getStack(SLOT_INPUT));
	}

	private static void clear(Rig r) {
		around(r).forEach(Entity::discard);
		r.clear(1, 7, -8, 8, 4);
		around(r).forEach(Entity::discard);
	}

	static void run(Rig blocks, BiConsumer<Boolean, String> check) {
		try {
			shown(blocks, check);
			clear(blocks);
			blocks(blocks, check);
			clear(blocks);
			mobs(blocks);
			shownMobs(blocks, check);
			clear(blocks);
			creatures(blocks, check);
			clear(blocks);
			running(blocks, check);
			clear(blocks);
			blast(blocks, check);
		} finally { clear(blocks); }
	}

	/** The first rig, as it is for a tester. */
	private static void shown(Rig r, BiConsumer<Boolean, String> check) {
		Rig.fastForward(r.world, r.at(5, 0, 0), 9, 60);
		check.accept(r.get(4, -6, 0).isOf(Blocks.STRIPPED_OAK_LOG), "an axe strips the log, got " + r.get(4, -6, 0));
		check.accept(r.get(4, 0, 0).isOf(Blocks.FARMLAND), "a hoe tills the dirt, got " + r.get(4, 0, 0));
		check.accept(r.get(4, -3, 0).isOf(Blocks.SUSPICIOUS_SAND), "brushing takes its time");
		Rig.fastForward(r.world, r.at(5, 0, 0), 9, 70);
		HandiworkMachineBlockEntity brush = r.be(5, -3, 0, HandiworkMachineBlockEntity.class);
		check.accept(r.get(4, -3, 0).isOf(Blocks.SAND) && got(brush, Items.DIAMOND) == 1 && brush.getStack(SLOT_INPUT).getDamage() == 1, "then the diamond is out, got " + got(brush, Items.DIAMOND));
		check.accept(!r.get(4, 3, 0).get(DoorBlock.OPEN), "the door waits for its button");
		for (boolean open : new boolean[]{true, false}) {
			r.world.setBlockState(r.at(5, 4, 0), r.get(5, 4, 0).with(Properties.POWERED, true));
			Rig.fastForward(r.world, r.at(5, 0, 0), 9, 30);
			check.accept(r.get(4, 3, 0).get(DoorBlock.OPEN) == open && r.get(4, 3, 1).get(DoorBlock.OPEN) == open, "a press of it is one click, open " + open);
			r.world.setBlockState(r.at(5, 4, 0), r.get(5, 4, 0).with(Properties.POWERED, false));
			Rig.fastForward(r.world, r.at(5, 0, 0), 9, 5);
		}
		vault(r, check);
	}

	private static void vault(Rig r, BiConsumer<Boolean, String> check) {
		HandiworkMachineBlockEntity keys = r.be(5, 6, 0, HandiworkMachineBlockEntity.class);
		check.accept(keys.getStack(SLOT_INPUT).getCount() == 4, "a vault asleep takes no key");
		UUID[] owners = {UUID.nameUUIDFromBytes(new byte[]{95, 1}), UUID.nameUUIDFromBytes(new byte[]{95, 2})};
		int[] left = {3, 3, 2};
		for (int i = 0; i < 3; i++) { // one's, the same one's again, another's
			r.world.setBlockState(r.at(4, 6, 0), r.get(4, 6, 0).with(VaultBlock.VAULT_STATE, VaultState.ACTIVE));
			NbtCompound nbt = keys.createNbt(r.world.getRegistryManager());
			nbt.putUuid("Owner", owners[i / 2]);
			keys.read(nbt, r.world.getRegistryManager());
			keys.setEnergy(1_000);
			run(keys, r, 2 * Rf.CLICK_TICKS);
			check.accept(keys.getStack(SLOT_INPUT).getCount() == left[i] && keys.getEnergy() == (i == 1 ? 1_000 : 750), "a vault opens once for each owner of a machine: " + keys.getStack(SLOT_INPUT).getCount() + " keys and " + keys.getEnergy() + " RF left after " + (i + 1));
		}
	}

	private static void blocks(Rig r, BiConsumer<Boolean, String> check) {
		Object[] tools = {Items.IRON_SHOVEL, Blocks.GRASS_BLOCK, Blocks.DIRT_PATH, Items.IRON_AXE, Blocks.OXIDIZED_COPPER, Blocks.WEATHERED_COPPER, Items.SHEARS, Blocks.PUMPKIN, Blocks.CARVED_PUMPKIN, Items.HONEYCOMB, Blocks.COPPER_BLOCK, Blocks.WAXED_COPPER_BLOCK};
		for (int i = 0; i < tools.length; i += 3) {
			r.set(4, 0, 0, (Block) tools[i + 1]);
			HandiworkMachineBlockEntity machine = once(r, (Item) tools[i]);
			check.accept(r.get(4, 0, 0).isOf((Block) tools[i + 2]), tools[i] + " makes " + tools[i + 2] + ", got " + r.get(4, 0, 0));
			paid(machine, 1, tools[i] + " on " + tools[i + 1], check);
			ItemStack tool = machine.getStack(SLOT_INPUT);
			check.accept(tools[i] == Items.HONEYCOMB ? tool.isEmpty() : tool.getDamage() == 1, "and is used as by a player, got " + tool);
			if (tools[i] == Items.SHEARS) check.accept(got(machine, Items.PUMPKIN_SEEDS) == 4 && lying(r) == 0, "what falls out is kept, got " + got(machine, Items.PUMPKIN_SEEDS));
		}
		for (Block b : new Block[]{Blocks.OAK_TRAPDOOR, Blocks.OAK_FENCE_GATE, Blocks.LEVER}) {
			r.set(4, 0, 0, b.getDefaultState().contains(Properties.BLOCK_FACE) ? b.getDefaultState().with(Properties.BLOCK_FACE, BlockFace.FLOOR) : b.getDefaultState());
			BlockState before = r.get(4, 0, 0);
			paid(once(r, Items.AIR), 1, "an empty hand on " + b, check);
			check.accept(r.get(4, 0, 0) != before, "and it opens, or turns on");
		}
		r.set(4, 0, 0, Blocks.STONE);
		for (Item item : new Item[]{Items.AIR, Items.BRUSH, Items.IRON_PICKAXE, Items.BREAD, Items.BOW, Items.ENDER_PEARL, Items.IRON_CHESTPLATE, Items.WATER_BUCKET, Items.OAK_BOAT, Items.DIRT}) idle(r, new ItemStack(item), item + " on stone", check);
		for (Block b : new Block[]{Blocks.CHEST, Blocks.CRAFTING_TABLE, Blocks.ENDER_CHEST, ModBlocks.ALLOY_MACHINE, ModBlocks.HANDIWORK_MACHINE, Blocks.IRON_DOOR, Blocks.LECTERN, Blocks.OAK_SIGN, Blocks.RED_BED}) {
			r.world.setBlockState(r.at(4, 0, 0), b.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			idle(r, ItemStack.EMPTY, "an empty hand on " + b, check);
		}
		r.set(4, 0, 0, Blocks.LECTERN.getDefaultState().with(LecternBlock.HAS_BOOK, true));
		r.be(4, 0, 0, LecternBlockEntity.class).setBook(new ItemStack(Items.WRITTEN_BOOK));
		idle(r, ItemStack.EMPTY, "a book on a lectern", check);
		r.set(4, 0, 0, Blocks.AIR);

		// a record in and out again, on and on: always one of it
		r.set(4, 0, 0, Blocks.JUKEBOX);
		HandiworkMachineBlockEntity machine = once(r, Items.MUSIC_DISC_CAT);
		check.accept(!r.be(4, 0, 0, JukeboxBlockEntity.class).isEmpty() && machine.getStack(SLOT_INPUT).isEmpty() && nothing(machine), "a record goes in");
		r.be(4, 0, 0, JukeboxBlockEntity.class).getManager().stopPlaying(r.world, r.get(4, 0, 0));
		run(machine, r, 20);
		check.accept(r.be(4, 0, 0, JukeboxBlockEntity.class).isEmpty() && got(machine, Items.MUSIC_DISC_CAT) == 1 && lying(r) == 0, "and comes out, once, got " + got(machine, Items.MUSIC_DISC_CAT));

		// fluids: what is filled comes out one by one, the empty ones stay
		r.set(4, 0, 0, Blocks.WATER);
		machine = once(r, new ItemStack(Items.BUCKET, 3), ItemStack.EMPTY);
		check.accept(got(machine, Items.WATER_BUCKET) == 1 && machine.getStack(SLOT_INPUT).getCount() == 2 && r.get(4, 0, 0).getFluidState().isEmpty(), "a bucket takes up water, got " + got(machine, Items.WATER_BUCKET));
		r.set(4, 0, 0, Blocks.WATER_CAULDRON.getDefaultState().with(Properties.LEVEL_3, 3));
		machine = once(r, new ItemStack(Items.GLASS_BOTTLE), ItemStack.EMPTY);
		check.accept(got(machine, Items.POTION) == 1 && machine.getStack(SLOT_INPUT).isEmpty() && r.get(4, 0, 0).get(Properties.LEVEL_3) == 2, "a bottle fills at a cauldron");

		// worn out, it is gone
		ItemStack axe = new ItemStack(Items.IRON_AXE);
		axe.setDamage(axe.getMaxDamage() - 1);
		r.set(4, 0, 0, Blocks.OAK_LOG);
		machine = once(r, axe, ItemStack.EMPTY);
		check.accept(r.get(4, 0, 0).isOf(Blocks.STRIPPED_OAK_LOG) && machine.getStack(SLOT_INPUT).isEmpty() && nothing(machine), "a tool on its last use breaks");

		// the off hand is for when the main hand can't
		r.set(4, 0, 0, Blocks.OAK_LOG);
		machine = once(r, new ItemStack(Items.STICK), new ItemStack(Items.IRON_AXE));
		check.accept(r.get(4, 0, 0).isOf(Blocks.STRIPPED_OAK_LOG) && machine.getStack(SLOT_OFF_HAND).getDamage() == 1 && machine.getStack(SLOT_INPUT).isOf(Items.STICK), "the off hand does what the main hand can't");

		// brushed by itself: the price of one click for the whole of it
		sand(r, 0);
		machine = once(r, Items.BRUSH);
		run(machine, r, 94);
		check.accept(r.get(4, 0, 0).isOf(Blocks.SUSPICIOUS_SAND) && machine.getEnergy() == 1_000, "after 94 ticks of brushing it isn't done or paid for");
		run(machine, r, 1);
		check.accept(r.get(4, 0, 0).isOf(Blocks.SAND) && got(machine, Items.DIAMOND) == 1 && lying(r) == 0, "after 95 it is");
		paid(machine, 1, "brushing", check);
	}

	/** The second rig, with a few more rounds than there is work for. */
	private static void shownMobs(Rig r, BiConsumer<Boolean, String> check) {
		Rig.fastForward(r.world, r.at(5, 0, 0), 9, 200);
		HandiworkMachineBlockEntity shears = r.be(5, -6, 0, HandiworkMachineBlockEntity.class), buckets = r.be(5, -2, 0, HandiworkMachineBlockEntity.class), saddle = r.be(5, 2, 0, HandiworkMachineBlockEntity.class);
		int wool = IntStream.range(SLOT_OUTPUT, SLOT_OFF_HAND).map(i -> shears.getStack(i).getCount()).sum();
		check.accept(around(r).stream().anyMatch(e -> e instanceof SheepEntity s && s.isSheared()) && wool >= 1 && wool <= 3 && shears.getStack(SLOT_INPUT).getDamage() == 1 && shears.click() == Click.REFUSED, "the sheep is shorn once, got " + wool + " wool");
		check.accept(got(buckets, Items.MILK_BUCKET) == 4 && buckets.getStack(SLOT_INPUT).isEmpty() && buckets.click() == Click.REFUSED, "four buckets of milk, got " + got(buckets, Items.MILK_BUCKET));
		check.accept(around(r).stream().anyMatch(e -> e instanceof PigEntity p && p.isSaddled() && !p.hasPassengers()) && saddle.getStack(SLOT_INPUT).isEmpty() && saddle.click() == Click.REFUSED, "the pig wears the saddle, and nobody gets on");
		if (turtles()) {
			HandiworkMachineBlockEntity tags = r.be(5, 6, 0, HandiworkMachineBlockEntity.class);
			check.accept(tags.getStack(SLOT_OFF_HAND).getCount() == 1 && tags.click() == Click.REFUSED && ItemStack.areEqual(tags.getStack(SLOT_INPUT), pliers()), "the turtle gets one tag, " + tags.getStack(SLOT_OFF_HAND).getCount() + " left, " + tags.click());
		}
		check.accept(lying(r) == 0, "and nothing is left on the ground");
	}

	private static void creatures(Rig r, BiConsumer<Boolean, String> check) {
		VillagerEntity villager = (VillagerEntity) Rigs.monster(r, EntityType.VILLAGER, 4, 0);
		villager.setVillagerData(villager.getVillagerData().withProfession(VillagerProfession.FARMER));
		idle(r, ItemStack.EMPTY, "a villager with something to sell", check);
		check.accept(!villager.getOffers().isEmpty() && !villager.hasCustomer(), "and isn't kept busy by it");
		villager.discard();

		MobEntity cow = Rigs.monster(r, EntityType.COW, 4, 0);
		idle(r, new ItemStack(Items.LEAD, 2), "a lead", check);
		check.accept(!cow.isLeashed(), "nobody leads the cow");
		ItemStack tag = new ItemStack(Items.NAME_TAG, 2);
		tag.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Bessie"));
		HandiworkMachineBlockEntity machine = once(r, tag, ItemStack.EMPTY);
		check.accept(cow.hasCustomName() && machine.getStack(SLOT_INPUT).getCount() == 1, "a name tag names it");
		for (int i = SLOT_OUTPUT; i < SLOT_OFF_HAND; i++) machine.setStack(i, new ItemStack(Items.DIRT));
		machine.setStack(SLOT_INPUT, new ItemStack(Items.BUCKET, 2));
		int before = machine.getEnergy();
		run(machine, r, 60);
		check.accept(machine.click() == Click.FULL && machine.getStack(SLOT_INPUT).getCount() == 2 && machine.getEnergy() == before, "without a free slot it doesn't click, " + machine.click());
		machine.setStack(SLOT_OUTPUT + 3, ItemStack.EMPTY);
		run(machine, r, 30);
		check.accept(got(machine, Items.MILK_BUCKET) == 1 && machine.getStack(SLOT_INPUT).getCount() == 1 && lying(r) == 0, "with one it does, once");
		cow.discard();

		PlayerEntity owner = new MemeticSelftest.Patient(r.world);
		WolfEntity wolf = (WolfEntity) Rigs.monster(r, EntityType.WOLF, 4, 0);
		machine = machine(r, 0, new ItemStack(Items.BONE, 64), ItemStack.EMPTY);
		NbtCompound nbt = machine.createNbt(r.world.getRegistryManager());
		nbt.putUuid("Owner", owner.getUuid());
		machine.read(nbt, r.world.getRegistryManager());
		for (int i = 0; i < 64 && !wolf.isTamed(); i++) { machine.setEnergy(1_000); run(machine, r, 20); }
		check.accept(wolf.isTamed() && owner.getUuid().equals(wolf.getOwnerUuid()), "a wolf it tames belongs to whoever placed it");
		wolf.discard();

		for (EntityType<?> type : new EntityType<?>[]{EntityType.MINECART, EntityType.OAK_BOAT, EntityType.ARMOR_STAND}) {
			Entity e = type.create(r.world, SpawnReason.COMMAND);
			e.refreshPositionAndAngles(r.at(4, 0, 0).toBottomCenterPos(), 0, 0);
			r.world.spawnEntity(e);
			idle(r, ItemStack.EMPTY, "an empty hand on " + type, check);
			check.accept(!e.hasPassengers() && !e.isRemoved(), "nobody gets on");
			e.discard();
		}
		r.set(3, 0, 0, Blocks.STONE);
		ItemFrameEntity frame = new ItemFrameEntity(r.world, r.at(4, 0, 0), r.forward);
		r.world.spawnEntity(frame);
		machine = once(r, Items.EMERALD);
		check.accept(frame.getHeldItemStack().isOf(Items.EMERALD) && machine.getStack(SLOT_INPUT).isEmpty() && nothing(machine), "an emerald goes in a frame");
		run(machine, r, 20);
		check.accept(frame.getRotation() == 1 && machine.getEnergy() == 500, "and is turned by the next click, got " + frame.getRotation());
		frame.discard();
		r.set(3, 0, 0, Blocks.AIR);
	}

	/** When it runs and when not, and its slots, settings and saves. */
	private static void running(Rig r, BiConsumer<Boolean, String> check) {
		HandiworkMachineBlockEntity machine = once(r, Items.STICK);
		check.accept(machine.click() == Click.NOTHING && machine.getEnergy() == 1_000, "with nothing in front it waits");
		machine.setStack(SLOT_INPUT, ItemStack.EMPTY);
		r.set(4, 0, 0, Blocks.OAK_TRAPDOOR);
		machine = once(r, Items.AIR);
		run(machine, r, 40);
		check.accept(machine.getEnergy() == 250 && r.get(4, 0, 0).get(Properties.OPEN) && machine.getCachedState().get(AlloyFurnaceBlock.LIT), "it clicks once a second, left " + machine.getEnergy());
		r.set(5, 0, 1, Blocks.REDSTONE_BLOCK);
		run(machine, r, 40);
		check.accept(machine.getEnergy() == 250 && machine.click() == Click.REDSTONE && !r.be(5, 0, 0, HandiworkMachineBlockEntity.class).getCachedState().get(AlloyFurnaceBlock.LIT), "a signal stops it, " + machine.click());
		machine.setOnSignal(true);
		run(machine, r, 40);
		check.accept(machine.getEnergy() == 250 && machine.click() == Click.WAITING, "set to go by signals, it waits for a new one, " + machine.click());
		r.set(5, 0, 1, Blocks.AIR);
		run(machine, r, 40);
		r.set(5, 0, 1, Blocks.REDSTONE_BLOCK);
		run(machine, r, 40);
		check.accept(machine.getEnergy() == 0 && !r.get(4, 0, 0).get(Properties.OPEN), "and clicks once for it, left " + machine.getEnergy());
		r.set(5, 0, 1, Blocks.AIR);
		run(machine, r, 2);
		r.set(5, 0, 1, Blocks.REDSTONE_BLOCK);
		run(machine, r, 2);
		check.accept(machine.click() == Click.POWER && !r.get(4, 0, 0).get(Properties.OPEN), "without power a signal does nothing, " + machine.click());
		r.set(5, 0, 1, Blocks.AIR);
		r.set(4, 0, 0, Blocks.AIR);

		// up and down
		for (Direction d : new Direction[]{Direction.UP, Direction.DOWN}) {
			int u = d == Direction.UP ? 0 : 2;
			r.set(2, 0, u, ModBlocks.HANDIWORK_MACHINE.getDefaultState().with(BreakingMachineBlock.FACING, d));
			r.set(2, 0, 1, Blocks.WATER);
			machine = r.be(2, 0, u, HandiworkMachineBlockEntity.class);
			machine.setExternal(true);
			machine.setEnergy(1_000);
			machine.setStack(SLOT_INPUT, new ItemStack(Items.BUCKET));
			run(machine, r, 20);
			check.accept(got(machine, Items.WATER_BUCKET) == 1, "it clicks " + d.asString() + " as well");
			r.set(2, 0, 1, Blocks.AIR);
			r.set(2, 0, u, Blocks.AIR);
		}
		around(r).forEach(Entity::discard);

		machine = machine(r, 0, ItemStack.EMPTY, ItemStack.EMPTY);
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.BUCKET, 5), Direction.UP).isEmpty() && machine.getStack(SLOT_INPUT).getCount() == 5 && machine.getStack(SLOT_OFF_HAND).isEmpty(), "a hopper fills the main hand");
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.NAME_TAG), Direction.UP).getCount() == 1, "and doesn't start the off hand");
		machine.setStack(SLOT_OFF_HAND, new ItemStack(Items.NAME_TAG));
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.NAME_TAG), Direction.UP).isEmpty() && machine.getStack(SLOT_OFF_HAND).getCount() == 2, "but tops it up");
		check.accept(!machine.canExtract(SLOT_INPUT, ItemStack.EMPTY, Direction.DOWN) && !machine.canExtract(SLOT_OFF_HAND, ItemStack.EMPTY, Direction.DOWN) && machine.canExtract(SLOT_OFF_HAND - 1, ItemStack.EMPTY, Direction.DOWN), "and takes only what the clicks gave");

		check.accept(!machine.getCachedState().isSolidBlock(r.world, machine.getPos()), "it passes no signal on to a door in front");

		// saved whole; one from before all this is internal and has its items
		var registries = r.world.getRegistryManager();
		machine.setOnSignal(true);
		PlayerEntity player = new MemeticSelftest.Patient(r.world);
		NbtCompound nbt = machine.createNbtWithIdentifyingData(registries);
		nbt.putUuid("Owner", player.getUuid());
		HandiworkMachineBlockEntity again = (HandiworkMachineBlockEntity) BlockEntity.createFromNbt(machine.getPos(), machine.getCachedState(), nbt, registries);
		check.accept(again != null && again.external() && again.onSignal() && player.getUuid().equals(again.owner()) && again.getStack(SLOT_OFF_HAND).getCount() == 2, "its settings, owner and items are saved");
		NbtCompound old = new NbtCompound();
		old.putString("id", "paratech:handiwork_machine");
		old.putInt("Energy", 5_000);
		old.putInt("Progress", 77);
		old.put("Items", new net.minecraft.nbt.NbtList());
		NbtCompound book = (NbtCompound) new ItemStack(ModItems.GUIDE_TO_HIDE_TANNING).toNbt(registries);
		book.putByte("Slot", (byte) 0);
		old.getList("Items", net.minecraft.nbt.NbtElement.COMPOUND_TYPE).add(book);
		HandiworkMachineBlockEntity before = (HandiworkMachineBlockEntity) BlockEntity.createFromNbt(machine.getPos(), machine.getCachedState(), old, registries);
		check.accept(before != null && !before.external() && before.getEnergy() == 5_000 && before.getStack(SLOT_INPUT).isOf(ModItems.GUIDE_TO_HIDE_TANNING) && before.gui.get(2) == 77, "a machine from before is internal and goes on reading");

		HandiworkScreenHandler screen = new HandiworkScreenHandler(0, player.getInventory(), machine, machine.gui);
		check.accept(screen.external() && screen.onSignal() && screen.slots.get(SLOT_OFF_HAND).isEnabled() && screen.slots.get(SLOT_OFF_HAND).canInsert(new ItemStack(Items.STICK)), "the screen knows");
		machine.setStack(SLOT_OFF_HAND, ItemStack.EMPTY);
		check.accept(screen.onButtonClick(player, HandiworkScreenHandler.SWITCH_MODE) && !machine.external() && !screen.external() && !screen.slots.get(SLOT_OFF_HAND).isEnabled() && !screen.slots.get(SLOT_OUTPUT + 1).isEnabled() && screen.slots.get(SLOT_OUTPUT).isEnabled()
			&& !screen.onButtonClick(player, HandiworkScreenHandler.SWITCH_SIGNAL), "its button makes it internal, with one slot in and one out");
		check.accept(!machine.isValid(SLOT_INPUT, new ItemStack(Items.STICK)) && !machine.isValid(SLOT_OFF_HAND, new ItemStack(Items.STICK)), "internal, it takes only what it works on");
		machine.clear();
	}

	/** It clicks a charged respawn anchor, which blows it up with what was in its hands. All in obsidian. */
	private static void blast(Rig r, BiConsumer<Boolean, String> check) {
		r.fill(3, 6, -1, 1, 0, 2, Blocks.OBSIDIAN);
		r.fill(3, 6, -1, 1, -1, -1, Blocks.OBSIDIAN);
		r.set(4, 0, 0, Blocks.RESPAWN_ANCHOR.getDefaultState().with(RespawnAnchorBlock.CHARGES, 4));
		HandiworkMachineBlockEntity machine = machine(r, 0, new ItemStack(Items.STICK, 7), new ItemStack(Items.DIAMOND, 3));
		machine.setStack(SLOT_OUTPUT, new ItemStack(Items.EMERALD, 5));
		machine.setEnergy(1_000);
		run(machine, r, 20);
		int[] n = new int[3];
		Item[] items = {Items.STICK, Items.DIAMOND, Items.EMERALD};
		List<ItemStack> lying = new ArrayList<>();
		for (Entity e : around(r)) if (e instanceof ItemEntity i) lying.add(i.getStack());
		for (ItemStack s : lying) for (int i = 0; i < 3; i++) if (s.isOf(items[i])) n[i] += s.getCount();
		check.accept(machine.isRemoved() && n[0] == 7 && n[1] == 3 && n[2] == 5, "a machine that blows itself up loses and doubles nothing, got " + lying);
		r.fill(3, 6, -1, 1, 0, 2, Blocks.AIR);
	}

	private ClickChecks() {}
}
