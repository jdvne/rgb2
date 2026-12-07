package org.devines.cheloniculture.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtOps;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3i;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.MinerState;
import org.devines.cheloniculture.behavior.MinerTask;
import org.devines.cheloniculture.genetics.TurtleTypes;

import java.util.function.BiConsumer;

/** Mining turtle test helpers ({@code /cheloniculture miner ...}) and its selftest. */
public final class MinerCommands {
	private static final String TAG = "chelo_miner_test";

	public static LiteralArgumentBuilder<ServerCommandSource> node() {
		return CommandManager.literal("miner").executes(c -> setup(c, "fueled"))
			.then(CommandManager.literal("worn").executes(c -> setup(c, "worn")))
			.then(CommandManager.literal("mending").executes(c -> setup(c, "mending")))
			.then(CommandManager.literal("nofuel").executes(c -> setup(c, "nofuel")))
			.then(CommandManager.literal("pair").executes(MinerCommands::pair))
			.then(CommandManager.literal("ff").then(CommandManager.argument("ticks", IntegerArgumentType.integer(1, 100000))
				.executes(c -> fastForward(c, IntegerArgumentType.getInteger(c, "ticks")))));
	}

	/**
	 * A fueled miner 3 blocks ahead of the player, facing away, with a chest behind it (between you and it) and a wall of
	 * stone and ore ahead of it. Variants: a pickaxe about to break (spare in the chest), a worn Mending pickaxe, no kelp.
	 */
	private static int setup(CommandContext<ServerCommandSource> c, String kind) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing(), right = f.rotateYClockwise();
		BlockPos home = player.getBlockPos().offset(f, 3), chest = home.offset(f.getOpposite());
		for (TurtleEntity old : world.getEntitiesByClass(TurtleEntity.class, new Box(home).expand(24), t -> t.getCommandTags().contains(TAG))) {
			old.discard();
		}
		// a solid block ahead: 9 wide, 7 high (3 below its level), 14 long, with ores; air around its spot and the chest
		var r = world.getRandom();
		for (int fw = 1; fw <= 14; fw++) for (int side = -4; side <= 4; side++) for (int dy = -3; dy <= 3; dy++) {
			BlockPos p = home.offset(f, fw).offset(right, side).up(dy);
			int roll = r.nextInt(40);
			world.setBlockState(p, (roll == 0 ? Blocks.IRON_ORE : roll == 1 ? Blocks.COAL_ORE : roll == 2 ? Blocks.GOLD_ORE : Blocks.STONE).getDefaultState());
		}
		for (int side = -4; side <= 4; side++) for (int dy = -3; dy <= -1; dy++) {
			world.setBlockState(home.offset(right, side).up(dy), Blocks.STONE.getDefaultState()); // under its spot, for a quarry
		}
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(home.up(), Blocks.AIR.getDefaultState());
		world.setBlockState(chest, Blocks.CHEST.getDefaultState());
		if (world.getBlockEntity(chest) instanceof ChestBlockEntity box) {
			box.setStack(0, new ItemStack(Items.IRON_PICKAXE));
			if (!kind.equals("nofuel")) box.setStack(1, new ItemStack(Items.KELP, 32));
		}
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(home), TurtleTypes.MINING, false, false);
		t.addCommandTag(TAG);
		t.setPersistent();
		MinerState s = Miner.state(t);
		s.heading = f.getHorizontalQuarterTurns();
		t.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, f.getPositiveHorizontalDegrees(), 0);
		ItemStack pick = new ItemStack(Items.DIAMOND_PICKAXE);
		if (kind.equals("worn")) pick.setDamage(pick.getMaxDamage() - 2);
		if (kind.equals("mending")) {
			pick.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.MENDING), 1);
			pick.setDamage(600);
		}
		s.items.set(0, pick);
		s.items.set(MinerState.CHEST_SLOT, new ItemStack(Items.CHEST));
		if (!kind.equals("nofuel")) s.items.set(MinerState.FUEL_SLOT, new ItemStack(kind.equals("mending") ? Items.DRIED_KELP : Items.DRIED_KELP_BLOCK, kind.equals("mending") ? 4 : 2));
		String what = switch (kind) {
			case "worn" -> "its diamond pickaxe has 2 uses left; the chest behind it holds a spare iron pickaxe and kelp";
			case "mending" -> "a worn Mending diamond pickaxe (600 damage) and 4 dried kelp (about 66 stone while it mends, 133 without)";
			case "nofuel" -> "no kelp anywhere; the chest behind it holds a spare iron pickaxe";
			default -> "2 dried kelp blocks (about 660 stone with a diamond pickaxe); the chest behind it holds a spare iron pickaxe and 32 kelp";
		};
		src.sendFeedback(() -> Text.literal("Mining turtle 3 blocks ahead, facing the stone: " + what + ". /cheloniculture miner ff 600 runs its job 30s."), false);
		return 1;
	}

	/** Two mining turtles, switched off, plus seagrass to feed them. */
	private static int pair(CommandContext<ServerCommandSource> c) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
		ServerCommandSource src = c.getSource();
		var player = src.getPlayerOrThrow();
		ServerWorld world = src.getWorld();
		Direction f = player.getHorizontalFacing();
		BlockPos middle = player.getBlockPos().offset(f, 3);
		for (BlockPos p : BlockPos.iterate(middle.add(-3, -1, -3), middle.add(3, -1, 3))) world.setBlockState(p, Blocks.SAND.getDefaultState()); // to lay on
		for (BlockPos p : BlockPos.iterate(middle.add(-3, 0, -3), middle.add(3, 2, 3))) if (!world.getBlockState(p).isAir()) world.setBlockState(p, Blocks.AIR.getDefaultState());
		for (int i = -1; i <= 1; i += 2) {
			BlockPos at = player.getBlockPos().offset(f, 3).offset(f.rotateYClockwise(), i);
			TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(at), TurtleTypes.MINING, false, false);
			t.addCommandTag(TAG);
			Miner.state(t).items.set(0, new ItemStack(Items.IRON_PICKAXE));
			Miner.toggle(t); // off
		}
		player.giveItemStack(new ItemStack(Items.SEAGRASS, 4));
		src.sendFeedback(() -> Text.literal("Two switched-off mining turtles on a sand patch, and 4 seagrass. Feed both: they mate, then one lays eggs in the sand."), false);
		return 1;
	}

	private static int fastForward(CommandContext<ServerCommandSource> c, int ticks) {
		ServerCommandSource src = c.getSource();
		ServerWorld world = src.getWorld();
		Vec3d at = src.getPosition();
		TurtleEntity best = null;
		for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(at, at).expand(32), Miner::isMiner)) {
			if (best == null || t.squaredDistanceTo(at) < best.squaredDistanceTo(at)) best = t;
		}
		if (best == null) { src.sendError(Text.literal("No mining turtle within 32 blocks")); return 0; }
		Miner.fastForward(best, world, ticks);
		MinerState s = Miner.state(best);
		TurtleEntity ran = best;
		src.sendFeedback(() -> Text.literal("Ran the nearest miner " + ticks + " ticks: " + Text.translatable("miner.cheloniculture.status." + s.status, Miner.distanceLeft(ran, s)).getString()), false);
		return 1;
	}

	// ---- selftest ----

	private static TurtleEntity miner(ServerWorld world, BlockPos home, Direction facing) {
		TurtleEntity t = ChelonicultureCommand.spawnTurtle(world, Vec3d.ofBottomCenter(home), TurtleTypes.MINING, false, false);
		t.refreshPositionAndAngles(home.getX() + 0.5, home.getY(), home.getZ() + 0.5, facing.getPositiveHorizontalDegrees(), 0);
		Miner.state(t).heading = facing.getHorizontalQuarterTurns();
		Miner.tick(t, world);
		return t;
	}

	private static void run(TurtleEntity t, ServerWorld world, MinerState s, int steps) {
		for (int i = 0; i < steps && s.phase != MinerState.IDLE; i++) Miner.work(t, world, s, 20);
	}

	private static int count(ServerWorld world, BlockPos pos, Item item) {
		return world.getBlockEntity(pos) instanceof Inventory inv ? inv.count(item) : -1;
	}

	/** Empty the test area: containers first (so nothing spills), then blocks and loose items. */
	private static void wipe(ServerWorld world, BlockPos home) {
		BlockPos a = home.add(-7, -4, -6), b = home.add(7, 12, 12);
		for (BlockPos p : BlockPos.iterate(a, b)) if (world.getBlockEntity(p) instanceof Inventory inv) inv.clear();
		ChelonicultureCommand.clearBox(world, a, b);
		for (var item : world.getEntitiesByClass(net.minecraft.entity.ItemEntity.class, new Box(Vec3d.of(a), Vec3d.of(b)).expand(4), e -> true)) item.discard();
	}

	public static void selftest(ServerWorld world, BlockPos at, BiConsumer<Boolean, String> check) {
		// pure rules
		check.accept(Miner.target(new BlockPos(10, 64, -5), 3, -2, 4, true).equals(new BlockPos(13, 62, -1)), "relative move target = position + offsets");
		check.accept(Miner.target(new BlockPos(10, 64, -5), 3, -2, 4, false).equals(new BlockPos(3, -2, 4)), "absolute move target = the coordinates");
		check.accept(Miner.fuelCost(false) == 1 && Miner.fuelCost(true) == 2, "a block costs 1 fuel, 2 while mending");
		check.accept(Miner.fuelValue(new ItemStack(Items.KELP)) > 0 && Miner.fuelValue(new ItemStack(Items.DRIED_KELP)) > 0
			&& Miner.fuelValue(new ItemStack(Items.DRIED_KELP_BLOCK)) > 0 && Miner.fuelValue(new ItemStack(Items.COAL)) == 0, "kelp, dried kelp and kelp blocks are fuel, coal is not");
		for (int[] size : new int[][] {{1, 2, 5}, {3, 3, 3}, {2, 3, 4}}) {
			for (int i = 1; i < size[0] * size[1] * size[2]; i++) {
				Vec3i a = Miner.tunnelCell(i - 1, size[0], size[1]), b = Miner.tunnelCell(i, size[0], size[1]);
				check.accept(a.getManhattanDistance(b) == 1, "tunnel path step " + i + " of " + size[0] + "x" + size[1]);
			}
			check.accept(Miner.tunnelCell(0, size[0], size[1]).getY() == 0 && Miner.tunnelCell(size[0] * size[1] * size[2] - 1, size[0], size[1]).getY() == size[2] - 1, "tunnel goes forward");
		}
		var player = net.fabricmc.fabric.api.entity.FakePlayer.get(world);
		var mending = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.MENDING);

		// on/off: off it is an ordinary turtle, on it is held again; all of it is saved
		BlockPos home = at.up(40);
		wipe(world, home);
		TurtleEntity t = miner(world, home, Direction.SOUTH);
		MinerState s = Miner.state(t);
		check.accept(s.on && t.isAiDisabled() && t.hasNoGravity() && Miner.active(t), "a new miner is switched on and held");
		Miner.press(t, Miner.TOGGLE);
		Miner.tick(t, world);
		check.accept(!s.on && !t.isAiDisabled() && !t.hasNoGravity() && !Miner.active(t), "switched off it has AI and gravity again");
		Miner.press(t, Miner.FORWARD);
		check.accept(t.getBlockPos().equals(home), "switched off, the screen cannot move it");
		s.fuel = 7; s.tunnelWidth = 3; s.tunnelHeight = 3; s.tunnelLength = 24; s.relative = false; s.target = home.add(1, 2, 3).asLong(); s.then = MinerState.UNLOAD;
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.KELP, 5));
		MinerState back = MinerState.CODEC.parse(NbtOps.INSTANCE, MinerState.CODEC.encodeStart(NbtOps.INSTANCE, s).getOrThrow()).getOrThrow();
		check.accept(!back.on && back.fuel == 7 && back.tunnelWidth == 3 && back.tunnelHeight == 3 && back.tunnelLength == 24 && !back.relative
			&& back.target == s.target && back.then == MinerState.UNLOAD && back.items.get(MinerState.FUEL_SLOT).getCount() == 5, "on/off, fuel, tunnel and move settings are saved");
		s.then = MinerState.IDLE;
		t.refreshPositionAndAngles(home.getX() + 0.3, home.getY() + 0.4, home.getZ() + 0.8, 77, 0); // as if it wandered a bit
		Miner.press(t, Miner.TOGGLE);
		Miner.tick(t, world);
		check.accept(s.on && t.isAiDisabled() && t.hasNoGravity() && t.getBlockPos().equals(home) && Math.abs(t.getX() - home.getX() - 0.5) < 0.01
			&& Math.abs(t.getZ() - home.getZ() - 0.5) < 0.01 && Miner.heading(s) == Direction.SOUTH, "switched on again it is centered in its block, facing the same way");
		t.discard();

		// breeding: an off miner takes seagrass; an on one tells you to switch it off; two off miners mate
		wipe(world, home);
		for (BlockPos p : BlockPos.iterate(home.add(-4, -1, -4), home.add(4, -1, 4))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		TurtleEntity a = miner(world, home, Direction.SOUTH), b = miner(world, home.east(), Direction.SOUTH);
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.SEAGRASS, 4));
		player.interact(a, Hand.MAIN_HAND);
		check.accept(!a.isInLove() && player.getMainHandStack().getCount() == 4, "a switched-on miner is not fed");
		Miner.toggle(a);
		Miner.toggle(b);
		player.interact(a, Hand.MAIN_HAND);
		player.interact(b, Hand.MAIN_HAND);
		check.accept(a.isInLove() && b.isInLove() && player.getMainHandStack().getCount() == 2, "switched-off miners take seagrass and fall in love");
		for (int i = 0; i < 1200 && !a.hasEgg() && !b.hasEgg(); i++) {
			a.age++; a.tick();
			b.age++; b.tick();
			Miner.tick(a, world);
			Miner.tick(b, world);
		}
		check.accept(a.hasEgg() || b.hasEgg(), "two switched-off miners mate (one carries eggs)");
		a.discard();
		b.discard();
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);

		// kelp is optional: without it, it digs 1.5 times slower; burning kelp it digs at full speed, and only then does Mending repair
		wipe(world, home);
		t = miner(world, home, Direction.SOUTH);
		s = Miner.state(t);
		BlockPos front = home.south(), behind = home.north();
		s.items.set(0, new ItemStack(Items.DIAMOND_PICKAXE));
		Miner.press(t, Miner.TASK + MinerTask.BREAKER.ordinal());
		Miner.press(t, Miner.START);
		check.accept(s.phase == MinerState.BREAK, "a breaker starts without kelp: " + s.status);
		int perStone = Miner.digTicks(world, s.items.get(0), 1.5f);
		TurtleEntity breaker = t;
		MinerState bs = s;
		java.util.function.IntSupplier breakStone = () -> {
			world.setBlockState(front, Blocks.STONE.getDefaultState());
			int ticks = 0;
			while (world.getBlockState(front).isOf(Blocks.STONE) && ticks < 1000) { Miner.work(breaker, world, bs, 1); ticks++; }
			return ticks;
		};
		int slow = breakStone.getAsInt();
		check.accept(slow == (perStone * Miner.FUELED_RATE + Miner.UNFUELED_RATE - 1) / Miner.UNFUELED_RATE && s.fuel == 0,
			"without kelp, stone takes 1.5 times as long: " + slow + " ticks against " + perStone);
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP, 1));
		int fast = breakStone.getAsInt();
		int perKelp = Miner.fuelValue(new ItemStack(Items.DRIED_KELP));
		check.accept(fast == perStone && s.fuel == perKelp - perStone && s.items.get(MinerState.FUEL_SLOT).isEmpty(),
			"with kelp it digs at full speed, burning a point a tick: " + fast + " ticks, " + s.fuel + " fuel left");
		ItemStack mender = new ItemStack(Items.DIAMOND_PICKAXE);
		mender.addEnchantment(mending, 1);
		mender.setDamage(100);
		s.items.set(0, mender);
		s.fuel = 0;
		breakStone.getAsInt();
		check.accept(mender.getDamage() == 101, "without kelp a Mending pickaxe is not repaired: " + mender.getDamage());
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP, 1));
		breakStone.getAsInt();
		check.accept(mender.getDamage() == 101 + 1 - Miner.MEND_REPAIR && s.fuel == perKelp - 2 * perStone,
			"burning kelp, a worn Mending pickaxe is repaired, at twice the fuel: damage " + mender.getDamage() + ", " + s.fuel + " fuel left");

		// resupply: a breaker with no pickaxe takes one (and kelp) from the chest behind it, and another when it breaks
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		Inventory chest = (Inventory) world.getBlockEntity(behind);
		chest.setStack(0, new ItemStack(Items.IRON_PICKAXE));
		chest.setStack(1, new ItemStack(Items.KELP, 8));
		s.items.set(0, ItemStack.EMPTY);
		s.items.set(MinerState.FUEL_SLOT, ItemStack.EMPTY);
		s.fuel = 0;
		if (s.phase != MinerState.IDLE) Miner.press(t, Miner.START); // stop it (it waits for fuel) and start it again
		Miner.press(t, Miner.START);
		check.accept(s.phase == MinerState.BREAK && s.items.get(0).isOf(Items.IRON_PICKAXE) && s.items.get(MinerState.FUEL_SLOT).isOf(Items.KELP)
			&& count(world, behind, Items.IRON_PICKAXE) == 0 && count(world, behind, Items.KELP) == 0, "a breaker restocks pickaxe and kelp from the chest behind it: " + s.status);
		s.items.get(0).setDamage(s.items.get(0).getMaxDamage() - 1);
		chest.setStack(0, new ItemStack(Items.STONE_PICKAXE));
		world.setBlockState(front, Blocks.STONE.getDefaultState());
		for (int i = 0; i < 4 && world.getBlockState(front).isOf(Blocks.STONE); i++) Miner.work(t, world, s, 20);
		check.accept(world.getBlockState(front).isAir() && !s.items.get(0).isOf(Items.IRON_PICKAXE), "its last use breaks the iron pickaxe");
		world.setBlockState(front, Blocks.STONE.getDefaultState());
		for (int i = 0; i < 4 && world.getBlockState(front).isOf(Blocks.STONE); i++) Miner.work(t, world, s, 20);
		check.accept(world.getBlockState(front).isAir() && s.items.get(0).isOf(Items.STONE_PICKAXE) && count(world, behind, Items.STONE_PICKAXE) == 0,
			"then it equips the spare from the chest and carries on: " + s.status);
		t.discard();

		// a quarry whose pickaxe breaks goes home, takes the spare and finishes
		wipe(world, home);
		for (BlockPos p : BlockPos.iterate(home.add(-3, 0, 0), home.add(0, 0, 3))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		chest = (Inventory) world.getBlockEntity(behind);
		chest.setStack(0, new ItemStack(Items.DIAMOND_PICKAXE));
		t = miner(world, home, Direction.SOUTH); // facing +z, so its right is -x
		s = Miner.state(t);
		ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
		worn.setDamage(worn.getMaxDamage() - 1);
		s.items.set(0, worn);
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP_BLOCK, 1));
		s.width = 3; s.length = 3; s.depth = 1;
		Miner.press(t, Miner.START);
		run(t, world, s, 2000);
		boolean dug = true;
		for (BlockPos p : BlockPos.iterate(home.add(-2, 0, 0), home.add(0, 0, 2))) dug &= world.getBlockState(p).isAir();
		check.accept(s.status == Miner.DONE && dug && t.getBlockPos().equals(home) && s.items.get(0).isOf(Items.DIAMOND_PICKAXE) && count(world, behind, Items.DIAMOND_PICKAXE) == 0,
			"a quarry restocks its broken pickaxe from its chest and finishes: " + s.status);

		// off mid-quarry, walked away, on again: it goes back, unloads and finishes
		wipe(world, home);
		for (BlockPos p : BlockPos.iterate(home.add(-2, 0, 0), home.add(0, -1, 2))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		s.depth = 2;
		Miner.press(t, Miner.START);
		for (int i = 0; i < 2000 && s.index < 5; i++) Miner.work(t, world, s, 20);
		Miner.toggle(t);
		BlockPos away = home.add(3, 0, -2);
		t.refreshPositionAndAngles(away.getX() + 0.5, away.getY(), away.getZ() + 0.5, 0, 0);
		Miner.toggle(t);
		check.accept(s.phase == MinerState.TRAVEL, "switched on away from its quarry, it heads back: " + s.phase);
		run(t, world, s, 4000);
		dug = true;
		for (BlockPos p : BlockPos.iterate(home.add(-2, -1, 0), home.add(0, -1, 2))) dug &= world.getBlockState(p).isAir();
		check.accept(s.status == Miner.DONE && dug && t.getBlockPos().equals(home) && count(world, behind, Items.COBBLESTONE) > 10,
			"and resumes the quarry, finishing at home: " + s.status + " " + t.getBlockPos().subtract(home));

		// tunnel: 1x2 by 5 ahead, then 3x3 by 3, into the chest behind it
		wipe(world, home);
		for (BlockPos p : BlockPos.iterate(home.add(-3, -1, 0), home.add(3, 3, 7))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		world.setBlockState(home, Blocks.AIR.getDefaultState());
		world.setBlockState(behind, Blocks.CHEST.getDefaultState());
		s.items.set(MinerState.FUEL_SLOT, new ItemStack(Items.DRIED_KELP_BLOCK, 4));
		Miner.press(t, Miner.TASK + MinerTask.TUNNEL.ordinal());
		check.accept(s.task() == MinerTask.TUNNEL && s.tunnelWidth == 1 && s.tunnelHeight == 2, "the tunnel tab, 1 wide and 2 high by default");
		Miner.press(t, Miner.DEPTH_UP);
		check.accept(s.tunnelLength == 40, "the length buttons step by 8 past 8: " + s.tunnelLength);
		s.tunnelLength = 5;
		Miner.press(t, Miner.START);
		run(t, world, s, 2000);
		dug = true;
		for (BlockPos p : BlockPos.iterate(home, home.add(0, 1, 4))) dug &= world.getBlockState(p).isAir();
		check.accept(s.status == Miner.DONE && dug && world.getBlockState(home.add(0, 0, 5)).isOf(Blocks.STONE) && world.getBlockState(home.add(1, 0, 2)).isOf(Blocks.STONE)
			&& world.getBlockState(home.add(0, 2, 2)).isOf(Blocks.STONE) && t.getBlockPos().equals(home) && count(world, behind, Items.COBBLESTONE) == 9,
			"a 1x2 tunnel 5 long is dug and its 9 blocks unloaded: " + s.status + " " + count(world, behind, Items.COBBLESTONE));
		Miner.press(t, Miner.WIDTH_DOWN + 1);
		Miner.press(t, Miner.WIDTH_DOWN + 1);
		Miner.press(t, Miner.WIDTH_DOWN + 3);
		s.tunnelLength = 3;
		Miner.press(t, Miner.START);
		run(t, world, s, 4000);
		dug = true;
		for (BlockPos p : BlockPos.iterate(home.add(-1, 0, 0), home.add(1, 2, 2))) dug &= world.getBlockState(p).isAir() || p.equals(behind);
		check.accept(s.tunnelWidth == 3 && s.tunnelHeight == 3 && s.status == Miner.DONE && dug && world.getBlockState(home.add(2, 0, 1)).isOf(Blocks.STONE)
			&& world.getBlockState(home.add(0, -1, 1)).isOf(Blocks.STONE), "a 3x3 tunnel is centered on it, floor at its level: " + s.status);

		// move: to a block 2 up and 6 ahead, through stone; too far is refused
		wipe(world, home);
		for (BlockPos p : BlockPos.iterate(home.add(-5, -3, 2), home.add(5, 10, 4))) world.setBlockState(p, Blocks.STONE.getDefaultState());
		world.setBlockState(home.add(0, 2, 3), Blocks.BARREL.getDefaultState()); // in its way: it goes around
		int fuelBefore = s.fuel + s.items.get(MinerState.FUEL_SLOT).getCount() * Miner.fuelValue(new ItemStack(Items.DRIED_KELP_BLOCK));
		Miner.go(t, 0, 2, 6, true);
		check.accept(s.task() == MinerTask.MOVE && s.phase == MinerState.TRAVEL && BlockPos.fromLong(s.target).equals(home.add(0, 2, 6)), "Go sets a relative target and sets off");
		run(t, world, s, 4000);
		int fuelAfter = s.fuel + s.items.get(MinerState.FUEL_SLOT).getCount() * Miner.fuelValue(new ItemStack(Items.DRIED_KELP_BLOCK));
		check.accept(s.status == Miner.ARRIVED && t.getBlockPos().equals(home.add(0, 2, 6)) && world.getBlockState(home.add(0, 2, 3)).isOf(Blocks.BARREL) && fuelAfter < fuelBefore,
			"it digs its way there, around the barrel, burning kelp: " + s.status + " " + t.getBlockPos().subtract(home));
		BlockPos there = t.getBlockPos();
		Miner.go(t, there.getX(), there.getY() - 3, there.getZ() - 6, false);
		run(t, world, s, 4000);
		check.accept(s.status == Miner.ARRIVED && t.getBlockPos().equals(there.add(0, -3, -6)), "and to world coordinates: " + t.getBlockPos().subtract(there));
		Miner.go(t, 300, 0, 0, true);
		check.accept(s.status == Miner.TOO_FAR && s.phase == MinerState.IDLE, "a move more than " + Miner.MAX_TRAVEL + " blocks away is refused");
		t.discard();
		wipe(world, home);
	}

	private MinerCommands() {}
}
