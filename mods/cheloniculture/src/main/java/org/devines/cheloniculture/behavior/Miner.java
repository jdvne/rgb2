package org.devines.cheloniculture.behavior;

import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.registry.tag.TagKey;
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

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.PriorityQueue;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Predicate;

/**
 * The mining turtle: a pared-down ComputerCraft turtle. Switched on, it never walks; it sits centered in a block, moves one
 * block at a time when told to, and runs one {@link MinerTask} at a time: quarrying a box or digging a tunnel in front of it
 * (bringing the loot back to a chest next to where it started), standing still as a block breaker, or travelling to a block.
 * Switched off, it is an ordinary turtle (it wanders, follows seagrass and breeds) and its job waits.
 *
 * <p>It digs without fuel, a bit slowly; kelp in its fuel slot burns while it digs and makes it dig faster
 * ({@link #FUELED_RATE} against {@link #UNFUELED_RATE}). Only while it burns fuel does a Mending pickaxe get repaired (and the
 * fuel then burns twice as fast). When the pickaxe breaks it restocks from the chest it unloads into (the one behind it, for a
 * breaker), and it tops up an empty fuel slot from there too.
 *
 * <p>The farmer turtle ({@link Farmer}) shares the state, the screen, the on/off switch and the helpers here.
 *
 * <p>Dig cells are local (right, forward, down) offsets from the start position. A quarry box begins in the turtle's own
 * column, with it in the near left corner; a tunnel is centered on it, its floor at the turtle's level.
 */
public final class Miner {
	/** Statuses (saved and shown by number). NO_FUEL is no longer set (kelp is optional) but keeps its number. */
	public static final int READY = 0, DIGGING = 1, UNLOADING = 2, NO_PICKAXE = 3, BLOCKED = 4, NO_CHEST = 5, DONE = 6, SKIPPED = 7, WATCHING = 8, BREAKING = 9,
		NO_FUEL = 10, ARRIVED = 11, TRAVELING = 12, TOO_FAR = 13;
	/** Screen button ids. */
	public static final int FORWARD = 0, BACK = 1, UP = 2, DOWN = 3, LEFT = 4, RIGHT = 5, START = 6, WIDTH_DOWN = 7, DEPTH_UP = 12, TOGGLE = 13, RELATIVE = 14;
	/** Screen button id of the first task tab; tab i is {@code TASK + i}. */
	public static final int TASK = 20;
	public static final int MAX_SIDE = 16, MAX_DEPTH = 32, MAX_TUNNEL_SIDE = 9, MAX_TUNNEL = 128;
	/** How far (on any axis) the move task goes in one trip. */
	public static final int MAX_TRAVEL = 256;
	/** Durability a Mending pickaxe gets back per block dug, while it burns double fuel. */
	public static final int MEND_REPAIR = 2;
	/** Dig progress per tick with fuel burning, and without: unfueled it takes 1.5 times as long. */
	public static final int FUELED_RATE = 3, UNFUELED_RATE = 2;

	private static final int MOVE_TICKS = 4;
	/** How often a breaker with nothing in front looks again: quick enough for a cobblestone generator or a piston. */
	private static final int WATCH_TICKS = 2;
	/** How often a turtle waiting at home for a pickaxe, fuel or chest room looks again. */
	private static final int WAIT_TICKS = 20;
	/** Extra route cost of a block that has to be dug, so travel goes around small obstacles. */
	private static final int DIG_COST = 3;
	private static final int ROUTE_NODES = 8000;
	/** Ticks left before the next step after a move. */
	private static final Map<TurtleEntity, Integer> REST = new WeakHashMap<>();
	/** Break progress in ticks; not worth saving. */
	private static final Map<TurtleEntity, Integer> PROGRESS = new WeakHashMap<>();
	/** The route a traveling turtle follows; planned again whenever it runs out or is blocked. */
	private static final Map<TurtleEntity, ArrayDeque<BlockPos>> PATH = new WeakHashMap<>();

	public static boolean isMiner(TurtleEntity t) { return !t.isBaby() && Roles.of(t) == TurtleTypes.MINING; }

	/** A grown mining or farmer turtle: one with a job, a screen and an on/off switch. */
	public static boolean isWorker(TurtleEntity t) { return isMiner(t) || Farmer.isFarmer(t); }

	/** A worker that is switched on: held in place, no AI. (The client only sees the AI flag.) */
	public static boolean active(TurtleEntity t) {
		if (!isWorker(t)) return false;
		return t.getWorld().isClient ? t.isAiDisabled() : state(t).on;
	}

	public static MinerState state(TurtleEntity t) { return t.getAttachedOrCreate(ModAttachments.MINER, MinerState::new); }

	public static boolean equipped(TurtleEntity t) {
		MinerState s = t.getAttached(ModAttachments.MINER);
		return s != null && s.items.stream().anyMatch(i -> !i.isEmpty());
	}

	@Nullable
	public static ActionResult interact(TurtleEntity t, PlayerEntity player, Hand hand) {
		if (!isWorker(t) || hand != Hand.MAIN_HAND) return null;
		ItemStack stack = player.getStackInHand(hand);
		if (t.isBreedingItem(stack)) {
			if (!active(t)) return null; // switched off: fed like any turtle
			if (!t.getWorld().isClient) player.sendMessage(Text.translatable("miner.cheloniculture.breed_off"), true);
			return ActionResult.SUCCESS;
		}
		boolean pick = stack.isIn(tool(t));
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

	/** What goes in slot 0: a pickaxe for a miner, a hoe for a farmer. */
	public static TagKey<Item> tool(TurtleEntity t) { return Farmer.isFarmer(t) ? ItemTags.HOES : ItemTags.PICKAXES; }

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
		MinerState s = state(t);
		if (s.on && t.isLeashed()) t.detachLeash(); // switched on while on a lead: it lets go (and drops the lead)
		if (!s.on) {
			release(t);
			sync(t, s, false);
			return;
		}
		hold(t);
		sync(t, s, s.on && (s.phase == MinerState.DIG || s.phase == MinerState.BREAK && s.status == BREAKING || s.phase == MinerState.TRAVEL && PROGRESS.containsKey(t)));
		if (s.phase == MinerState.IDLE || REST.merge(t, -1, Integer::sum) > 0) return;
		if (s.phase == MinerState.BREAK) {
			REST.put(t, breaker(t, world, s, 1) ? 0 : WATCH_TICKS);
			return;
		}
		BlockPos before = t.getBlockPos();
		int wait = work(t, world, s, 1); // digging progresses every tick, so a better pickaxe really is quicker
		REST.put(t, Math.max(wait, t.getBlockPos().equals(before) ? 0 : MOVE_TICKS));
	}

	/** Mirror what shows on the model: the tool in its flipper (swinging while {@code digging}) and a chest on its back. */
	static void sync(TurtleEntity t, MinerState s, boolean digging) {
		ItemStack pick = s.items.get(0), shown = t.getAttached(ModAttachments.TOOL);
		if (shown == null ? !pick.isEmpty() : !ItemStack.areItemsEqual(shown, pick)) t.setAttached(ModAttachments.TOOL, pick.copy());
		if (s.chested() != Boolean.TRUE.equals(t.getAttached(ModAttachments.CHESTED))) t.setAttached(ModAttachments.CHESTED, s.chested());
		if (digging != Boolean.TRUE.equals(t.getAttached(ModAttachments.DIGGING))) t.setAttached(ModAttachments.DIGGING, digging);
	}

	/** Centered in its block, facing the way it was left, weightless. Nothing but its own screen turns it. */
	static void hold(TurtleEntity t) {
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

	/** Switched off: an ordinary turtle again. */
	static void release(TurtleEntity t) {
		if (t.isAiDisabled()) t.setAiDisabled(false);
		if (t.hasNoGravity()) t.setNoGravity(false);
		if (t.getAttached(ModAttachments.HEADING) != null) t.removeAttached(ModAttachments.HEADING);
	}

	public static Direction heading(MinerState s) { return Direction.fromHorizontalQuarterTurns(Math.max(0, s.heading)); }

	static void place(TurtleEntity t, BlockPos p, float yaw) {
		t.refreshPositionAndAngles(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, yaw, 0);
		t.setVelocity(0, 0, 0);
		t.velocityDirty = true;
	}

	/**
	 * Switch it on or off. Off, its job (if any) waits; on, it settles into the block it is in and carries on. A quarry or
	 * tunnel it was walked away from is found again: it travels back to the start, unloads and resumes.
	 */
	public static void toggle(TurtleEntity t) {
		MinerState s = state(t);
		s.on = !s.on;
		PROGRESS.remove(t);
		PATH.remove(t);
		REST.remove(t);
		if (!s.on) {
			release(t);
			return;
		}
		hold(t);
		boolean job = s.phase == MinerState.DIG || s.phase == MinerState.UNLOAD || s.phase == MinerState.FINISH;
		Vec3i at = local(s, t.getBlockPos());
		if (job && !inside(s, at, at, at)) {
			s.then = s.phase == MinerState.FINISH ? MinerState.FINISH : MinerState.UNLOAD;
			s.target = s.home;
			s.phase = MinerState.TRAVEL;
			s.status = TRAVELING;
		}
	}

	public static void press(TurtleEntity t, int button) {
		if (!(t.getWorld() instanceof ServerWorld world) || !isMiner(t)) return;
		MinerState s = state(t);
		if (button == TOGGLE) { toggle(t); return; }
		if (button == RELATIVE) { s.relative = !s.relative; return; }
		if (button >= TASK && button < TASK + MinerTask.values().length) {
			if (s.phase != MinerState.IDLE) return; // stop the running task first
			s.task = button - TASK;
			s.status = READY;
			return;
		}
		if (!s.on) return; // everything else needs it switched on
		if (button >= WIDTH_DOWN && button <= DEPTH_UP) {
			if (s.phase != MinerState.IDLE) return;
			int which = (button - WIDTH_DOWN) / 2, step = (button - WIDTH_DOWN) % 2 == 0 ? -1 : 1;
			if (s.task() == MinerTask.TUNNEL) {
				if (which == 0) s.tunnelWidth = Math.clamp(s.tunnelWidth + step, 1, MAX_TUNNEL_SIDE);
				else if (which == 1) s.tunnelHeight = Math.clamp(s.tunnelHeight + step, 1, MAX_TUNNEL_SIDE);
				else s.tunnelLength = Math.clamp(s.tunnelLength + (step > 0 ? (s.tunnelLength < 8 ? 1 : 8) : (s.tunnelLength <= 8 ? -1 : -8)), 1, MAX_TUNNEL);
			} else if (which == 0) s.width = Math.clamp(s.width + step, 1, MAX_SIDE);
			else if (which == 1) s.length = Math.clamp(s.length + step, 1, MAX_SIDE);
			else s.depth = Math.clamp(s.depth + step, 0, MAX_DEPTH); // 0 = no limit
			return;
		}
		if (button == START) {
			if (s.phase == MinerState.BREAK || s.phase == MinerState.FINISH || s.phase == MinerState.TRAVEL && s.then != MinerState.UNLOAD) {
				stop(t, s); // a breaker or a move, or pressed again on the way home: stop where it is
			} else if (s.phase == MinerState.TRAVEL) { // back to a job it was walked away from: just bring the loot home
				s.then = MinerState.FINISH;
			} else if (s.phase != MinerState.IDLE) { // call it home to unload
				s.phase = MinerState.FINISH;
				s.status = UNLOADING;
			} else {
				start(t, world, s);
			}
			return;
		}
		if (s.phase != MinerState.IDLE) return;
		nudge(t, s, button, p -> passable(world, p), READY, BLOCKED);
	}

	/**
	 * The screen's movement buttons: turn, or move a block into a space {@code open} allows. Sets {@code ok} or
	 * {@code blocked} as the status after a move.
	 */
	static void nudge(TurtleEntity t, MinerState s, int button, Predicate<BlockPos> open, int ok, int blocked) {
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
		if (open.test(to)) {
			place(t, to, t.getYaw());
			s.status = ok;
		} else {
			s.status = blocked;
		}
	}

	private static void stop(TurtleEntity t, MinerState s) {
		s.phase = MinerState.IDLE;
		s.status = READY;
		s.then = MinerState.IDLE;
		PROGRESS.remove(t);
		PATH.remove(t);
	}

	private static void start(TurtleEntity t, ServerWorld world, MinerState s) {
		hold(t);
		BlockPos here = t.getBlockPos();
		MinerTask task = s.task();
		if (task == MinerTask.BREAKER) {
			Inventory behind = HopperBlockEntity.getInventoryAt(world, here.offset(heading(s).getOpposite()));
			if (behind != null) resupply(s, behind, ItemTags.PICKAXES);
		} else {
			resupplyAround(world, here, s);
		}
		if (task == MinerTask.MOVE) { // no pickaxe or fuel needed through open space
			if (here.asLong() == s.target) { s.status = ARRIVED; return; }
			s.then = MinerState.IDLE;
			s.phase = MinerState.TRAVEL;
			s.status = TRAVELING;
			PATH.remove(t);
			return;
		}
		if (s.items.get(0).isEmpty()) { s.status = NO_PICKAXE; return; }
		REST.remove(t);
		if (task == MinerTask.BREAKER) {
			s.phase = MinerState.BREAK;
			s.status = WATCHING;
			return;
		}
		s.home = here.asLong();
		s.facing = s.heading;
		s.index = 0;
		s.skipped = false;
		s.phase = MinerState.DIG;
		s.status = DIGGING;
	}

	/** The block a move to (x, y, z) goes to: world coordinates, or offsets from {@code at}. */
	public static BlockPos target(BlockPos at, int x, int y, int z, boolean relative) {
		return relative ? at.add(x, y, z) : new BlockPos(x, y, z);
	}

	/** The screen's Go: switch to the move task and set off for (x, y, z). */
	public static void go(TurtleEntity t, int x, int y, int z, boolean relative) {
		if (!(t.getWorld() instanceof ServerWorld world) || !isMiner(t)) return;
		MinerState s = state(t);
		if (!s.on || s.phase != MinerState.IDLE) return;
		s.relative = relative;
		s.task = MinerTask.MOVE.ordinal();
		BlockPos to = target(t.getBlockPos(), x, y, z, relative);
		BlockPos d = to.subtract(t.getBlockPos());
		if (Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) > MAX_TRAVEL || !world.isInBuildLimit(to)) {
			s.status = TOO_FAR;
			return;
		}
		s.target = to.asLong();
		start(t, world, s);
	}

	/** The i-th quarry cell as (right, forward, down): a snake through each layer, reversed on every other one. */
	public static Vec3i cell(int i, int width, int length) {
		int area = width * length, layer = i / area, k = i % area;
		if (layer % 2 == 1) k = area - 1 - k;
		int row = k / width, col = k % width;
		if (row % 2 == 1) col = width - 1 - col;
		return new Vec3i(col, row, layer);
	}

	/** The i-th tunnel cell as (right, forward, down): a snake through each cross-section (bottom row first), one slice after another. */
	public static Vec3i tunnelCell(int i, int width, int height) {
		int area = width * height, slice = i / area, k = i % area;
		if (slice % 2 == 1) k = area - 1 - k;
		int row = k / width, col = k % width;
		if (row % 2 == 1) col = width - 1 - col;
		return new Vec3i(col - (width - 1) / 2, slice, -row);
	}

	private static boolean tunnel(MinerState s) { return s.task() == MinerTask.TUNNEL; }

	private static int cells(MinerState s) {
		if (tunnel(s)) return s.tunnelWidth * s.tunnelHeight * s.tunnelLength;
		return s.depth == 0 ? Integer.MAX_VALUE : s.width * s.length * s.depth;
	}

	private static Vec3i cellAt(MinerState s, int i) { return tunnel(s) ? tunnelCell(i, s.tunnelWidth, s.tunnelHeight) : cell(i, s.width, s.length); }

	/** Inside the job's box (which holds the start block). An unlimited quarry is cut off a little below both ends of the search. */
	private static boolean inside(MinerState s, Vec3i n, Vec3i from, Vec3i to) {
		if (tunnel(s)) {
			int left = -(s.tunnelWidth - 1) / 2;
			return n.getX() >= left && n.getX() < left + s.tunnelWidth && n.getY() >= 0 && n.getY() < s.tunnelLength && n.getZ() <= 0 && n.getZ() > -s.tunnelHeight;
		}
		int deepest = s.depth > 0 ? s.depth : Math.max(from.getZ(), to.getZ()) + 2;
		return n.getX() >= 0 && n.getX() < s.width && n.getY() >= 0 && n.getY() < s.length && n.getZ() >= 0 && n.getZ() < deepest;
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

	/**
	 * One step of a job: at most one block moved or one block worked on. {@code ticks} is the time it stands for. Returns
	 * how long to rest before the next step (when it is waiting for something).
	 */
	public static int work(TurtleEntity t, ServerWorld world, MinerState s, int ticks) {
		if (s.phase == MinerState.BREAK) {
			breaker(t, world, s, ticks);
			return 0;
		}
		if (s.phase == MinerState.TRAVEL) {
			travel(t, world, s, ticks);
			return 0;
		}
		if (s.phase == MinerState.IDLE) return 0;
		Vec3i at = local(s, t.getBlockPos());
		if (s.phase == MinerState.DIG) {
			if (s.index >= cells(s)) { s.phase = MinerState.FINISH; s.status = UNLOADING; return 0; }
			if (!s.hasRoom()) { s.phase = MinerState.UNLOAD; s.status = UNLOADING; return 0; }
			// a broken pickaxe: home to restock from the chest (kelp only speeds it up, so running out is no reason to go)
			if (s.items.get(0).isEmpty()) { s.phase = MinerState.UNLOAD; s.status = NO_PICKAXE; return 0; }
			Vec3i goal = cellAt(s, s.index);
			if (!tunnel(s) && world(s, goal).getY() < world.getBottomY()) { s.phase = MinerState.FINISH; s.status = UNLOADING; return 0; }
			if (at.equals(goal)) { s.index++; return 0; }
			Vec3i next = workable(world, s, world(s, goal)) ? step(world, s, at, goal) : null;
			if (next == null) { // something it leaves alone, or walled off by such things: carry on with the rest
				s.index++;
				s.skipped = true;
				return 0;
			}
			advance(t, world, s, world(s, next), ticks);
			return 0;
		}
		if (!at.equals(Vec3i.ZERO)) {
			Vec3i next = step(world, s, at, Vec3i.ZERO);
			if (next == null) { s.phase = MinerState.IDLE; s.status = BLOCKED; return 0; }
			advance(t, world, s, world(s, next), ticks);
			return 0;
		}
		BlockPos home = BlockPos.fromLong(s.home);
		boolean emptied = unload(world, home, s);
		resupplyAround(world, home, s);
		s.heading = s.facing; // home again: face the way it was set down
		hold(t);
		if (s.phase == MinerState.FINISH) {
			s.phase = MinerState.IDLE;
			if (!emptied) s.status = NO_CHEST;
			else if (s.status != NO_PICKAXE) s.status = s.skipped ? SKIPPED : DONE;
			return 0;
		}
		// waits here until the chest gives it a pickaxe
		if (s.items.get(0).isEmpty()) { s.status = NO_PICKAXE; return WAIT_TICKS; }
		if (emptied || s.hasRoom()) {
			s.phase = MinerState.DIG;
			s.status = DIGGING;
			return 0;
		}
		s.status = NO_CHEST;
		return WAIT_TICKS;
	}

	private static boolean passable(ServerWorld world, BlockPos pos) {
		return world.isInBuildLimit(pos) && world.getBlockState(pos).isReplaceable();
	}

	/** Turn toward the block it is about to enter or mine (up and down keep the facing). */
	static void face(TurtleEntity t, MinerState s, BlockPos to) {
		BlockPos d = to.subtract(t.getBlockPos());
		if (d.getX() != 0 || d.getZ() != 0) {
			s.heading = Direction.getFacing(d.getX(), 0, d.getZ()).getHorizontalQuarterTurns();
			hold(t);
		}
	}

	private static void advance(TurtleEntity t, ServerWorld world, MinerState s, BlockPos to, int ticks) {
		face(t, s, to); // during a job it looks where it is going
		if (passable(world, to)) {
			place(t, to, t.getYaw());
			PROGRESS.remove(t);
			return;
		}
		ItemStack pick = s.items.get(0);
		if (pick.isEmpty() || !workable(world, s, to)) { giveUp(s, pick.isEmpty() ? NO_PICKAXE : BLOCKED); return; }
		dig(t, world, s, to, ticks, null, Direction.UP);
	}

	/** The move task, one step: follow the planned route, digging where it must. */
	private static void travel(TurtleEntity t, ServerWorld world, MinerState s, int ticks) {
		BlockPos here = t.getBlockPos(), goal = BlockPos.fromLong(s.target);
		if (here.equals(goal)) {
			PATH.remove(t);
			PROGRESS.remove(t);
			s.phase = s.then;
			s.status = s.then == MinerState.IDLE ? ARRIVED : UNLOADING;
			s.then = MinerState.IDLE;
			return;
		}
		ArrayDeque<BlockPos> path = PATH.get(t);
		BlockPos next = path == null ? null : path.peekFirst();
		if (next == null || next.getManhattanDistance(here) != 1 || !workable(world, s, next)) {
			path = route(world, s, here, goal);
			PATH.put(t, path);
			next = path.peekFirst();
			if (next == null) {
				PATH.remove(t);
				s.phase = MinerState.IDLE;
				s.status = BLOCKED;
				s.then = MinerState.IDLE;
				return;
			}
		}
		s.status = TRAVELING;
		face(t, s, next);
		if (passable(world, next)) {
			place(t, next, t.getYaw());
			PROGRESS.remove(t);
			path.pollFirst();
			return;
		}
		dig(t, world, s, next, ticks, null, Direction.UP);
	}

	/**
	 * A route toward {@code to}: weighted A* over blocks it can enter or dig (digging costs more), within loaded chunks and
	 * a node budget. If the goal is out of reach of the search, the route ends at the closest block found; empty when no
	 * block gets it any closer.
	 */
	private static ArrayDeque<BlockPos> route(ServerWorld world, MinerState s, BlockPos from, BlockPos to) {
		Map<Long, Long> parent = new HashMap<>();
		Map<Long, Integer> cost = new HashMap<>();
		PriorityQueue<long[]> open = new PriorityQueue<>(Comparator.<long[]>comparingLong(e -> e[0]).thenComparingLong(e -> -e[1]));
		long start = from.asLong(), goal = to.asLong();
		cost.put(start, 0);
		open.add(new long[] {2L * from.getManhattanDistance(to), 0, start});
		long best = start;
		int bestH = from.getManhattanDistance(to);
		BlockPos.Mutable n = new BlockPos.Mutable();
		while (!open.isEmpty() && cost.size() < ROUTE_NODES) {
			long[] e = open.poll();
			if (e[1] > cost.getOrDefault(e[2], Integer.MAX_VALUE)) continue;
			if (e[2] == goal) { best = goal; break; }
			BlockPos here = BlockPos.fromLong(e[2]);
			for (Direction d : Direction.values()) {
				n.set(here, d);
				if (!world.getChunkManager().isChunkLoaded(n.getX() >> 4, n.getZ() >> 4) || !workable(world, s, n)) continue;
				int g = (int) e[1] + 1 + (passable(world, n) ? 0 : DIG_COST);
				long key = n.asLong();
				if (g >= cost.getOrDefault(key, Integer.MAX_VALUE)) continue;
				cost.put(key, g);
				parent.put(key, e[2]);
				int h = n.getManhattanDistance(to);
				if (h < bestH) { bestH = h; best = key; }
				open.add(new long[] {g + 2L * h, g, key});
			}
		}
		ArrayDeque<BlockPos> path = new ArrayDeque<>();
		for (long k = best; k != start; k = parent.get(k)) path.addFirst(BlockPos.fromLong(k));
		return path;
	}

	/**
	 * Block breaker duty, one step: the turtle stays put and breaks whatever it may mine in front of it. Drops go into a
	 * container right behind it, else its cargo, else the ground; that container also restocks its pickaxe and kelp. True
	 * while it is working on a block.
	 */
	private static boolean breaker(TurtleEntity t, ServerWorld world, MinerState s, int ticks) {
		hold(t);
		Direction facing = heading(s);
		BlockPos front = t.getBlockPos().offset(facing);
		Inventory behind = HopperBlockEntity.getInventoryAt(world, t.getBlockPos().offset(facing.getOpposite()));
		if (behind != null) {
			if (!s.emptied()) { // a chest put behind it later takes what it collected meanwhile
				for (int i = 1; i < MinerState.SLOTS; i++) {
					if (MinerState.loot(i) && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, behind, s.items.get(i), facing));
				}
			}
			resupply(s, behind, ItemTags.PICKAXES);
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
	 * Work {@code ticks} on the block at {@code to}, which it may mine: {@link #FUELED_RATE} progress a tick while fuel burns
	 * (like a furnace, per tick of work), {@link #UNFUELED_RATE} without. Once it breaks, the drops go into {@code into}
	 * (through its {@code side} face) if given, then the cargo, then the ground, and the pickaxe takes a point of wear (and,
	 * if it has Mending and fuel was burning, gets some back).
	 */
	private static void dig(TurtleEntity t, ServerWorld world, MinerState s, BlockPos to, int ticks, @Nullable Inventory into, Direction side) {
		BlockState block = world.getBlockState(to);
		ItemStack pick = s.items.get(0);
		int need = digTicks(world, pick, block.getHardness(world, to)) * FUELED_RATE;
		int done = PROGRESS.getOrDefault(t, 0), cost = fuelCost(repairing(world, pick));
		boolean fueled = false;
		for (int i = 0; i < ticks && done < need; i++) {
			fueled = take(s, cost);
			done += fueled ? FUELED_RATE : UNFUELED_RATE;
			if (done < need && done / FUELED_RATE % 4 == 0) world.playSound(null, to, block.getSoundGroup().getHitSound(), SoundCategory.BLOCKS, 0.4f, 0.8f);
		}
		if (done < need) {
			PROGRESS.put(t, done);
			return;
		}
		PROGRESS.remove(t);
		boolean mend = fueled && repairing(world, pick);
		for (ItemStack drop : Block.getDroppedStacks(block, world, to, world.getBlockEntity(to), t, pick)) {
			ItemStack rest = into == null ? drop : HopperBlockEntity.transfer(null, into, drop, side);
			rest = stow(s, rest);
			if (!rest.isEmpty()) Block.dropStack(world, t.getBlockPos(), rest);
		}
		world.breakBlock(to, false, t);
		pick.damage(1, world, null, item -> t.playSound(SoundEvents.ENTITY_ITEM_BREAK, 1f, 1f));
		if (mend && !pick.isEmpty()) pick.setDamage(Math.max(0, pick.getDamage() - MEND_REPAIR));
	}

	/**
	 * Ticks of digging an item fuels, like furnace burn time: kelp, dried kelp, and dried kelp blocks (the furnace's 4000,
	 * worth more than the nine pieces in them). A diamond pickaxe digs stone in about 12 ticks.
	 */
	public static int fuelValue(ItemStack stack) {
		if (stack.isOf(Items.KELP)) return 200;
		if (stack.isOf(Items.DRIED_KELP)) return 400;
		if (stack.isOf(Items.DRIED_KELP_BLOCK)) return 4000;
		return 0;
	}

	/** Fuel burned per fueled tick of digging: double while the fuel also mends the pickaxe. */
	public static int fuelCost(boolean repairing) { return repairing ? 2 : 1; }

	/** A worn pickaxe with Mending: the fuel repairs it. */
	public static boolean repairing(ServerWorld world, ItemStack pick) {
		return pick.isDamaged() && EnchantmentHelper.getLevel(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.MENDING), pick) > 0;
	}

	public static boolean hasFuel(MinerState s) { return s.fuel > 0 || fuelValue(s.items.get(MinerState.FUEL_SLOT)) > 0; }

	/** Burn {@code points} of fuel, lighting the next item from the fuel slot if needed. False (nothing burned) when there is not enough. */
	static boolean take(MinerState s, int points) {
		ItemStack slot = s.items.get(MinerState.FUEL_SLOT);
		while (s.fuel < points) {
			int value = fuelValue(slot);
			if (value == 0) return false;
			slot.decrement(1);
			s.fuel += value;
			s.burnMax = s.fuel; // the burn bar starts full again
		}
		s.fuel -= points;
		return true;
	}

	/** Take a tool ({@code tool}: pickaxes or hoes) if it has none, and a stack of fuel if its fuel slot is empty, from a container. */
	public static void resupply(MinerState s, Inventory from, TagKey<Item> tool) {
		boolean took = false;
		for (int i = 0; i < from.size(); i++) {
			ItemStack stack = from.getStack(i);
			if (s.items.get(0).isEmpty() && stack.isIn(tool)) {
				s.items.set(0, from.removeStack(i, 1));
				took = true;
			} else if (s.items.get(MinerState.FUEL_SLOT).isEmpty() && fuelValue(stack) > 0) {
				s.items.set(MinerState.FUEL_SLOT, from.removeStack(i));
				took = true;
			}
		}
		if (took) from.markDirty();
	}

	private static void resupplyAround(ServerWorld world, BlockPos pos, MinerState s) {
		for (Direction d : Direction.values()) {
			if (!s.items.get(0).isEmpty() && !s.items.get(MinerState.FUEL_SLOT).isEmpty()) return;
			Inventory chest = HopperBlockEntity.getInventoryAt(world, pos.offset(d));
			if (chest != null) resupply(s, chest, ItemTags.PICKAXES);
		}
	}

	/** A job that cannot continue still brings its loot home; if even the way home is shut it stops where it is. */
	private static void giveUp(MinerState s, int why) {
		s.phase = s.phase == MinerState.DIG ? MinerState.FINISH : MinerState.IDLE;
		s.status = why;
	}

	/**
	 * Can the turtle get into this block? It only digs with a pickaxe, and never destroys containers or machines,
	 * unbreakable blocks, or anything its pickaxe could not harvest; it goes around those.
	 */
	private static boolean workable(ServerWorld world, MinerState s, BlockPos pos) {
		if (passable(world, pos)) return true;
		BlockState block = world.getBlockState(pos);
		ItemStack pick = s.items.get(0);
		return !pick.isEmpty() && world.isInBuildLimit(pos) && world.getBlockEntity(pos) == null && block.getHardness(world, pos) >= 0
			&& (!block.isToolRequired() || pick.isSuitableFor(block));
	}

	/** The first move of a shortest way from {@code from} to {@code to} inside the job's box (which holds the start block), or null. */
	@Nullable
	private static Vec3i step(ServerWorld world, MinerState s, Vec3i from, Vec3i to) {
		return step(from, to, n -> inside(s, n, from, to) && workable(world, s, world(s, n)));
	}

	/** The first move of a shortest way from {@code from} to {@code to} through cells {@code open} allows (A*), or null. */
	@Nullable
	static Vec3i step(Vec3i from, Vec3i to, Predicate<Vec3i> open) {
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
				if (seen.add(n) && open.test(n)) {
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

	/** Put a stack in the cargo slots; returns what does not fit. */
	static ItemStack stow(MinerState s, ItemStack stack) {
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
				if (MinerState.loot(i) && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, chest, s.items.get(i), d.getOpposite()));
			}
		}
		return s.emptied();
	}

	/** Debug: run its job for {@code ticks} ticks right now (moves still take their rest). */
	public static void fastForward(TurtleEntity t, ServerWorld world, int ticks) {
		MinerState s = state(t);
		for (int i = 0; i < ticks && s.on && s.phase != MinerState.IDLE; i++) {
			if (s.phase == MinerState.BREAK) breaker(t, world, s, 1);
			else work(t, world, s, 1);
		}
	}

	/** Blocks left to the move target, capped for the screen. */
	public static int distanceLeft(TurtleEntity t, MinerState s) {
		return s.phase == MinerState.TRAVEL ? Math.min(9999, t.getBlockPos().getManhattanDistance(BlockPos.fromLong(s.target))) : 0;
	}

	private Miner() {}
}
