package org.devines.cheloniculture.behavior;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3i;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.screen.MinerScreenHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.PriorityQueue;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The mining turtle: a pared-down ComputerCraft turtle. It never walks; it sits centered in a block, moves one block at a
 * time when told to, and runs one {@link MinerTask} at a time: quarrying a box in front of it (bringing the loot back to a chest
 * next to where it started), or standing still as a block breaker.
 *
 * <p>Quarry cells are local (right, forward, down) offsets from the start position; the box begins in the turtle's own column, with it in the near left corner.
 */
public final class Miner {
	public static final int READY = 0, DIGGING = 1, UNLOADING = 2, NO_PICKAXE = 3, BLOCKED = 4, NO_CHEST = 5, DONE = 6, SKIPPED = 7, WATCHING = 8, BREAKING = 9;
	/** Screen button ids. */
	public static final int FORWARD = 0, BACK = 1, UP = 2, DOWN = 3, LEFT = 4, RIGHT = 5, START = 6, WIDTH_DOWN = 7, DEPTH_UP = 12;
	/** Screen button id of the first task tab; tab i is {@code TASK + i}. */
	public static final int TASK = 20;
	public static final int MAX_SIDE = 16, MAX_DEPTH = 32;

	private static final int MOVE_TICKS = 4;
	/** How often a breaker with nothing in front looks again: quick enough for a cobblestone generator or a piston. */
	private static final int WATCH_TICKS = 2;
	/** Ticks left before the next step after a move. */
	private static final Map<TurtleEntity, Integer> REST = new WeakHashMap<>();
	/** Break progress in ticks; not worth saving. */
	private static final Map<TurtleEntity, Integer> PROGRESS = new WeakHashMap<>();

	public static boolean isMiner(TurtleEntity t) { return !t.isBaby() && Roles.of(t) == TurtleTypes.MINING; }

	public static MinerState state(TurtleEntity t) { return t.getAttachedOrCreate(ModAttachments.MINER, MinerState::new); }

	public static boolean equipped(TurtleEntity t) {
		MinerState s = t.getAttached(ModAttachments.MINER);
		return s != null && s.items.stream().anyMatch(i -> !i.isEmpty());
	}

	@Nullable
	public static ActionResult interact(TurtleEntity t, PlayerEntity player, Hand hand) {
		if (!isMiner(t) || hand != Hand.MAIN_HAND) return null;
		ItemStack stack = player.getStackInHand(hand);
		boolean pick = stack.isIn(ItemTags.PICKAXES);
		boolean chest = stack.isOf(Items.CHEST);
		if (!pick && !chest && !stack.isEmpty()) return null;
		if (!t.getWorld().isClient) {
			MinerState s = state(t);
			if (pick && s.items.get(0).isEmpty()) {
				s.items.set(0, stack.copyAndEmpty());
				t.setPersistent();
				t.playSound(SoundEvents.ENTITY_HORSE_SADDLE, 0.5f, 1.2f);
			} else if (chest && !s.chested()) {
				s.items.set(MinerState.CHEST_SLOT, stack.split(1)); // like loading a donkey
				t.setPersistent();
				t.playSound(SoundEvents.ENTITY_DONKEY_CHEST, 0.8f, 1f);
			} else if (player instanceof ServerPlayerEntity server) {
				open(t, server);
			}
		}
		return ActionResult.SUCCESS;
	}

	private static void open(TurtleEntity t, ServerPlayerEntity player) {
		player.openHandledScreen(new ExtendedScreenHandlerFactory<Integer>() {
			@Override public Integer getScreenOpeningData(ServerPlayerEntity p) { return t.getId(); }
			@Override public Text getDisplayName() { return t.getDisplayName(); }
			@Override public ScreenHandler createMenu(int syncId, PlayerInventory inventory, PlayerEntity p) {
				return new MinerScreenHandler(syncId, inventory, t);
			}
		});
	}

	public static void dropGear(ServerWorld world, TurtleEntity t) {
		MinerState s = t.getAttached(ModAttachments.MINER);
		if (s == null) return;
		for (int i = 0; i < MinerState.SLOTS; i++) {
			if (!s.items.get(i).isEmpty()) t.dropStack(world, s.items.get(i));
			s.items.set(i, ItemStack.EMPTY);
		}
	}

	public static void tick(TurtleEntity t, ServerWorld world) {
		if (!isMiner(t)) return;
		if (t.isLeashed()) { t.setNoGravity(false); return; } // being led somewhere: it settles into its new block once let go
		hold(t);
		MinerState s = state(t);
		sync(t, s);
		if (s.phase == MinerState.IDLE || REST.merge(t, -1, Integer::sum) > 0) return;
		if (s.phase == MinerState.BREAK) {
			REST.put(t, breaker(t, world, s, 1) ? 0 : WATCH_TICKS);
			return;
		}
		BlockPos before = t.getBlockPos();
		work(t, world, s, 1); // digging progresses every tick, so a better pickaxe really is quicker
		REST.put(t, t.getBlockPos().equals(before) ? 0 : MOVE_TICKS);
	}

	/** Mirror what shows on the model. */
	private static void sync(TurtleEntity t, MinerState s) {
		ItemStack pick = s.items.get(0), shown = t.getAttached(ModAttachments.TOOL);
		if (shown == null ? !pick.isEmpty() : !ItemStack.areItemsEqual(shown, pick)) t.setAttached(ModAttachments.TOOL, pick.copy());
		if (s.chested() != Boolean.TRUE.equals(t.getAttached(ModAttachments.CHESTED))) t.setAttached(ModAttachments.CHESTED, s.chested());
		boolean digging = s.phase == MinerState.DIG || s.phase == MinerState.BREAK && s.status == BREAKING;
		if (digging != Boolean.TRUE.equals(t.getAttached(ModAttachments.DIGGING))) t.setAttached(ModAttachments.DIGGING, digging);
	}

	/** Centered in its block, facing the way it was left, weightless. Nothing but its own screen turns it. */
	private static void hold(TurtleEntity t) {
		MinerState s = state(t);
		if (s.heading < 0) s.heading = Direction.fromHorizontalDegrees(t.getYaw()).getHorizontalQuarterTurns();
		t.setAiDisabled(true); // no wandering or looking around
		t.setNoGravity(true);
		BlockPos p = t.getBlockPos();
		float yaw = heading(s).getPositiveHorizontalDegrees();
		if (Math.abs(t.getX() - p.getX() - 0.5) > 0.001 || Math.abs(t.getZ() - p.getZ() - 0.5) > 0.001 || Math.abs(t.getY() - p.getY()) > 0.001) place(t, p, yaw);
		if (!Float.valueOf(yaw).equals(t.getAttached(ModAttachments.HEADING))) t.setAttached(ModAttachments.HEADING, yaw);
		t.setYaw(yaw);
		t.setPitch(0);
		t.bodyYaw = t.headYaw = t.prevBodyYaw = t.prevHeadYaw = yaw;
	}

	public static Direction heading(MinerState s) { return Direction.fromHorizontalQuarterTurns(Math.max(0, s.heading)); }

	private static void place(TurtleEntity t, BlockPos p, float yaw) {
		t.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
		t.setVelocity(0, 0, 0);
		t.velocityDirty = true;
	}

	public static void press(TurtleEntity t, int button) {
		if (!(t.getWorld() instanceof ServerWorld world) || !isMiner(t)) return;
		MinerState s = state(t);
		if (button >= WIDTH_DOWN && button <= DEPTH_UP) {
			if (s.phase != MinerState.IDLE) return;
			int which = (button - WIDTH_DOWN) / 2, step = (button - WIDTH_DOWN) % 2 == 0 ? -1 : 1;
			if (which == 0) s.width = Math.clamp(s.width + step, 1, MAX_SIDE);
			else if (which == 1) s.length = Math.clamp(s.length + step, 1, MAX_SIDE);
			else s.depth = Math.clamp(s.depth + step, 0, MAX_DEPTH); // 0 = no limit
			return;
		}
		if (button >= TASK && button < TASK + MinerTask.values().length) {
			if (s.phase != MinerState.IDLE) return; // stop the running task first
			s.task = button - TASK;
			s.status = READY;
			return;
		}
		if (button == START) {
			if (s.phase == MinerState.BREAK) {
				s.phase = MinerState.IDLE;
				s.status = READY;
				PROGRESS.remove(t);
			} else if (s.phase == MinerState.FINISH) { // pressed again on the way home: stop where it is
				s.phase = MinerState.IDLE;
				s.status = READY;
			} else if (s.phase != MinerState.IDLE) { // call it home to unload
				s.phase = MinerState.FINISH;
				s.status = UNLOADING;
			} else if (s.items.get(0).isEmpty()) {
				s.status = NO_PICKAXE;
			} else if (s.task() == MinerTask.BREAKER) {
				hold(t);
				s.phase = MinerState.BREAK;
				s.status = WATCHING;
				REST.remove(t);
			} else {
				hold(t);
				s.home = t.getBlockPos().asLong();
				s.facing = s.heading;
				s.index = 0;
				s.skipped = false;
				s.phase = MinerState.DIG;
				s.status = DIGGING;
			}
			return;
		}
		if (s.phase != MinerState.IDLE) return;
		hold(t);
		Direction facing = heading(s);
		if (button == LEFT || button == RIGHT) {
			s.heading = (button == LEFT ? facing.rotateYCounterclockwise() : facing.rotateYClockwise()).getHorizontalQuarterTurns();
			hold(t);
			return;
		}
		Direction move = switch (button) { case FORWARD -> facing; case BACK -> facing.getOpposite(); case UP -> Direction.UP; case DOWN -> Direction.DOWN; default -> null; };
		if (move == null) return;
		BlockPos to = t.getBlockPos().offset(move);
		if (passable(world, to)) {
			place(t, to, t.getYaw());
			s.status = READY;
		} else {
			s.status = BLOCKED;
		}
	}

	/** The i-th quarry cell as (right, forward, down): a snake through each layer, reversed on every other one. */
	public static Vec3i cell(int i, int width, int length) {
		int area = width * length, layer = i / area, k = i % area;
		if (layer % 2 == 1) k = area - 1 - k;
		int row = k / width, col = k % width;
		if (row % 2 == 1) col = width - 1 - col;
		return new Vec3i(col, row, layer);
	}

	private static BlockPos world(MinerState s, Vec3i cell) {
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing);
		return BlockPos.fromLong(s.home).offset(facing, cell.getY()).offset(facing.rotateYClockwise(), cell.getX()).down(cell.getZ());
	}

	private static Vec3i local(MinerState s, BlockPos pos) {
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing), right = facing.rotateYClockwise();
		BlockPos d = pos.subtract(BlockPos.fromLong(s.home));
		return new Vec3i(d.getX() * right.getOffsetX() + d.getZ() * right.getOffsetZ(), d.getX() * facing.getOffsetX() + d.getZ() * facing.getOffsetZ(), -d.getY());
	}

	/** One step of a job: at most one block moved or one block worked on. {@code ticks} is the time it stands for. */
	public static void work(TurtleEntity t, ServerWorld world, MinerState s, int ticks) {
		if (s.phase == MinerState.BREAK) {
			breaker(t, world, s, ticks);
			return;
		}
		Vec3i at = local(s, t.getBlockPos());
		int cells = s.depth == 0 ? Integer.MAX_VALUE : s.width * s.length * s.depth;
		if (s.phase == MinerState.DIG) {
			if (s.index >= cells) { s.phase = MinerState.FINISH; s.status = UNLOADING; return; }
			if (!s.hasRoom()) { s.phase = MinerState.UNLOAD; s.status = UNLOADING; return; }
			if (s.items.get(0).isEmpty()) { giveUp(s, NO_PICKAXE); return; }
			Vec3i goal = cell(s.index, s.width, s.length);
			if (world(s, goal).getY() < world.getBottomY()) { s.phase = MinerState.FINISH; s.status = UNLOADING; return; }
			if (at.equals(goal)) { s.index++; return; }
			Vec3i next = workable(world, s, world(s, goal)) ? step(world, s, at, goal) : null;
			if (next == null) { // something it leaves alone, or walled off by such things: carry on with the rest
				s.index++;
				s.skipped = true;
				return;
			}
			advance(t, world, s, world(s, next), ticks);
			return;
		}
		if (!at.equals(Vec3i.ZERO)) {
			Vec3i next = step(world, s, at, Vec3i.ZERO);
			if (next == null) { s.phase = MinerState.IDLE; s.status = BLOCKED; return; }
			advance(t, world, s, world(s, next), ticks);
			return;
		}
		boolean emptied = unload(world, BlockPos.fromLong(s.home), s);
		s.heading = s.facing; // home again: face the way it was set down
		hold(t);
		if (s.phase == MinerState.FINISH) {
			s.phase = MinerState.IDLE;
			if (!emptied) s.status = NO_CHEST;
			else if (s.status != NO_PICKAXE) s.status = s.skipped ? SKIPPED : DONE;
		} else if (emptied || s.hasRoom()) {
			s.phase = MinerState.DIG;
			s.status = DIGGING;
		} else {
			s.status = NO_CHEST; // waits here until a chest with room appears
		}
	}

	private static boolean passable(ServerWorld world, BlockPos pos) {
		return world.isInBuildLimit(pos) && world.getBlockState(pos).isReplaceable();
	}

	private static void advance(TurtleEntity t, ServerWorld world, MinerState s, BlockPos to, int ticks) {
		// during a job it looks where it is going: turn toward the block it is about to enter or mine (up and down keep the facing)
		BlockPos d = to.subtract(t.getBlockPos());
		if (d.getX() != 0 || d.getZ() != 0) {
			s.heading = Direction.getFacing(d.getX(), 0, d.getZ()).getHorizontalQuarterTurns();
			hold(t);
		}
		if (passable(world, to)) {
			place(t, to, t.getYaw());
			PROGRESS.remove(t);
			return;
		}
		ItemStack pick = s.items.get(0);
		if (pick.isEmpty() || !workable(world, s, to)) { giveUp(s, pick.isEmpty() ? NO_PICKAXE : BLOCKED); return; }
		dig(t, world, s, to, ticks, null, Direction.UP);
	}

	/**
	 * Block breaker duty, one step: the turtle stays put and breaks whatever it may mine in front of it. Drops go into a
	 * container right behind it, else its cargo, else the ground. True while it is working on a block.
	 */
	private static boolean breaker(TurtleEntity t, ServerWorld world, MinerState s, int ticks) {
		hold(t);
		Direction facing = heading(s);
		BlockPos front = t.getBlockPos().offset(facing);
		Inventory behind = HopperBlockEntity.getInventoryAt(world, t.getBlockPos().offset(facing.getOpposite()));
		if (behind != null && !s.emptied()) { // a chest put behind it later takes what it collected meanwhile
			for (int i = 1; i < MinerState.SLOTS; i++) {
				if (i != MinerState.CHEST_SLOT && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, behind, s.items.get(i), facing));
			}
		}
		boolean empty = passable(world, front);
		if (s.items.get(0).isEmpty() || empty || !workable(world, s, front)) {
			PROGRESS.remove(t);
			s.status = s.items.get(0).isEmpty() ? NO_PICKAXE : empty ? WATCHING : BLOCKED;
			return false;
		}
		s.status = BREAKING;
		dig(t, world, s, front, ticks, behind, facing);
		return true;
	}

	/**
	 * Work {@code ticks} on the block at {@code to}, which it may mine. Once it breaks, the drops go into {@code into}
	 * (through its {@code side} face) if given, then the cargo, then the ground, and the pickaxe takes a point of wear.
	 */
	private static void dig(TurtleEntity t, ServerWorld world, MinerState s, BlockPos to, int ticks, @Nullable Inventory into, Direction side) {
		BlockState block = world.getBlockState(to);
		ItemStack pick = s.items.get(0);
		int done = PROGRESS.merge(t, ticks, Integer::sum);
		if (done < digTicks(world, pick, block.getHardness(world, to))) {
			if (done % 4 == 0) world.playSound(null, to, block.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.4f, 0.8f);
			return;
		}
		PROGRESS.remove(t);
		for (ItemStack drop : Block.getDroppedStacks(block, world, to, world.getBlockEntity(to), t, pick)) {
			ItemStack rest = into == null ? drop : HopperBlockEntity.transfer(null, into, drop, side);
			rest = stow(s, rest);
			if (!rest.isEmpty()) Block.dropStack(world, t.getBlockPos(), rest);
		}
		world.breakBlock(to, false, t);
		pick.damage(1, world, null, item -> t.playSound(SoundEvents.ENTITY_ITEM_BREAK, 1f, 1f));
	}

	/** A quarry that cannot continue still brings its loot home; if even the way home is shut it stops where it is. */
	private static void giveUp(MinerState s, int why) {
		s.phase = s.phase == MinerState.DIG ? MinerState.FINISH : MinerState.IDLE;
		s.status = why;
	}

	/**
	 * Can the turtle get into this block? It never destroys containers or machines, unbreakable blocks, or anything its
	 * pickaxe could not harvest; it goes around those.
	 */
	private static boolean workable(ServerWorld world, MinerState s, BlockPos pos) {
		if (passable(world, pos)) return true;
		BlockState block = world.getBlockState(pos);
		ItemStack pick = s.items.get(0);
		return !pick.isEmpty() && world.isInBuildLimit(pos) && world.getBlockEntity(pos) == null && block.getHardness(world, pos) >= 0
			&& (!block.isToolRequired() || pick.isSuitableFor(block));
	}

	/** The first move of a shortest way from {@code from} to {@code to} inside the quarry box (which holds the start block), or null. */
	@Nullable
	private static Vec3i step(ServerWorld world, MinerState s, Vec3i from, Vec3i to) {
		int deepest = s.depth > 0 ? s.depth : Math.max(from.getZ(), to.getZ()) + 2;
		// A* from the target back to us (so the cell that reaches us is the next move); deep quarries stay cheap
		PriorityQueue<long[]> order = new PriorityQueue<>(Comparator.<long[]>comparingLong(e -> e[0]).thenComparingLong(e -> -e[1]));
		List<Vec3i> cells = new ArrayList<>(List.of(to));
		Set<Vec3i> seen = new HashSet<>(cells);
		order.add(new long[] {to.getManhattanDistance(from), 0, 0});
		while (!order.isEmpty() && cells.size() < 20_000) {
			long[] e = order.poll();
			Vec3i here = cells.get((int) e[2]);
			for (Direction d : Direction.values()) {
				Vec3i n = here.add(d.getOffsetX(), d.getOffsetY(), d.getOffsetZ());
				if (n.equals(from)) return here;
				boolean inside = n.getX() >= 0 && n.getX() < s.width && n.getY() >= 0 && n.getY() < s.length && n.getZ() >= 0 && n.getZ() < deepest;
				if (inside && seen.add(n) && workable(world, s, world(s, n))) {
					order.add(new long[] {e[1] + 1 + n.getManhattanDistance(from), e[1] + 1, cells.size()});
					cells.add(n);
				}
			}
		}
		return null;
	}

	/**
	 * Ticks to dig a block. The pickaxe's speed on stone (plus Efficiency) counts for every block, dirt included, so
	 * wood, stone, iron, diamond, netherite and gold are each visibly different.
	 */
	public static int digTicks(ServerWorld world, ItemStack pick, float hardness) {
		float speed = Math.max(1f, pick.getMiningSpeedMultiplier(Blocks.STONE.getDefaultState()));
		int efficiency = EnchantmentHelper.getLevel(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.EFFICIENCY), pick);
		if (efficiency > 0) speed += efficiency * efficiency + 1;
		return Math.max(1, (int) Math.ceil(hardness * 60 / speed));
	}

	private static ItemStack stow(MinerState s, ItemStack stack) {
		for (int i = 1; i < MinerState.SLOTS && !stack.isEmpty(); i++) {
			if (!s.cargo(i)) continue;
			ItemStack have = s.items.get(i);
			if (have.isEmpty()) {
				s.items.set(i, stack.copy());
				return ItemStack.EMPTY;
			}
			if (ItemStack.areItemsAndComponentsEqual(have, stack)) {
				int moved = Math.min(stack.getCount(), have.getMaxCount() - have.getCount());
				have.increment(moved);
				stack.decrement(moved);
			}
		}
		return stack;
	}

	/** Move the cargo into any container touching the start position. True when nothing is left. */
	private static boolean unload(ServerWorld world, BlockPos home, MinerState s) {
		for (Direction d : Direction.values()) {
			Inventory chest = HopperBlockEntity.getInventoryAt(world, home.offset(d));
			if (chest == null) continue;
			for (int i = 1; i < MinerState.SLOTS; i++) {
				if (i != MinerState.CHEST_SLOT && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, chest, s.items.get(i), d.getOpposite()));
			}
		}
		return s.emptied();
	}

	private Miner() {}
}
