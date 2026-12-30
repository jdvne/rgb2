package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ChiseledBookshelfBlock;
import net.minecraft.block.PillarBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.block.entity.ChiseledBookshelfBlockEntity;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.block.enums.SlabType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemConvertible;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.Language;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.random.Random;
import org.devines.paratech.GuideItem;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Rf;
import org.devines.paratech.machine.AlloyFurnaceBlock;
import org.devines.paratech.machine.BreakingMachineBlock;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.FurnaceMachineBlockEntity;
import org.devines.paratech.machine.HandiworkMachineBlockEntity;
import org.devines.paratech.machine.MachineBlockEntity;
import org.devines.paratech.machine.PlacingMachineBlockEntity;
import org.devines.paratech.machine.WorkBlockEntity;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.LibraryLayout;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** The part of {@link Selftest} for the Quiet Library, its Guide, and the handiwork, furnace and placing machines. */
final class LibraryChecks {
	private static final String DESCRIPTION = "A book with mundane descriptions of tanning leather. When reading the book, one can find slivers of copper between the pages... on every read.";

	static void run(ServerWorld world, BiFunction<String, Integer, Rig> rig, BiConsumer<Boolean, String> check) {
		recipes(world, check);
		guide(world, check);
		layouts(check);
		library(rig.apply("library", 0), check);
		PoemChecks.run(rig.apply("library_poems", 0), check);
		biomes(world, check);
		handiwork(rig.apply("handiwork", 600), check);
		furnace(rig.apply("furnace_machine", 1_700), check);
		placing(rig.apply("placing", 40), check);
		facingBreaker(rig.apply("placing_breaking", 1_600), check);
	}

	private static void recipes(ServerWorld world, BiConsumer<Boolean, String> check) {
		Object[] key = {'I', Items.IRON_INGOT, 'c', ModItems.IRON_COG, 'g', ModItems.GOLD_COIL, 'u', ModItems.COPPER_COIL, 'm', ModItems.BASIC_MACHINE_CORE, 'b', ModItems.IRON_GEARBOX,
			'j', ModItems.DIAMOND_JEWEL, 'r', ModItems.REDSTONE_JEWEL, 'n', ModItems.NETHERITE_COG, 'e', ModItems.ELECTRONUM_COIL, 'U', Items.COPPER_INGOT, '*', ModItems.COPPER_NUGGET};
		Object[] crafts = {"cgcumuIuI", ModBlocks.HANDIWORK_MACHINE, 1, "IgIgmgbjb", ModBlocks.FURNACE_MACHINE, 1, "rnremebjb", ModBlocks.PLACING_MACHINE, 1, "U........", ModItems.COPPER_NUGGET, 9, "*********", Items.COPPER_INGOT, 1};
		for (int i = 0; i < crafts.length; i += 3) {
			ItemStack out = Selftest.craft(world, (String) crafts[i], key);
			check.accept(out.isOf(((ItemConvertible) crafts[i + 1]).asItem()) && out.getCount() == (int) crafts[i + 2], crafts[i] + " crafts " + crafts[i + 1] + ", got " + out);
		}
	}

	private static void guide(ServerWorld world, BiConsumer<Boolean, String> check) {
		ItemStack book = new ItemStack(ModItems.GUIDE_TO_HIDE_TANNING);
		String text = IntStream.rangeClosed(1, GuideItem.LINES).mapToObj(i -> Language.getInstance().get("tooltip.paratech.guide_" + i)).collect(Collectors.joining(" "));
		check.accept(text.equals(DESCRIPTION), "the Guide has Noah's description, got " + text);
		check.accept(book.isIn(ItemTags.BOOKSHELF_BOOKS) && book.getMaxCount() == 1, "the Guide fits a chiseled bookshelf");
		FakePlayer player = FakePlayer.get(world);
		BlockPos at = world.getSpawnPos().withY(250);
		player.refreshPositionAndAngles(at, 0, 0);
		player.setStackInHand(Hand.MAIN_HAND, book);
		check.accept(book.getMaxUseTime(player) == 600, "reading the Guide takes 30 seconds");
		GuideItem.HURRIED.add(player.getUuid());
		check.accept(book.getMaxUseTime(player) == Rf.GUIDE_HURRIED_TICKS, "/paratech read hurries it");
		for (int i = 1; i <= 3; i++) {
			player.setCurrentHand(Hand.MAIN_HAND);
			check.accept(player.isUsingItem() && player.getItemUseTimeLeft() == (i == 1 ? Rf.GUIDE_HURRIED_TICKS : 600), "read " + i + " starts afresh");
			book = book.finishUsing(world, player);
			player.stopUsingItem();
			player.setStackInHand(Hand.MAIN_HAND, book);
			List<ItemEntity> dropped = world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(4), e -> e.getStack().isOf(ModItems.COPPER_NUGGET));
			check.accept(dropped.size() == i && dropped.stream().allMatch(e -> e.getStack().getCount() == 1) && book.isOf(ModItems.GUIDE_TO_HIDE_TANNING) && book.getCount() == 1, "read " + i + " drops a nugget and keeps the book, got " + dropped.size());
		}
		world.getEntitiesByClass(ItemEntity.class, new Box(at).expand(4), e -> true).forEach(ItemEntity::discard);
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		player.refreshPositionAndAngles(world.getSpawnPos(), 0, 0);
	}

	// ---- the library ----------------------------------------------------------------------------------------------

	/** The promises, over many seeds, on paper. */
	private static void layouts(BiConsumer<Boolean, String> check) {
		int seeds = 2_000, tables = 0;
		Random random = Random.create(28);
		Set<BlockPos> spots = new HashSet<>();
		Set<Integer> slots = new HashSet<>();
		for (int i = 0; i < seeds; i++) {
			long seed = i < seeds / 2 ? i : random.nextLong();
			LibraryLayout.Plan plan = LibraryLayout.plan(seed);
			int guides = 0, enchanted = 0;
			for (var shelf : plan.shelves().entrySet()) for (int s = 0; s < LibraryLayout.SLOTS; s++) switch (shelf.getValue().get(s)) {
				case GUIDE -> { guides++; spots.add(shelf.getKey()); slots.add(s); }
				case ENCHANTED -> enchanted++;
				default -> {}
			}
			check.accept(guides == 1, "library " + seed + " has one Guide, got " + guides);
			check.accept(enchanted >= Rf.LIBRARY_ENCHANTED_MIN && enchanted <= Rf.LIBRARY_ENCHANTED_MAX && plan.shelves().size() >= Rf.LIBRARY_CHISELED_MIN, "library " + seed + " has enchanted books, got " + enchanted);
			check.accept(plan.blocks().get(LibraryLayout.DESK).isOf(Blocks.ENCHANTING_TABLE) == plan.table() && plan.blocks().values().stream().filter(b -> b.isOf(Blocks.ENCHANTING_TABLE)).count() == (plan.table() ? 1 : 0), "library " + seed + " has the table it says");
			check.accept(plan.equals(LibraryLayout.plan(seed)), "library " + seed + " is the same every time, or chunks wouldn't match");
			if (plan.table()) tables++;
		}
		check.accept(Math.abs(tables / (double) seeds - 0.25) < 0.04, "a quarter of libraries have an enchanting table, got " + tables + " of " + seeds);
		check.accept(spots.size() == 63 && slots.size() == 6, "the Guide can be on any shelf, got " + spots.size() + " and " + slots.size() + " slots");
	}

	/** Guides, and enchanted books that really are, on the shelves of a box. */
	private static int[] books(ServerWorld world, BlockBox box) {
		int guides = 0, enchanted = 0, wrong = 0;
		for (BlockPos p : BlockPos.iterate(box.getMinX(), box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ())) {
			if (!(world.getBlockEntity(p) instanceof ChiseledBookshelfBlockEntity shelf)) continue;
			for (int s = 0; s < shelf.size(); s++) {
				ItemStack book = shelf.getStack(s);
				if (book.isOf(ModItems.GUIDE_TO_HIDE_TANNING)) guides++;
				if (book.isOf(Items.ENCHANTED_BOOK) && !book.getOrDefault(DataComponentTypes.STORED_ENCHANTMENTS, net.minecraft.component.type.ItemEnchantmentsComponent.DEFAULT).isEmpty()) enchanted++;
				if (book.isEmpty() == world.getBlockState(p).get(ChiseledBookshelfBlock.SLOT_OCCUPIED_PROPERTIES.get(s))) wrong++;
			}
		}
		return new int[]{guides, enchanted, wrong};
	}

	private static void expect(int[] books, String where, BiConsumer<Boolean, String> check) {
		check.accept(books[0] == 1, where + " has one Guide, got " + books[0]);
		check.accept(books[1] >= Rf.LIBRARY_ENCHANTED_MIN && books[1] <= Rf.LIBRARY_ENCHANTED_MAX, where + " has enchanted books, got " + books[1]);
		check.accept(books[2] == 0, where + " shows the books its shelves hold, " + books[2] + " wrong");
	}

	/** Built for real, in halves as chunks do it, and walked through. */
	private static void library(Rig r, BiConsumer<Boolean, String> check) {
		for (long seed = 0; seed < 6; seed++) {
			BuiltPiece piece = Rigs.library(r, seed);
			expect(books(r.world, piece.getBoundingBox()), "a built library", check);
			for (BlockPos p : BlockPos.iterate(r.at(1, -7, 0), r.at(17, 7, LibraryLayout.TOP))) if (r.world.getBlockEntity(p) instanceof ChiseledBookshelfBlockEntity shelf) shelf.clear();
			r.clear(1, 17, -7, 7, LibraryLayout.TOP + 1);
			BlockBox box = piece.getBoundingBox();
			int middle = (box.getMinX() + box.getMaxX()) / 2;
			piece.build(r.world, new BlockBox(box.getMinX(), box.getMinY(), box.getMinZ(), middle, box.getMaxY(), box.getMaxZ()));
			piece.build(r.world, new BlockBox(middle + 1, box.getMinY(), box.getMinZ(), box.getMaxX(), box.getMaxY(), box.getMaxZ()));
			expect(books(r.world, box), "a library built in halves", check);
			// everywhere air reaches from inside the door: it must stay inside, and every shelf must open onto it
			var queue = new ArrayDeque<BlockPos>(List.of(new BlockPos(0, 1, 1)));
			var seen = new HashSet<>(queue);
			boolean sealed = true;
			while (!queue.isEmpty()) {
				BlockPos p = queue.poll();
				if (Math.abs(p.getX()) > 4 || p.getZ() < 0 || p.getZ() > 10 || p.getY() > LibraryLayout.TOP) { sealed = false; break; }
				for (Direction d : Direction.values()) {
					BlockPos n = p.offset(d);
					if (!r.world.getBlockState(piece.toWorld(n)).isAir() || !seen.add(n)) continue;
					queue.add(n);
				}
			}
			check.accept(sealed, "a library has walls and a roof all round");
			for (BlockPos local : LibraryLayout.plan(seed).shelves().keySet()) {
				BlockPos at = piece.toWorld(local);
				BlockPos front = at.offset(r.world.getBlockState(at).get(Properties.HORIZONTAL_FACING));
				check.accept(r.world.getBlockState(front).isAir() && seen.stream().anyMatch(p -> piece.toWorld(p).equals(front)), "the bookshelf at " + local.toShortString() + " can be reached");
			}
			check.accept(r.world.getBlockState(piece.toWorld(new BlockPos(0, 1, 0))).isOf(Blocks.BIRCH_DOOR) && piece.toWorld(new BlockPos(0, 1, 0)).equals(r.at(4, 0, 0)), "its door is toward whoever built it");
		}
	}

	/** Whether no other structure reaches into the one that starts in this chunk. */
	private static boolean alone(ServerWorld world, BlockPos start, net.minecraft.world.gen.structure.Structure structure) {
		BlockBox box = world.getChunk(start).getStructureStart(structure).getBoundingBox();
		return net.minecraft.util.math.ChunkPos.stream(new net.minecraft.util.math.ChunkPos(box.getMinX() >> 4, box.getMinZ() >> 4), new net.minecraft.util.math.ChunkPos(box.getMaxX() >> 4, box.getMaxZ() >> 4))
			.flatMap(c -> world.getStructureAccessor().getStructureStarts(c, s -> s != structure).stream()).noneMatch(s -> s.getBoundingBox().intersects(box));
	}

	private static void biomes(ServerWorld world, BiConsumer<Boolean, String> check) {
		var biomes = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(Paratech.id("quiet_library")).getValidBiomes().stream().map(b -> b.getKey().orElseThrow().getValue().toString()).collect(Collectors.toSet());
		check.accept(biomes.equals(Set.of("minecraft:birch_forest")), "libraries stand in normal Birch Forests only, got " + biomes);
	}

	/** For {@link WorldgenChecks}: the nearest real one, made by the world generator, chunk by chunk. */
	static void generated(ServerWorld world, BiConsumer<Boolean, String> check) {
		var structure = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(Paratech.id("quiet_library"));
		var biomes = structure.getValidBiomes().stream().map(b -> b.getKey().orElseThrow().getValue().toString()).collect(Collectors.toSet());
		long start = System.nanoTime();
		BlockPos found = null;
		// a vanilla structure, a ruined portal say, can stand right in one: then the next will do
		for (int[] off : new int[][]{{0, 0}, {3_000, 0}, {0, 3_000}, {-3_000, 0}, {0, -3_000}}) {
			found = ParatechCommand.locate(world, world.getSpawnPos().add(off[0], 0, off[1]), "quiet_library", ParatechCommand.LIBRARY_CELLS);
			if (found == null || alone(world, found, structure)) break;
		}
		long located = System.nanoTime();
		check.accept(found != null, "the finder reaches a library");
		if (found == null) return;
		var piece = (BuiltPiece) world.getChunk(found).getStructureStart(structure).getChildren().getFirst();
		BlockBox box = piece.getBoundingBox();
		for (int x = box.getMinX() >> 4; x <= box.getMaxX() >> 4; x++) for (int z = box.getMinZ() >> 4; z <= box.getMaxZ() >> 4; z++) world.getChunk(x, z);
		Paratech.LOGGER.info("nearest quiet library to spawn: {} blocks, at {} ({} ms to find, {} ms to make)", (int) Math.sqrt(found.getSquaredDistance(world.getSpawnPos().withY(found.getY()))),
			piece.origin().toShortString(), (located - start) / 1_000_000, (System.nanoTime() - located) / 1_000_000);
		// as the placement asks it: getBiome blurs the borders by a few blocks
		BlockPos o = piece.origin();
		var biome = world.getBiomeForNoiseGen(o.getX() >> 2, o.getY() >> 2, o.getZ() >> 2).getKey().orElseThrow().getValue();
		check.accept(biomes.contains(biome.toString()), "the nearest library is in a Birch Forest, got " + biome);
		expect(books(world, box), "the nearest library", check);
		org.devines.packcore.Light.settle(world, piece.toWorld(new BlockPos(0, 1, 4)));
		int dark = 0;
		for (int x = -2; x <= 2; x++) for (int z = 1; z <= 8; z++) {
			BlockPos p = piece.toWorld(new BlockPos(x, 1, z));
			if (world.getBlockState(p).isAir() && world.getLightLevel(net.minecraft.world.LightType.BLOCK, p) == 0) dark++;
		}
		check.accept(dark == 0, "nothing can spawn in a library, but " + dark + " spots are dark");
		BlockPos step = piece.toWorld(new BlockPos(0, 0, LibraryLayout.Z0));
		check.accept(world.getBlockState(step).isOf(Blocks.DARK_OAK_PLANKS) && world.getBlockState(step.up()).isAir() && world.getBlockState(step.up(2)).isAir() && world.getBlockState(step.down()).isOpaqueFullCube(), "the way to its door is clear");
	}

	// ---- the machines ---------------------------------------------------------------------------------------------

	private static void ff(Rig r, int ticks) { Rig.fastForward(r.world, r.at(5, 0, 0), 10, ticks); }

	private static int power(Rig r, int... rights) { return IntStream.of(rights).map(i -> r.be(4, i, 0, MachineBlockEntity.class).getEnergy() + r.be(5, i, 0, MachineBlockEntity.class).getEnergy()).sum(); }

	private static void handiwork(Rig r, BiConsumer<Boolean, String> check) {
		HandiworkMachineBlockEntity machine = r.be(4, 0, 0, HandiworkMachineBlockEntity.class);
		ChestBlockEntity chest = r.be(4, -2, 0, ChestBlockEntity.class);
		java.util.function.IntSupplier nuggets = () -> chest.count(ModItems.COPPER_NUGGET) + machine.count(ModItems.COPPER_NUGGET);
		int full = Rf.HANDIWORK_MAX + Rf.BANK_MAX;
		check.accept(nuggets.getAsInt() == 1 && machine.getCachedState().get(AlloyFurnaceBlock.LIT), "the handiwork machine reads a nugget out of the Guide in 30 seconds, got " + nuggets.getAsInt());
		check.accept(full - power(r, 0) == 600 * 25, "on 25 RF a tick, used " + (full - power(r, 0)));
		ff(r, 1_200);
		check.accept(nuggets.getAsInt() == 3 && chest.count(ModItems.COPPER_NUGGET) == 3 && machine.getStack(0).isOf(ModItems.GUIDE_TO_HIDE_TANNING), "over and over, through the tube, and the book isn't used up; got " + nuggets.getAsInt());
		check.accept(!machine.canExtract(0, machine.getStack(0), Direction.DOWN) && machine.canExtract(1, ItemStack.EMPTY, Direction.DOWN), "hoppers and tubes take the nuggets and leave the book");
		r.be(5, 0, 0, MachineBlockEntity.class).setEnergy(0);
		machine.setEnergy(300 * 25);
		ff(r, 400);
		check.accept(nuggets.getAsInt() == 3 && machine.status() == WorkBlockEntity.Status.POWER && !machine.getCachedState().get(AlloyFurnaceBlock.LIT), "without power it stops");
		machine.setEnergy(300 * 25);
		ff(r, 320);
		check.accept(nuggets.getAsInt() == 4, "and carries on where it was");
		r.set(4, -1, 0, Blocks.AIR);
		machine.setEnergy(Rf.HANDIWORK_MAX);
		machine.setStack(1, new ItemStack(ModItems.COPPER_NUGGET, 64));
		int before = machine.getEnergy();
		ff(r, 100);
		check.accept(machine.status() == WorkBlockEntity.Status.FULL && machine.getEnergy() == before, "full, it waits and uses nothing");
		ItemStack book = machine.removeStack(0);
		ff(r, 20);
		check.accept(machine.status() == WorkBlockEntity.Status.NOTHING && machine.getEnergy() == before, "without a book it uses nothing");
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.BOOK), Direction.UP).getCount() == 1 && HopperBlockEntity.transfer(null, machine, book, Direction.UP).isEmpty(), "a hopper can put in the Guide and no other book");
	}

	private static void furnace(Rig r, BiConsumer<Boolean, String> check) {
		FurnaceMachineBlockEntity machine = r.be(4, 0, 0, FurnaceMachineBlockEntity.class);
		ChestBlockEntity out = r.be(4, 2, 0, ChestBlockEntity.class);
		int full = Rf.FURNACE_MAX + Rf.BANK_MAX, used = full - Rf.FURNACE_MAX - power(r, 0); // the rig's starts empty
		int iron = out.count(Items.IRON_INGOT) + machine.count(Items.IRON_INGOT), scrap = out.count(ModItems.SCRANTONUM_NUGGET) + machine.count(ModItems.SCRANTONUM_NUGGET);
		check.accept(iron == 4 && scrap == 12, "the furnace machine smelts 4 raw iron and 4 drone shells, three nuggets each, in 80 s and a bit; got " + iron + " and " + scrap);
		check.accept(used == 8 * 200 * 25, "at furnace speed on 25 RF a tick, used " + used);
		check.accept(machine.status() == WorkBlockEntity.Status.NOTHING && !machine.getCachedState().get(AlloyFurnaceBlock.LIT), "then it goes out");
		check.accept(machine.experience() >= 4 * 0.7f - 0.01f, "it saves up the experience, got " + machine.experience());
		var saved = machine.createNbt(r.world.getRegistryManager());
		check.accept(saved.getFloat("Experience") == machine.experience(), "also in the save");
		var screen = new org.devines.paratech.screen.WorkScreenHandler(0, FakePlayer.get(r.world).getInventory(), true, machine, machine.gui);
		machine.setStack(1, new ItemStack(Items.IRON_INGOT));
		screen.quickMove(FakePlayer.get(r.world), 1);
		check.accept(machine.experience() == 0 && machine.getStack(1).isEmpty(), "and gives it to whoever takes from it by hand");
		FakePlayer.get(r.world).getInventory().clear();
		check.accept(machine.isValid(0, new ItemStack(Items.BEEF)) && !machine.isValid(0, new ItemStack(Items.DIRT)) && !machine.isValid(1, new ItemStack(Items.BEEF)), "it takes only what smelts");
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.BEEF, 5), Direction.UP).isEmpty() && machine.canExtract(1, ItemStack.EMPTY, Direction.DOWN) && !machine.canExtract(0, ItemStack.EMPTY, Direction.DOWN), "hoppers fill it and take what is done");
		r.set(4, 1, 0, Blocks.AIR);
		machine.setStack(1, new ItemStack(ModItems.SCRANTONUM_NUGGET, 62));
		machine.setStack(0, new ItemStack(ModBlocks.DRONE_SHELL));
		int before = power(r, 0);
		ff(r, 250);
		check.accept(machine.status() == WorkBlockEntity.Status.FULL && machine.getStack(1).getCount() == 62 && machine.getStack(0).getCount() == 1 && power(r, 0) == before, "two free spaces aren't enough for three nuggets");
	}

	private static void placing(Rig r, BiConsumer<Boolean, String> check) {
		PlacingMachineBlockEntity machine = r.be(4, 0, 0, PlacingMachineBlockEntity.class);
		ChestBlockEntity chest = r.be(4, -2, 0, ChestBlockEntity.class);
		int full = Rf.BANK_MAX;
		java.util.function.IntSupplier cobble = () -> chest.count(Items.COBBLESTONE) + machine.count(Items.COBBLESTONE);
		check.accept(machine.front().equals(r.at(4, 1, 0)) && r.get(4, 1, 0).isOf(Blocks.COBBLESTONE) && cobble.getAsInt() == 15, "the placing machine places what the tube brings");
		ff(r, 200);
		check.accept(cobble.getAsInt() == 15 && full - power(r, 0) == 500 && machine.status() == PlacingMachineBlockEntity.Status.BLOCKED, "once, for 500 RF, and with its spot taken it uses nothing; used " + (full - power(r, 0)));
		r.set(4, 1, 0, Blocks.AIR);
		ff(r, 19);
		check.accept(r.get(4, 1, 0).isAir(), "not at once");
		ff(r, 1);
		check.accept(r.get(4, 1, 0).isOf(Blocks.COBBLESTONE), "but after a second");
		r.set(4, -1, 0, Blocks.AIR);

		// one thing at a time from here: what stands in front, what is put in, and what should come of it
		int[] spent = {power(r, 0)};
		record Try(BlockState before, ItemStack stack, Block after, String why) {}
		BlockState air = Blocks.AIR.getDefaultState();
		for (Try t : new Try[]{
			new Try(Blocks.WATER.getDefaultState(), new ItemStack(Items.STONE), Blocks.STONE, "water gives way"),
			new Try(Blocks.SHORT_GRASS.getDefaultState(), new ItemStack(Items.STONE), Blocks.STONE, "so does grass"),
			new Try(air, new ItemStack(Items.WHEAT_SEEDS), Blocks.AIR, "seeds don't go on stone"),
			new Try(air, new ItemStack(Items.TORCH), Blocks.TORCH, "a torch goes on the floor"),
			new Try(Blocks.BEDROCK.getDefaultState(), new ItemStack(Items.STONE), Blocks.BEDROCK, "nothing goes where something is"),
			new Try(air, new ItemStack(ModBlocks.ITEM_TUBE), ModBlocks.ITEM_TUBE, "our own blocks can be placed")}) {
			machine.clear();
			r.world.setBlockState(r.at(4, 1, 0), t.before, Block.NOTIFY_LISTENERS);
			machine.setStack(0, t.stack.copy());
			ff(r, 60);
			boolean placed = t.after == Block.getBlockFromItem(t.stack.getItem());
			int now = power(r, 0);
			check.accept(r.get(4, 1, 0).isOf(t.after) && machine.getStack(0).isEmpty() == placed && spent[0] - now == (placed ? 500 : 0), t.why + ": " + r.get(4, 1, 0) + ", " + machine.getStack(0) + " left, " + (spent[0] - now) + " RF");
			spent[0] = now;
		}
		// farmland below makes the same seeds go in; dirt that can't be planted doesn't hold up what can
		r.set(4, 1, -1, Blocks.FARMLAND);
		put(r, machine, Blocks.AIR, new ItemStack(Items.CACTUS), new ItemStack(Items.WHEAT_SEEDS));
		check.accept(r.get(4, 1, 0).isOf(Blocks.WHEAT) && machine.getStack(0).getCount() == 1 && machine.getStack(1).isEmpty(), "it plants what can be planted and passes over what can't");
		r.set(4, 1, -1, Blocks.SMOOTH_STONE);
		put(r, machine, Blocks.AIR, new ItemStack(Items.OAK_LOG));
		check.accept(r.get(4, 1, 0).isOf(Blocks.OAK_LOG) && r.get(4, 1, 0).get(PillarBlock.AXIS) == r.right.getAxis(), "a log lies the way the machine points");
		put(r, machine, Blocks.AIR, new ItemStack(ModBlocks.BREAKING_MACHINE));
		check.accept(r.get(4, 1, 0).isOf(ModBlocks.BREAKING_MACHINE) && r.get(4, 1, 0).get(BreakingMachineBlock.FACING) == r.right.getOpposite(), "a machine's front faces the one that placed it");

		// what an item holds goes with it
		put(r, machine, Blocks.AIR, Rigs.packed());
		check.accept(r.world.getBlockEntity(r.at(4, 1, 0)) instanceof ShulkerBoxBlockEntity box && box.count(Items.DIAMOND) == 5 && machine.isEmpty(), "a shulker box keeps what is in it");
		if (r.world.getBlockEntity(r.at(4, 1, 0)) instanceof ShulkerBoxBlockEntity box) box.clear();
		put(r, machine, Blocks.AIR, Rigs.charged());
		check.accept(r.world.getBlockEntity(r.at(4, 1, 0)) instanceof MachineBlockEntity bank && bank.getEnergy() == 12_345, "a battery bank keeps its charge");

		// blocks that go into themselves (vanilla's automatic placing never returns from the first)
		put(r, machine, Blocks.AIR, new ItemStack(Items.STONE_SLAB, 3));
		check.accept(r.get(4, 1, 0).get(SlabBlock.TYPE) == SlabType.DOUBLE && machine.getStack(0).getCount() == 1, "two slabs make a double one, and a third waits");
		put(r, machine, Blocks.AIR, new ItemStack(Items.SNOW, 10));
		ff(r, 160);
		check.accept(r.get(4, 1, 0).isOf(Blocks.SNOW) && r.get(4, 1, 0).get(SnowBlock.LAYERS) == 8 && machine.getStack(0).getCount() == 2, "snow piles up eight layers, got " + r.get(4, 1, 0) + " with " + machine.getStack(0) + " left");

		for (Item no : new Item[]{Items.BUCKET, Items.MILK_BUCKET, Items.COMMAND_BLOCK, Items.STICK}) check.accept(!machine.isValid(0, new ItemStack(no)), "it doesn't take " + no);
		machine.clear();
		check.accept(HopperBlockEntity.transfer(null, machine, new ItemStack(Items.STONE, 5), Direction.UP).isEmpty() && !machine.canExtract(0, machine.getStack(0), Direction.DOWN), "hoppers fill it and take nothing out");
		r.set(4, 1, 0, Blocks.AIR);
		r.set(4, 0, 1, Blocks.REDSTONE_BLOCK);
		int before = power(r, 0);
		ff(r, 100);
		check.accept(r.get(4, 1, 0).isAir() && machine.status() == PlacingMachineBlockEntity.Status.REDSTONE && power(r, 0) == before, "a redstone signal stops it");
		r.set(4, 0, 1, Blocks.AIR);
		r.be(5, 0, 0, MachineBlockEntity.class).setEnergy(0);
		machine.setEnergy(499);
		ff(r, 100);
		check.accept(r.get(4, 1, 0).isAir() && machine.count(Items.STONE) == 5 && machine.status() == PlacingMachineBlockEntity.Status.POWER, "499 RF places nothing");
	}

	private static void put(Rig r, PlacingMachineBlockEntity machine, Block before, ItemStack... stacks) {
		machine.clear();
		r.set(4, 1, 0, before);
		for (int i = 0; i < stacks.length; i++) machine.setStack(i, stacks[i]);
		org.devines.packcore.Light.settle(r.world, r.at(4, 1, 0));
		ff(r, 45);
	}

	/** Sixteen logs go in at one end, and all of them come out at the other. */
	private static void facingBreaker(Rig r, BiConsumer<Boolean, String> check) {
		ChestBlockEntity from = r.be(4, -4, 0, ChestBlockEntity.class), to = r.be(4, 2, 0, ChestBlockEntity.class);
		PlacingMachineBlockEntity placer = r.be(4, -2, 0, PlacingMachineBlockEntity.class);
		BreakingMachineBlockEntity breaker = r.be(4, 0, 0, BreakingMachineBlockEntity.class);
		check.accept(placer.front().equals(breaker.front()), "a placer and a breaker share a spot");
		int logs = to.count(Items.OAK_LOG);
		check.accept(logs == 16 && from.isEmpty() && placer.isEmpty() && r.get(4, -1, 0).isAir(), "every log placed is broken and kept, got " + logs);
		check.accept(2 * Rf.BANK_MAX - power(r, -2, 0) == 16 * 1_000, "for 500 RF a time each, used " + (2 * Rf.BANK_MAX - power(r, -2, 0)));
		placer.setStack(0, new ItemStack(Items.STONE_SLAB, 9));
		placer.setStack(1, new ItemStack(Items.SNOW, 9));
		ff(r, 1_600);
		int slabs = to.count(Items.STONE_SLAB) + breaker.count(Items.STONE_SLAB);
		check.accept(slabs == 9 && placer.isEmpty() && r.get(4, -1, 0).isAir(), "slabs come back too, got " + slabs + " with " + placer.count(Items.SNOW) + " snow left");
		placer.setStack(0, Rigs.packed());
		ff(r, 200);
		boolean whole = false;
		for (int i = 0; i < to.size(); i++) whole |= ItemStack.areEqual(to.getStack(i), Rigs.packed());
		check.accept(whole && r.get(4, -1, 0).isAir() && placer.isEmpty(), "a shulker box is placed, broken, and kept with what is in it");
	}

	private LibraryChecks() {}
}
