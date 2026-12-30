package org.devines.cheloniculture.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.block.CropBlock;
import org.devines.packcore.Light;
import net.minecraft.block.SweetBerryBushBlock;
import net.minecraft.block.VineBlock;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.BooleanProperty;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import org.devines.cheloniculture.ModScreens;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.behavior.Farmer;
import org.devines.cheloniculture.behavior.FarmerTask;
import org.devines.cheloniculture.behavior.Harvest;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Farmer turtle test helpers ({@code /cheloniculture farmer ...}), the scenes its tutorial shares, and its selftest. */
public final class FarmerCommands {
	private static final String TAG = "chelo_farmer_test";
	private static final Identifier PEPPERCORN_VINE = Identifier.of("eateverything", "peppercorn_vine");

	public static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("farmer").executes(c -> field(c, true))
			.then(CommandManager.literal("nofuel").executes(c -> field(c, false)))
			.then(CommandManager.literal("stationary").executes(FarmerCommands::stationary))
			.then(CommandManager.literal("vines").executes(FarmerCommands::vines))
			.then(CommandManager.literal("pass").executes(FarmerCommands::pass))
			.then(CommandManager.literal("sow").executes(FarmerCommands::sow))
			.then(CommandManager.literal("ripen").executes(FarmerCommands::ripen))
			.then(CommandManager.literal("ff").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 100000))
				.executes(c -> fastForward(c, IntegerArgumentType.getInteger(c, "ticks")))));
	}

	// ---- scenes (also used by the tutorial) ----

	/** Eat Everything's peppercorn vine, or null when that mod is off. */
	@Nullable
	public static Block peppercornVine() {
		return Registries.BLOCK.containsId(PEPPERCORN_VINE) ? Registries.BLOCK.get(PEPPERCORN_VINE) : null;
	}

	/** The crops a test field is sown with: vanilla's four, plus Eat Everything's when it is on. */
	private static List<Block> crops() {
		List<Block> out = new ArrayList<>(List.of(Blocks.WHEAT, Blocks.CARROTS, Blocks.POTATOES, Blocks.BEETROOTS));
		for (String id : List.of("mustard_crop", "cabbage_crop")) {
			Identifier key = Identifier.of("eateverything", id);
			if (Registries.BLOCK.containsId(key)) out.add(Registries.BLOCK.get(key));
		}
		return out;
	}

	/**
	 * A {@code width} x {@code length} field of farmland ahead of {@code home} and to its right (home is its near left
	 * corner), water in the middle, every cell sown in rows of each crop; {@code ripe} of them (0-1) fully grown, the rest
	 * part grown. Clears three blocks of air above.
	 */
	public static void buildField(ServerWorld world, BlockPos home, Direction facing, int width, int length, float ripe, Random r) {
		Direction right = facing.rotateYClockwise();
		List<Block> crops = crops();
		for (int x = -1; x <= width; x++) for (int y = -1; y <= length; y++) {
			BlockPos p = home.offset(right, x).offset(facing, y);
			for (int up = 0; up <= 3; up++) world.setBlockState(p.up(up), Blocks.AIR.getDefaultState());
			world.setBlockState(p.down(), Blocks.DIRT.getDefaultState());
			world.setBlockState(p.down(2), Blocks.DIRT.getDefaultState());
		}
		BlockPos water = home.offset(right, width / 2).offset(facing, length / 2);
		for (int x = 0; x < width; x++) for (int y = 0; y < length; y++) {
			BlockPos p = home.offset(right, x).offset(facing, y);
			if (p.equals(water) && width > 2 && length > 2) {
				world.setBlockState(p.down(), Blocks.WATER.getDefaultState());
				continue;
			}
			world.setBlockState(p.down(), Blocks.FARMLAND.getDefaultState().with(net.minecraft.block.FarmlandBlock.MOISTURE, 7));
			CropBlock crop = (CropBlock) crops.get(y % crops.size());
			world.setBlockState(p, crop.withAge(r.nextFloat() < ripe ? crop.getMaxAge() : r.nextInt(crop.getMaxAge())));
		}
	}

	/**
	 * Unsown ground for a {@code width} x {@code length} field: its columns go empty farmland, bare dirt, then grass (with short
	 * grass on it), repeating. Clears three blocks of air above.
	 */
	public static void buildBareField(ServerWorld world, BlockPos home, Direction facing, int width, int length) {
		Direction right = facing.rotateYClockwise();
		for (int x = -1; x <= width; x++) for (int y = -1; y <= length; y++) {
			BlockPos p = home.offset(right, x).offset(facing, y);
			for (int up = 0; up <= 3; up++) world.setBlockState(p.up(up), Blocks.AIR.getDefaultState());
			world.setBlockState(p.down(2), Blocks.DIRT.getDefaultState());
			boolean in = x >= 0 && x < width && y >= 0 && y < length;
			int kind = in ? x % 3 : 1;
			world.setBlockState(p.down(), kind == 0 ? Blocks.FARMLAND.getDefaultState().with(net.minecraft.block.FarmlandBlock.MOISTURE, 7)
				: kind == 1 ? Blocks.DIRT.getDefaultState() : Blocks.GRASS_BLOCK.getDefaultState());
			if (kind == 2) world.setBlockState(p, Blocks.SHORT_GRASS.getDefaultState());
		}
	}

	/**
	 * A wall of jungle logs along the field's left edge, {@code length} long and {@code height} high, hung with ripe vines in
	 * the field's first column (peppercorn vines, if Eat Everything is on), and a row of ripe sweet berry bushes on grass in
	 * the second column. Returns false when there were no peppercorn vines to hang.
	 */
	public static boolean buildVineWall(ServerWorld world, BlockPos home, Direction facing, int length, int height) {
		Direction right = facing.rotateYClockwise(), left = right.getOpposite();
		for (int x = -2; x <= 2; x++) for (int y = -1; y <= length; y++) {
			BlockPos p = home.offset(right, x).offset(facing, y);
			for (int up = 0; up <= height + 1; up++) world.setBlockState(p.up(up), Blocks.AIR.getDefaultState());
			world.setBlockState(p.down(), Blocks.GRASS_BLOCK.getDefaultState());
		}
		Block vine = peppercornVine();
		for (int y = 0; y < length; y++) {
			BlockPos p = home.offset(facing, y);
			for (int up = 0; up < height; up++) {
				world.setBlockState(p.offset(left).up(up), Blocks.JUNGLE_LOG.getDefaultState());
				if (vine != null) world.setBlockState(p.up(up), Harvest.ripened(vine.getDefaultState().with(VineBlock.getFacingProperty(left), true)));
			}
			world.setBlockState(p.offset(right), Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE, SweetBerryBushBlock.MAX_AGE));
		}
		return vine != null;
	}

	/** A farmer turtle switched on at {@code home}, facing {@code facing}, tagged for cleanup. */
	public static TurtleEntity farmer(ServerWorld world, BlockPos home, Direction facing) {
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(home), TurtleTypes.FARMER, false, false);
		TurtleHooks.setGenome(t, TurtleHooks.ensureGenome(t)); // its one-block scale
		t.addCommandTag(TAG);
		t.setPersistent();
		t.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, facing.getPositiveHorizontalDegrees(), 0);
		Miner.state(t).heading = facing.getHorizontalQuarterTurns();
		Farmer.tick(t, world);
		return t;
	}

	// ---- commands ----

	private static void clearOld(ServerWorld world, BlockPos at) {
		for (TurtleEntity old : world.getEntitiesByClass(TurtleEntity.class, new Box(at).expand(32), t -> t.getCommandTags().contains(TAG))) old.discard();
	}

	/** A 9x9 field 3 blocks ahead, about half of it ripe, a farmer on its near left corner set to Field, a chest behind it. */
	private static int field(CommandContext<ServerCommandSource> c, boolean kelp) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing();
		BlockPos home = player.getBlockPos().offset(f, 3);
		clearOld(world, home);
		buildField(world, home, f, 9, 9, 0.5f, world.getRandom());
		world.setBlockState(home.offset(f.getOpposite()), Blocks.CHEST.getDefaultState());
		TurtleEntity t = farmer(world, home, f);
		MinerState s = Miner.state(t);
		s.task = FarmerTask.FIELD.ordinal();
		s.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
		if (kelp) s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP, 8));
		src.sendFeedback(() -> Text.literal("A 9x9 field 3 blocks ahead, about half of it ripe, with a farmer set to Field on its near left corner"
			+ (kelp ? " (8 dried kelp)" : " (no kelp)") + " and a chest behind it. Open it and press Farm. /cheloniculture farmer ripen grows everything; farmer ff <ticks> fast-forwards it."), false);
		return 1;
	}

	/** The field scene with a 1 minute wait, one pass already run: the farmer is home, counting down. */
	private static int pass(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		field(c, true);
		ServerWorld world = c.getSource().getWorld();
		BlockPos home = c.getSource().getPlayerOrThrow().getBlockPos().offset(c.getSource().getPlayerOrThrow().getHorizontalFacing(), 3);
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(home), x -> x.getCommandTags().contains(TAG))) {
			MinerState s = Miner.state(t);
			s.delay = 1;
			Farmer.press(t, Miner.START);
			for (int i = 0; i < 4000 && s.phase != MinerState.WAIT && s.phase != MinerState.IDLE; i++) Farmer.work(t, world, s);
		}
		c.getSource().sendFeedback(() -> Text.literal("It ran one pass and is home, waiting 1 minute for the next. Open it."), false);
		return 1;
	}

	/** A farmer standing in a ripe wheat plant, a chest behind it, and bone meal to grow it again. */
	private static int stationary(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing();
		BlockPos home = player.getBlockPos().offset(f, 3);
		clearOld(world, home);
		buildField(world, home, f, 1, 1, 1f, world.getRandom());
		world.setBlockState(home, ((CropBlock) Blocks.WHEAT).withAge(7));
		world.setBlockState(home.offset(f.getOpposite()), Blocks.CHEST.getDefaultState());
		farmer(world, home, f);
		player.giveItemStack(new ItemStack(Items.BONE_MEAL, 32));
		src.sendFeedback(() -> Text.literal("A farmer in a ripe wheat plant 3 blocks ahead, a chest behind it, and 32 bone meal. Open it, keep Stationary and press Start."), false);
		return 1;
	}

	/** A wall of ripe peppercorn vines (with Eat Everything) beside a row of ripe sweet berry bushes, a farmer set to a 2x6x3 field. */
	private static int vines(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing();
		BlockPos home = player.getBlockPos().offset(f, 3);
		clearOld(world, home);
		boolean pepper = buildVineWall(world, home, f, 6, 3);
		world.setBlockState(home.offset(f.getOpposite()), Blocks.CHEST.getDefaultState());
		TurtleEntity t = farmer(world, home, f);
		MinerState s = Miner.state(t);
		s.task = FarmerTask.FIELD.ordinal();
		s.fieldWidth = 2;
		s.fieldLength = 6;
		s.fieldHeight = 3;
		s.delay = 1;
		src.sendFeedback(() -> Text.literal((pepper ? "A wall of ripe peppercorn vines, 6 long and 3 high," : "(Eat Everything is off: no peppercorn vines.) A log wall")
			+ " beside a row of ripe sweet berry bushes; a farmer set to a 2x6x3 field with a 1 minute wait. Press Farm. /cheloniculture farmer ripen ripens them again."), false);
		return 1;
	}

	/** Bare ground (empty farmland, dirt, grass) for a 6x6 field, a chest of seeds behind a farmer holding a hoe, set to Field. */
	private static int sow(CommandContext<ServerCommandSource> c) throws CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing();
		BlockPos home = player.getBlockPos().offset(f, 3);
		clearOld(world, home);
		buildBareField(world, home, f, 6, 6);
		BlockPos behind = home.offset(f.getOpposite());
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		if (world.getBlockEntity(behind) instanceof Inventory chest) {
			chest.setStack(0, new ItemStack(Items.WHEAT_SEEDS, 16));
			chest.setStack(1, new ItemStack(Items.CARROT, 16));
			chest.setStack(2, new ItemStack(Items.POTATO, 16));
		}
		TurtleEntity t = farmer(world, home, f);
		MinerState s = Miner.state(t);
		s.task = FarmerTask.FIELD.ordinal();
		s.fieldWidth = 6;
		s.fieldLength = 6;
		s.delay = 1;
		s.items.set(0, new ItemStack(Items.IRON_HOE));
		src.sendFeedback(() -> Text.literal("Bare ground 3 blocks ahead: columns of empty farmland, dirt and grass. A farmer with an iron hoe is set to a 6x6 field,"
			+ " with wheat seeds, carrots and potatoes in the chest behind it. Press Farm."), false);
		return 1;
	}

	/** Grow every crop and ripen every vine and bush within 16 blocks. */
	private static int ripen(CommandContext<ServerCommandSource> c) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		BlockPos at = BlockPos.ofFloored(src.getPosition());
		int n = 0;
		for (BlockPos p : BlockPos.iterate(at.add(-16, -8, -16), at.add(16, 8, 16))) {
			BlockState state = world.getBlockState(p);
			if (!Harvest.tended(state) || Harvest.ripe(state)) continue;
			world.setBlockState(p, Harvest.ripened(state), Block.NOTIFY_LISTENERS);
			n++;
		}
		int grown = n;
		src.sendFeedback(() -> Text.literal("Ripened " + grown + " plants within 16 blocks."), false);
		return 1;
	}

	private static int fastForward(CommandContext<ServerCommandSource> c, int ticks) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		Vec3d at = src.getPosition();
		TurtleEntity best = null;
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(at, at).expand(32), Farmer::isFarmer)) {
			if (best == null || t.squaredDistanceTo(at) < best.squaredDistanceTo(at)) best = t;
		}
		if (best == null) { src.sendError(Text.literal("No farmer turtle within 32 blocks")); return 0; }
		Farmer.fastForward(best, world, ticks);
		MinerState s = Miner.state(best);
		int left = Farmer.secondsLeft(s);
		src.sendFeedback(() -> Text.literal("Ran the nearest farmer " + ticks + " ticks: "
			+ Text.translatable("farmer.cheloniculture.status." + s.status, String.format("%d:%02d", left / 60, left % 60)).getString()), false);
		return 1;
	}

	// ---- selftest ----

	private static int count(ServerWorld world, BlockPos pos, Item item) {
		return world.getBlockEntity(pos) instanceof Inventory inv ? inv.count(item) : -1;
	}

	/** Nothing but seeds left in its cargo (it takes some along for the next pass). */
	private static boolean onlySeeds(MinerState s) {
		for (int i = 1; i < MinerState.SLOTS; i++) if (MinerState.loot(i) && !s.items.get(i).isEmpty() && !Harvest.plantable(s.items.get(i))) return false;
		return true;
	}

	private static void wipe(ServerWorld world, BlockPos home) {
		BlockPos a = home.add(-12, -3, -12), b = home.add(12, 8, 12);
		for (BlockPos p : BlockPos.iterate(a, b)) if (world.getBlockEntity(p) instanceof Inventory inv) inv.clear();
		ChelonicultureCommand.clearBox(world, a, b);
		for (var item : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, new Box(Vec3d.of(a), Vec3d.of(b)).expand(4), e -> true)) item.discard();
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(Vec3d.of(a), Vec3d.of(b)), t -> t.getCommandTags().contains(TAG))) t.discard();
	}

	/** Steps of its job, ignoring the rest between them; returns the game ticks those steps would take. */
	private static int run(TurtleEntity t, ServerWorld world, MinerState s, int until, int steps) {
		int ticks = 0;
		Light.settle(world, t.getBlockPos()); // crops only go in where there is light
		for (int i = 0; i < steps && s.phase != until && s.phase != MinerState.IDLE; i++) ticks += Math.max(1, Farmer.work(t, world, s));
		return ticks;
	}

	private static void forward(TurtleEntity t, ServerWorld world, int ticks) {
		Light.settle(world, t.getBlockPos());
		Farmer.fastForward(t, world, ticks);
	}

	public static void selftest(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		Random r = Random.create(77);
		// rules: only fully grown plants
		CropBlock wheat = (CropBlock) Blocks.WHEAT;
		check.accept(Harvest.ripe(wheat.withAge(7)) && !Harvest.ripe(wheat.withAge(6)), "wheat is ripe at age 7 only");
		check.accept(Harvest.ripe(Blocks.NETHER_WART.getDefaultState().with(net.minecraft.block.NetherWartBlock.AGE, 3))
			&& !Harvest.ripe(Blocks.NETHER_WART.getDefaultState()), "nether wart is ripe at age 3 only");
		check.accept(Harvest.ripe(Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE, 3))
			&& !Harvest.ripe(Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE, 2)), "a sweet berry bush is picked only at its last stage");
		check.accept(Harvest.ripe(Blocks.CAVE_VINES.getDefaultState().with(net.minecraft.block.CaveVines.BERRIES, true))
			&& !Harvest.ripe(Blocks.CAVE_VINES_PLANT.getDefaultState()), "glow berry vines are picked when they show berries");
		check.accept(!Harvest.tended(Blocks.TORCHFLOWER_CROP.getDefaultState().with(net.minecraft.block.TorchflowerBlock.AGE, 1))
			&& !Harvest.tended(Blocks.GRASS_BLOCK.getDefaultState()) && !Harvest.tended(Blocks.VINE.getDefaultState()), "torchflower crops, grass and plain vines are left alone");
		Block pepper = peppercornVine();
		if (pepper != null) {
			BooleanProperty ripe = (BooleanProperty) pepper.getStateManager().getProperty("ripe");
			check.accept(Harvest.tended(pepper.getDefaultState()) && !Harvest.ripe(pepper.getDefaultState()) && Harvest.ripe(pepper.getDefaultState().with(ripe, true)),
				"peppercorn vines are tended, and picked when ripe");
		}
		check.accept(Harvest.ripened(wheat.withAge(2)).equals(wheat.withAge(7)), "the ripen helper grows a crop to full");
		check.accept(TurtleTypes.routes().stream().anyMatch(x -> x.uses(TurtleTypes.SMALL) && x.uses(TurtleTypes.NATURE) && x.result() == TurtleTypes.FARMER
			&& Math.abs(x.chance() - 0.05) < 1e-9), "Small x Nature breeds a Farmer turtle, 5%");

		BlockPos home = at.up(60);
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);

		// stationary: sits in its crop, harvests and replants only when it is fully grown, into the chest behind
		wipe(world, home);
		buildField(world, home, Direction.SOUTH, 1, 1, 1f, r);
		BlockPos behind = home.north();
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		world.setBlockState(home, wheat.withAge(5));
		TurtleEntity t = farmer(world, home, Direction.SOUTH);
		MinerState s = Miner.state(t);
		check.accept(s.on && Miner.active(t) && t.isAiDisabled() && s.farmerTask() == FarmerTask.STATIONARY, "a new farmer is switched on, set to Stationary");
		t.calculateDimensions(); // a ticking turtle picks up its new scale by itself
		check.accept(Math.abs(t.getWidth() - 1) < 0.01, "a farmer turtle is one block wide: " + t.getWidth());
		check.accept(!t.canLeashAttachTo(), "a switched-on farmer takes no lead");
		check.accept(new MinerScreenHandler(0, player.getInventory(), t).getType() == ModScreens.FARMER, "a farmer opens the farmer screen");
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_HOE));
		player.interact(t, Hand.MAIN_HAND);
		check.accept(s.items.get(0).isOf(Items.IRON_HOE) && player.getMainHandStack().isEmpty(), "clicking a farmer with a hoe equips it");
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
		player.interact(t, Hand.MAIN_HAND);
		check.accept(s.items.get(0).isOf(Items.IRON_HOE) && player.getMainHandStack().isOf(Items.IRON_PICKAXE), "a farmer takes no pickaxe");
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		Farmer.press(t, Miner.START);
		check.accept(s.phase == MinerState.BREAK, "Start puts a stationary farmer on watch");
		forward(t, world, 40);
		check.accept(world.getBlockState(home).equals(wheat.withAge(5)) && count(world, behind, Items.WHEAT) == 0, "unripe wheat is left alone");
		world.setBlockState(home, wheat.withAge(7));
		forward(t, world, 40);
		int wear = s.items.get(0).getDamage();
		check.accept(world.getBlockState(home).equals(wheat.withAge(0)) && count(world, behind, Items.WHEAT) == 1 && t.getBlockPos().equals(home),
			"ripe wheat is harvested into the chest and replanted, the farmer staying put: " + world.getBlockState(home) + " " + count(world, behind, Items.WHEAT));
		check.accept(wear == 0, "harvesting does not touch its hoe (it is only for tilling): " + wear);
		forward(t, world, 40);
		check.accept(world.getBlockState(home).equals(wheat.withAge(0)) && count(world, behind, Items.WHEAT) == 1, "and the replanted wheat is left to grow");
		world.setBlockState(home, ((CropBlock) Blocks.CARROTS).withAge(7));
		forward(t, world, 40);
		check.accept(world.getBlockState(home).equals(((CropBlock) Blocks.CARROTS).withAge(0)) && count(world, behind, Items.CARROT) >= 1,
			"carrots: it eats one to replant and stores the rest: " + count(world, behind, Items.CARROT));
		// empty ground: it sows it from what it carries or the chest; bare dirt it tills first, if it holds a hoe
		int seeds = count(world, behind, Items.WHEAT_SEEDS) + count(world, behind, Items.CARROT);
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		forward(t, world, 20);
		check.accept((world.getBlockState(home).equals(wheat.withAge(0)) || world.getBlockState(home).equals(((CropBlock) Blocks.CARROTS).withAge(0)))
			&& count(world, behind, Items.WHEAT_SEEDS) + count(world, behind, Items.CARROT) == seeds - 1 && s.status == Farmer.WATCHING,
			"empty farmland under it is sown with a seed from the chest: " + world.getBlockState(home) + " " + seeds);
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(home.down(), Blocks.DIRT.getDefaultState());
		HopperBlockEntity.transfer(null, (Inventory) world.getBlockEntity(behind), new ItemStack(Items.WHEAT_SEEDS), null); // an unlucky harvest leaves none for this
		wear = s.items.get(0).getDamage();
		forward(t, world, 20);
		check.accept(world.getBlockState(home.down()).isOf(Blocks.FARMLAND) && Harvest.tended(world.getBlockState(home)) && s.items.get(0).getDamage() == wear + 1,
			"bare dirt is tilled with its hoe and sown: " + world.getBlockState(home.down()) + " " + world.getBlockState(home));
		ItemStack hoe = s.items.get(0);
		s.items.set(0, ItemStack.EMPTY);
		world.setBlockState(home, Blocks.SHORT_GRASS.getDefaultState());
		world.setBlockState(home.down(), Blocks.GRASS_BLOCK.getDefaultState());
		forward(t, world, 20);
		check.accept(world.getBlockState(home.down()).isOf(Blocks.GRASS_BLOCK) && world.getBlockState(home).isOf(Blocks.SHORT_GRASS)
			&& s.status == Farmer.NOT_CROP && s.phase == MinerState.BREAK, "without a hoe it leaves grass alone, says it has no crop and keeps watching");
		s.items.set(0, hoe);
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(home.down(), Blocks.STONE.getDefaultState());
		forward(t, world, 20);
		check.accept(world.getBlockState(home).isAir() && s.status == Farmer.NOT_CROP, "nothing is sown on stone");
		// berries are picked, not broken; their thorns do not hurt it
		world.setBlockState(home.down(), Blocks.GRASS_BLOCK.getDefaultState());
		world.setBlockState(home, Blocks.SWEET_BERRY_BUSH.getDefaultState().with(SweetBerryBushBlock.AGE, 3));
		forward(t, world, 40);
		check.accept(world.getBlockState(home).isOf(Blocks.SWEET_BERRY_BUSH) && world.getBlockState(home).get(SweetBerryBushBlock.AGE) == 1 && count(world, behind, Items.SWEET_BERRIES) >= 2,
			"a ripe sweet berry bush is picked, not broken: " + count(world, behind, Items.SWEET_BERRIES));
		float health = t.getHealth();
		t.damage(world, world.getDamageSources().sweetBerryBush(), 1);
		check.accept(t.getHealth() == health, "berry bush thorns do not hurt a farmer");
		if (pepper != null) {
			BooleanProperty ripe = (BooleanProperty) pepper.getStateManager().getProperty("ripe");
			world.setBlockState(home.west(), Blocks.JUNGLE_LOG.getDefaultState());
			world.setBlockState(home, pepper.getDefaultState().with(VineBlock.WEST, true).with(ripe, true));
			Item peppercorns = Registries.ITEM.get(Identifier.of("eateverything", "peppercorns"));
			forward(t, world, 40);
			check.accept(world.getBlockState(home).isOf(pepper) && !world.getBlockState(home).get(ripe) && count(world, behind, peppercorns) >= 1,
				"a ripe peppercorn vine it stands in is picked, the vine kept: " + count(world, behind, peppercorns));
		}
		// a chest put behind it later takes what it gathered meanwhile
		world.setBlockState(home.down(), Blocks.FARMLAND.getDefaultState());
		((Inventory) world.getBlockEntity(behind)).clear();
		world.setBlockState(behind, Blocks.AIR.getDefaultState());
		world.setBlockState(home, wheat.withAge(7));
		forward(t, world, 40);
		check.accept(s.items.stream().anyMatch(i -> i.isOf(Items.WHEAT)), "with no chest behind, the harvest stays in its slots");
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		forward(t, world, 40);
		check.accept(s.emptied() && count(world, behind, Items.WHEAT) == 1, "a chest put behind it later takes the harvest");
		Farmer.press(t, Miner.START);
		check.accept(s.phase == MinerState.IDLE, "Stop stops it");
		t.discard();

		// field: snakes the field, harvesting only what is ripe, going over what is in its way, unloading behind its start
		wipe(world, home);
		buildField(world, home, Direction.SOUTH, 3, 4, 0.5f, r); // right of south is west
		BlockPos rock = home.add(-1, 0, 2);
		world.setBlockState(rock, Blocks.COBBLESTONE.getDefaultState());
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		List<BlockPos> cells = new ArrayList<>(), ripeCells = new ArrayList<>();
		for (BlockPos p : BlockPos.iterate(home.add(-2, 0, 0), home.add(0, 0, 3))) {
			cells.add(p.toImmutable());
			if (Harvest.ripe(world.getBlockState(p))) ripeCells.add(p.toImmutable());
		}
		List<BlockState> before = cells.stream().map(world::getBlockState).toList();
		t = farmer(world, home, Direction.SOUTH);
		s = Miner.state(t);
		check.accept(s.fieldWidth == 9 && s.fieldLength == 9 && s.fieldHeight == 1 && s.delay == 5, "a field is 9x9x1 with a 5 minute wait by default");
		Farmer.press(t, Miner.TASK + FarmerTask.FIELD.ordinal());
		for (int i = 0; i < 6; i++) Farmer.press(t, Miner.WIDTH_DOWN);
		for (int i = 0; i < 5; i++) Farmer.press(t, Miner.WIDTH_DOWN + 2);
		Farmer.press(t, Farmer.DELAY_DOWN);
		check.accept(s.farmerTask() == FarmerTask.FIELD && s.fieldWidth == 3 && s.fieldLength == 4 && s.delay == 4, "the screen sets the field and the wait");
		Farmer.press(t, Farmer.DELAY_UP);
		for (int i = 0; i < 6; i++) Farmer.press(t, Farmer.DELAY_UP);
		check.accept(s.delay == 15, "the wait steps by 1 up to 10 minutes, then by 5: " + s.delay);
		s.delay = 1;
		Farmer.press(t, Miner.START);
		check.accept(s.phase == MinerState.DIG, "Farm starts a pass");
		run(t, world, s, MinerState.WAIT, 2000);
		boolean right = true;
		for (int i = 0; i < cells.size(); i++) {
			BlockPos p = cells.get(i);
			BlockState was = before.get(i), now = world.getBlockState(p);
			if (p.equals(rock)) right &= now.isOf(Blocks.COBBLESTONE);
			else if (Harvest.ripe(was)) right &= now.equals(((CropBlock) was.getBlock()).withAge(0));
			else right &= now.equals(was);
		}
		int stored = 0;
		if (world.getBlockEntity(behind) instanceof Inventory chest) for (int i = 0; i < chest.size(); i++) stored += chest.getStack(i).getCount();
		stored += s.items.stream().filter(Harvest::plantable).mapToInt(ItemStack::getCount).sum(); // the seeds it took back along
		check.accept(right && !ripeCells.isEmpty(), "a pass harvests and replants exactly the ripe crops, leaving the rest and the rock: " + ripeCells.size() + " ripe");
		check.accept(stored >= ripeCells.size() && onlySeeds(s), "and brings the harvest to the chest behind its start: " + stored);
		check.accept(s.items.stream().anyMatch(Harvest::plantable), "taking seeds back out for the next pass");
		check.accept(s.phase == MinerState.WAIT && s.status == Farmer.WAITING && s.wait == 1200 && t.getBlockPos().equals(home) && Miner.heading(s) == Direction.SOUTH,
			"then waits at home, facing the way it started, for its delay: " + s.status + " " + s.wait + " " + t.getBlockPos().subtract(home));
		MinerState back = MinerState.CODEC.parse(NbtOps.INSTANCE, MinerState.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow()).getOrThrow();
		check.accept(back.fieldWidth == 3 && back.fieldLength == 4 && back.fieldHeight == 1 && back.delay == 1 && back.wait == 1200 && back.phase == MinerState.WAIT
			&& back.farmerTask() == FarmerTask.FIELD, "field size, wait and countdown are saved");
		for (BlockPos p : cells) world.setBlockState(p, Harvest.ripened(world.getBlockState(p)));
		forward(t, world, 1199);
		check.accept(s.phase == MinerState.WAIT, "it waits the whole delay");
		forward(t, world, 2);
		check.accept(s.phase == MinerState.DIG, "then sets off on the next pass");
		int slow = run(t, world, s, MinerState.WAIT, 2000);
		boolean replanted = true;
		for (BlockPos p : cells) if (!p.equals(rock)) replanted &= Harvest.tended(world.getBlockState(p)) && !Harvest.ripe(world.getBlockState(p));
		check.accept(replanted, "the second pass harvests the regrown field");
		// kelp makes it twice as quick: the same all-ripe pass again, burning kelp
		for (BlockPos p : cells) world.setBlockState(p, Harvest.ripened(world.getBlockState(p)));
		s.wait = 0;
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP_BLOCK, 1));
		Farmer.work(t, world, s);
		int fast = run(t, world, s, MinerState.WAIT, 2000);
		check.accept(fast < slow * 0.65 && s.fuel > 0, "kelp speeds it up: " + fast + " ticks against " + slow + " without");
		// switched off and led out of its field, its job stops when it is switched on again
		Farmer.press(t, Miner.TOGGLE);
		Farmer.tick(t, world);
		check.accept(!s.on && !t.isAiDisabled(), "switched off, a farmer is an ordinary turtle");
		t.refreshPositionAndAngles(home.getX() + 5.5, home.getY(), home.getZ() + 0.5, 0, 0);
		Farmer.press(t, Miner.TOGGLE);
		check.accept(s.on && s.phase == MinerState.IDLE, "switched on outside its field, it stops its job");
		t.discard();

		// a field of vines and bushes: layers go up a wall of peppercorn vines
		wipe(world, home);
		boolean vines = buildVineWall(world, home, Direction.SOUTH, 3, 2);
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		t = farmer(world, home, Direction.SOUTH);
		s = Miner.state(t);
		s.task = FarmerTask.FIELD.ordinal();
		s.fieldWidth = 2; s.fieldLength = 3; s.fieldHeight = 2;
		Farmer.press(t, Miner.START);
		run(t, world, s, MinerState.WAIT, 2000);
		int bushes = 0;
		for (int z = 0; z < 3; z++) if (world.getBlockState(home.add(-1, 0, z)).get(SweetBerryBushBlock.AGE) == 1) bushes++;
		check.accept(bushes == 3 && count(world, behind, Items.SWEET_BERRIES) >= 6, "a field pass picks the berry bushes: " + bushes);
		if (vines) {
			BooleanProperty ripe = (BooleanProperty) pepper.getStateManager().getProperty("ripe");
			int picked = 0;
			for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) {
				BlockState v = world.getBlockState(home.add(0, y, z));
				if (v.isOf(pepper) && !v.get(ripe)) picked++;
			}
			Item peppercorns = Registries.ITEM.get(Identifier.of("eateverything", "peppercorns"));
			check.accept(picked == 6 && count(world, behind, peppercorns) >= 6, "and every peppercorn vine up the wall, keeping the vines: " + picked + " of 6");
		}
		t.discard();

		// bare ground: empty farmland is sown, dirt and grass tilled and sown, with seeds from the chest, picked at random
		wipe(world, home);
		buildBareField(world, home, Direction.SOUTH, 3, 3);
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		Inventory seedChest = (Inventory) world.getBlockEntity(behind);
		seedChest.setStack(0, new ItemStack(Items.WHEAT_SEEDS, 16));
		seedChest.setStack(1, new ItemStack(Items.CARROT, 16));
		seedChest.setStack(2, new ItemStack(Items.POTATO, 16));
		t = farmer(world, home, Direction.SOUTH);
		s = Miner.state(t);
		s.task = FarmerTask.FIELD.ordinal();
		s.fieldWidth = 3; s.fieldLength = 3;
		s.items.set(0, new ItemStack(Items.IRON_HOE));
		Farmer.press(t, Miner.START);
		run(t, world, s, MinerState.WAIT, 2000);
		int sown = 0;
		java.util.Set<Block> kinds = new java.util.HashSet<>();
		List<String> missed = new java.util.ArrayList<>();
		for (BlockPos p : BlockPos.iterate(home.add(-2, 0, 0), home.add(0, 0, 2))) {
			BlockState crop = world.getBlockState(p);
			if (Harvest.tended(crop) && world.getBlockState(p.down()).isOf(Blocks.FARMLAND)) { sown++; kinds.add(crop.getBlock()); }
			else missed.add(p.subtract(home).toShortString() + " " + crop.getBlock() + " on " + world.getBlockState(p.down()).getBlock() + ", light " + world.getBaseLightLevel(p, 0));
		}
		int left = seedChest.count(Items.WHEAT_SEEDS) + seedChest.count(Items.CARROT) + seedChest.count(Items.POTATO)
			+ s.items.stream().filter(Harvest::plantable).mapToInt(ItemStack::getCount).sum();
		check.accept(sown == 9 && left == 48 - 9, "a pass sows all of bare ground, tilling dirt and grass: " + sown + " of 9, " + left + " seeds left, phase " + s.phase + ", missed " + missed);
		check.accept(kinds.size() >= 2, "picking seeds at random: " + kinds);
		check.accept(s.items.get(0).getDamage() == 6 + 0, "its hoe wears a point per block tilled: " + s.items.get(0).getDamage());
		t.discard();
		wipe(world, home);
	}

	private FarmerCommands() {}
}
