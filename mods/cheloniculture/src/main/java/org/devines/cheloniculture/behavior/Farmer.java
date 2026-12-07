package org.devines.cheloniculture.behavior;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.HopperBlockEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.inventory.Inventory;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3i;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * The farmer turtle: a mining turtle's cousin that never digs. It shares the miner's state ({@link MinerState}), screen,
 * on/off switch, chest and fuel slot, and runs one {@link FarmerTask}: sitting in one crop block, or snaking through a field.
 * Either way it stands in the crop's own block and harvests it if and only if it is fully grown ({@link Harvest}): crops are
 * broken and replanted from their own seed, berry plants and peppercorn vines are picked. The harvest goes into its cargo and
 * then into the chest behind where it started.
 *
 * <p>It needs no fuel; kelp in the fuel slot burns {@link #STEP_FUEL} per step and halves its step time. A hoe in slot 0 is
 * optional and only tills bare dirt for sowing (a point of wear per block); harvests never use it. Field cells are local (right, forward, up)
 * offsets from the start block, which is the field's near left corner.
 */
public final class Farmer {
	public static final int READY = 0, WATCHING = 1, HARVESTING = 2, UNLOADING = 3, WAITING = 4, NO_CHEST = 5, BLOCKED = 6, NOT_CROP = 7;
	/** Screen button ids beyond the miner's ({@link Miner#FORWARD} to {@link Miner#RIGHT}, {@link Miner#START}, sizes, {@link Miner#TOGGLE}, tabs). */
	public static final int DELAY_DOWN = 15, DELAY_UP = 16;
	public static final int MAX_SIDE = 32, MAX_HEIGHT = 8, MAX_DELAY = 60, DEFAULT_DELAY = 5;
	/** Ticks per step (a move or a harvest) without and with kelp; fuel points one fueled step burns (kelp is 200). */
	public static final int STEP_TICKS = 8, FAST_STEP_TICKS = 4, STEP_FUEL = 4;
	/** How often a stationary farmer looks at its crop, and how often one waiting for chest room looks again. */
	private static final int WATCH_TICKS = 10, WAIT_TICKS = 20;

	/** Ticks left before the next step. */
	private static final Map<TurtleEntity, Integer> REST = new WeakHashMap<>();

	public static boolean isFarmer(TurtleEntity t) { return !t.isBaby() && Roles.of(t) == TurtleTypes.FARMER; }

	public static void tick(TurtleEntity t, ServerWorld world) {
		if (!isFarmer(t)) return;
		MinerState s = Miner.state(t);
		if (s.on && t.isLeashed()) t.detachLeash();
		if (!s.on) {
			Miner.release(t);
			Miner.sync(t, s, false);
			return;
		}
		Miner.hold(t);
		Miner.sync(t, s, s.phase == MinerState.DIG); // its hoe swings while it works the field
		if (s.phase == MinerState.IDLE || REST.merge(t, -1, Integer::sum) > 0) return;
		REST.put(t, work(t, world, s));
	}

	/** Debug and tests: run its job for {@code ticks} game ticks right now, steps taking their usual time. */
	public static void fastForward(TurtleEntity t, ServerWorld world, int ticks) {
		MinerState s = Miner.state(t);
		int rest = 0;
		for (int i = 0; i < ticks && s.on && s.phase != MinerState.IDLE; i++) {
			if (rest > 0) { rest--; continue; }
			rest = Math.max(0, work(t, world, s) - 1);
		}
		REST.put(t, rest);
	}

	public static void press(TurtleEntity t, int button) {
		if (!(t.getWorld() instanceof ServerWorld world) || !isFarmer(t)) return;
		MinerState s = Miner.state(t);
		if (button == Miner.TOGGLE) { toggle(t); return; }
		if (button >= Miner.TASK && button < Miner.TASK + FarmerTask.values().length) {
			if (s.phase != MinerState.IDLE) return; // stop the running task first
			s.task = button - Miner.TASK;
			s.status = READY;
			return;
		}
		if (button == DELAY_DOWN || button == DELAY_UP) { // fine while it runs: a shorter delay cuts the current wait short
			s.delay = Math.clamp(s.delay + (button == DELAY_UP ? 1 : -1) * (s.delay > 10 || s.delay == 10 && button == DELAY_UP ? 5 : 1), 0, MAX_DELAY);
			s.wait = Math.min(s.wait, s.delay * 1200);
			return;
		}
		if (!s.on) return; // everything else needs it switched on
		if (button >= Miner.WIDTH_DOWN && button <= Miner.DEPTH_UP) {
			if (s.phase != MinerState.IDLE) return;
			int which = (button - Miner.WIDTH_DOWN) / 2, step = (button - Miner.WIDTH_DOWN) % 2 == 0 ? -1 : 1;
			if (which == 0) s.fieldWidth = Math.clamp(s.fieldWidth + step, 1, MAX_SIDE);
			else if (which == 1) s.fieldLength = Math.clamp(s.fieldLength + step, 1, MAX_SIDE);
			else s.fieldHeight = Math.clamp(s.fieldHeight + step, 1, MAX_HEIGHT);
			return;
		}
		if (button == Miner.START) {
			if (s.phase == MinerState.IDLE) start(t, world, s);
			else if ((s.phase == MinerState.DIG || s.phase == MinerState.UNLOAD) && inField(s, local(s, t.getBlockPos()))) {
				s.phase = MinerState.FINISH; // home to unload, then stop
				s.then = MinerState.IDLE;
				s.status = UNLOADING;
			} else if (s.phase == MinerState.FINISH && s.then == MinerState.WAIT) {
				s.then = MinerState.IDLE;
			} else {
				stop(t, s);
			}
			return;
		}
		if (s.phase != MinerState.IDLE) return;
		Miner.nudge(t, s, button, p -> passable(world, p), READY, BLOCKED);
	}

	/** On: it settles where it is; a field job carries on if it is still in its field, and stops if it was led out of it. */
	public static void toggle(TurtleEntity t) {
		MinerState s = Miner.state(t);
		s.on = !s.on;
		REST.remove(t);
		if (!s.on) {
			Miner.release(t);
			return;
		}
		Miner.hold(t);
		boolean field = s.phase == MinerState.DIG || s.phase == MinerState.UNLOAD || s.phase == MinerState.FINISH || s.phase == MinerState.WAIT;
		if (field && !inField(s, local(s, t.getBlockPos()))) stop(t, s);
	}

	private static void stop(TurtleEntity t, MinerState s) {
		s.phase = MinerState.IDLE;
		s.then = MinerState.IDLE;
		s.status = READY;
		s.wait = 0;
		REST.remove(t);
	}

	private static void start(TurtleEntity t, ServerWorld world, MinerState s) {
		Miner.hold(t);
		BlockPos here = t.getBlockPos();
		Inventory behind = HopperBlockEntity.getInventoryAt(world, here.offset(Miner.heading(s).getOpposite()));
		if (behind != null) Miner.resupply(s, behind, ItemTags.HOES);
		REST.remove(t);
		if (s.farmerTask() == FarmerTask.STATIONARY) {
			s.phase = MinerState.BREAK;
			s.status = WATCHING;
			return;
		}
		s.home = here.asLong();
		s.facing = s.heading;
		restock(world, s);
		s.index = 0;
		s.skipped = false;
		s.wait = 0;
		s.then = MinerState.WAIT;
		s.phase = MinerState.DIG;
		s.status = HARVESTING;
	}

	/** Cells in one pass. */
	public static int cells(MinerState s) { return s.fieldWidth * s.fieldLength * s.fieldHeight; }

	/** The i-th field cell as (right, forward, up): the quarry's snake through each layer, going up instead of down. */
	public static Vec3i cell(MinerState s, int i) { return Miner.cell(i, s.fieldWidth, s.fieldLength); }

	/** In the field, or the layer just above it (where it climbs over anything in its way). */
	private static boolean inField(MinerState s, Vec3i c) {
		return c.getX() >= 0 && c.getX() < s.fieldWidth && c.getY() >= 0 && c.getY() < s.fieldLength && c.getZ() >= 0 && c.getZ() <= s.fieldHeight;
	}

	private static BlockPos world(MinerState s, Vec3i c) {
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing);
		return BlockPos.fromLong(s.home).offset(facing, c.getY()).offset(facing.rotateYClockwise(), c.getX()).up(c.getZ());
	}

	private static Vec3i local(MinerState s, BlockPos pos) {
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing), right = facing.rotateYClockwise();
		BlockPos d = pos.subtract(BlockPos.fromLong(s.home));
		return new Vec3i(d.getX() * right.getOffsetX() + d.getZ() * right.getOffsetZ(), d.getX() * facing.getOffsetX() + d.getZ() * facing.getOffsetZ(), d.getY());
	}

	/** It can stand in anything without a collision box (crops, vines, air, water), but never in lava. */
	static boolean passable(ServerWorld world, BlockPos pos) {
		if (!world.isInBuildLimit(pos)) return false;
		BlockState state = world.getBlockState(pos);
		return state.getCollisionShape(world, pos).isEmpty() && !state.getFluidState().isIn(FluidTags.LAVA);
	}

	/** One step of its job; returns the ticks until the next. */
	public static int work(TurtleEntity t, ServerWorld world, MinerState s) {
		switch (s.phase) {
			case MinerState.BREAK: return stationary(t, world, s);
			case MinerState.WAIT: {
				if (s.wait > 0) {
					int r = Math.min(s.wait, 20);
					s.wait -= r;
					return r;
				}
				s.index = 0;
				s.skipped = false;
				s.then = MinerState.WAIT;
				s.phase = MinerState.DIG;
				s.status = HARVESTING;
				return 0;
			}
			case MinerState.DIG: {
				if (s.index >= cells(s)) { s.phase = MinerState.FINISH; s.status = UNLOADING; return 0; }
				if (!s.hasRoom()) { s.phase = MinerState.UNLOAD; s.status = UNLOADING; return 0; }
				Vec3i at = local(s, t.getBlockPos()), goal = cell(s, s.index);
				if (at.equals(goal)) {
					s.index++;
					boolean harvested = harvest(t, world, s, t.getBlockPos(), null);
					boolean sown = Harvest.sow(world, t.getBlockPos(), t, s, null); // an empty cell (or one it could not replant) gets a seed
					return harvested || sown ? step(s) : 0;
				}
				Vec3i next = passable(world, world(s, goal)) ? route(world, s, at, goal) : null;
				if (next == null) { s.index++; return 0; } // something solid there, or walled off: on to the next
				return move(t, world, s, next);
			}
			case MinerState.UNLOAD:
			case MinerState.FINISH: {
				Vec3i at = local(s, t.getBlockPos());
				if (!at.equals(Vec3i.ZERO)) {
					Vec3i next = route(world, s, at, Vec3i.ZERO);
					if (next == null) { s.phase = MinerState.IDLE; s.status = BLOCKED; return 0; }
					return move(t, world, s, next);
				}
				boolean emptied = unload(world, s);
				if (s.phase == MinerState.UNLOAD || s.then != MinerState.IDLE) restock(world, s); // seeds for what is left of the pass, or the next
				s.heading = s.facing; // home again: face the way it was set down
				Miner.hold(t);
				if (s.phase == MinerState.FINISH) {
					s.phase = s.then;
					s.status = s.phase == MinerState.IDLE ? READY : emptied ? WAITING : NO_CHEST;
					s.wait = s.phase == MinerState.WAIT ? s.delay * 1200 : 0;
					return 0;
				}
				if (emptied || s.hasRoom()) {
					s.phase = MinerState.DIG;
					s.status = HARVESTING;
					return 0;
				}
				s.status = NO_CHEST;
				return WAIT_TICKS;
			}
			default: return 0;
		}
	}

	/** Sit in one crop block; whenever it is fully grown, harvest it into the chest behind. */
	private static int stationary(TurtleEntity t, ServerWorld world, MinerState s) {
		Miner.hold(t);
		Direction facing = Miner.heading(s);
		BlockPos here = t.getBlockPos();
		Inventory behind = HopperBlockEntity.getInventoryAt(world, here.offset(facing.getOpposite()));
		if (behind != null) {
			for (int i = 1; i < MinerState.SLOTS; i++) { // a chest put behind it later takes what it collected meanwhile
				if (MinerState.loot(i) && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, behind, s.items.get(i), facing));
			}
			Miner.resupply(s, behind, ItemTags.HOES);
		}
		BlockState crop = world.getBlockState(here);
		if (!Harvest.tended(crop) && !Harvest.sow(world, here, t, s, behind)) { s.status = NOT_CROP; return WATCH_TICKS; }
		s.status = WATCHING;
		harvest(t, world, s, here, behind);
		return WATCH_TICKS;
	}

	/** Harvest the block it stands in if fully grown: drops into {@code into} if given, then its cargo, then the ground. */
	private static boolean harvest(TurtleEntity t, ServerWorld world, MinerState s, BlockPos pos, @Nullable Inventory into) {
		Harvest.Result r = Harvest.harvest(world, pos, t, s);
		if (r == Harvest.Result.NONE) return false;
		Direction side = Miner.heading(s);
		for (ItemStack drop : r.drops()) {
			ItemStack rest = into == null ? drop : HopperBlockEntity.transfer(null, into, drop, side);
			rest = Miner.stow(s, rest);
			if (!rest.isEmpty()) Block.dropStack(world, pos, rest);
		}
		if (r.unplanted()) s.skipped = true;
		return true;
	}

	/** Move one block, faster while kelp burns. */
	private static int move(TurtleEntity t, ServerWorld world, MinerState s, Vec3i next) {
		BlockPos to = world(s, next);
		Miner.face(t, s, to);
		Miner.place(t, to, t.getYaw());
		return step(s);
	}

	/** Time one step takes: burns kelp if it has some, to go twice as fast. */
	private static int step(MinerState s) { return Miner.take(s, STEP_FUEL) ? FAST_STEP_TICKS : STEP_TICKS; }

	@Nullable
	private static Vec3i route(ServerWorld world, MinerState s, Vec3i from, Vec3i to) {
		return Miner.step(from, to, n -> inField(s, n) && passable(world, world(s, n)));
	}

	/** Empty its cargo into the container behind its start block. True when nothing is left. */
	private static boolean unload(ServerWorld world, MinerState s) {
		BlockPos home = BlockPos.fromLong(s.home);
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing);
		Inventory chest = HopperBlockEntity.getInventoryAt(world, home.offset(facing.getOpposite()));
		if (chest == null) return s.emptied();
		for (int i = 1; i < MinerState.SLOTS; i++) {
			if (MinerState.loot(i) && !s.items.get(i).isEmpty()) s.items.set(i, HopperBlockEntity.transfer(null, chest, s.items.get(i), facing));
		}
		Miner.resupply(s, chest, ItemTags.HOES);
		return s.emptied();
	}

	/** Kinds of seed it takes along for a field pass, a stack of each, to sow empty cells. */
	public static final int SEED_KINDS = 3;

	/** Take seeds for the next pass from the container behind its start block, if it carries none: up to {@link #SEED_KINDS} kinds. */
	private static void restock(ServerWorld world, MinerState s) {
		for (int i = 1; i < MinerState.SLOTS; i++) if (MinerState.loot(i) && Harvest.plantable(s.items.get(i))) return;
		Direction facing = Direction.fromHorizontalQuarterTurns(s.facing);
		Inventory chest = HopperBlockEntity.getInventoryAt(world, BlockPos.fromLong(s.home).offset(facing.getOpposite()));
		if (chest == null) return;
		java.util.Set<net.minecraft.item.Item> kinds = new java.util.HashSet<>();
		for (int i = 0; i < chest.size() && kinds.size() < SEED_KINDS; i++) {
			ItemStack stack = chest.getStack(i);
			if (!Harvest.plantable(stack) || !kinds.add(stack.getItem())) continue;
			ItemStack rest = Miner.stow(s, chest.removeStack(i));
			if (!rest.isEmpty()) { chest.setStack(i, rest); break; } // no room left
		}
		chest.markDirty();
	}

	/** Seconds until its next field pass, for the screen. */
	public static int secondsLeft(MinerState s) { return s.phase == MinerState.WAIT ? (s.wait + 19) / 20 : 0; }

	private Farmer() {}
}
