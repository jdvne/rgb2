package org.devines.cheloniculture.automation;

import net.fabricmc.fabric.api.object.builder.v1.world.poi.PointOfInterestHelper;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.ExperienceOrbEntity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldView;
import net.minecraft.world.poi.PointOfInterestStorage;
import net.minecraft.world.poi.PointOfInterestType;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.ModItems;
import org.devines.cheloniculture.TurtleHooks;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The player-built tide gate: a standing 4x4 ring of {@link TideFrameBlock}s around a 2x2 opening. The four corners are
 * not part of the ring: anything goes there, and gates this mod builds put {@link #CORNER} in them. Once all eight frame
 * blocks hold a pearl and the opening is filled with water, it turns into {@link TidePortalBlock}s: still water that never
 * flows, with a blue swirl. Releasable turtles nearby swim or walk into it (stepping up onto the bottom row) and are let go
 * for the usual reward.
 */
public final class TidePortal {
	/** How far away turtles notice an open gate. */
	public static final int RANGE = 16;
	public static final Identifier POI_ID = Identifier.of(Cheloniculture.MOD_ID, "tide_gate_portal");
	public static final RegistryKey<PointOfInterestType> POI_KEY = RegistryKey.of(RegistryKeys.POINT_OF_INTEREST_TYPE, POI_ID);

	/** The eight frame positions as (along, up) from the opening's lower-near corner: bottom, top, left, right. */
	private static final int[][] RING = {{0, -1}, {1, -1}, {0, 2}, {1, 2}, {-1, 0}, {-1, 1}, {2, 0}, {2, 1}};
	private static final int[][] INSIDE = {{0, 0}, {1, 0}, {0, 1}, {1, 1}};
	private static final int[][] CORNERS = {{-1, -1}, {2, -1}, {-1, 2}, {2, 2}};
	/** What gates built by this mod (commands, tutorials, ruins) put in the corners: prismarine to go with the frames. */
	public static final net.minecraft.block.BlockState CORNER = net.minecraft.block.Blocks.DARK_PRISMARINE.getDefaultState();

	/** A gate's opening: its lower corner and the horizontal axis it runs along. */
	public record Gate(BlockPos origin, Direction.Axis axis) {
		public BlockPos at(int along, int up) {
			return axis == Direction.Axis.X ? origin.add(along, up, 0) : origin.add(0, up, along);
		}

		public List<BlockPos> frames() {
			List<BlockPos> out = new ArrayList<>();
			for (int[] r : RING) out.add(at(r[0], r[1]));
			return out;
		}

		/** The four corners of the ring, outside it: decoration only. */
		public List<BlockPos> corners() {
			List<BlockPos> out = new ArrayList<>();
			for (int[] r : CORNERS) out.add(at(r[0], r[1]));
			return out;
		}

		public List<BlockPos> inside() {
			List<BlockPos> out = new ArrayList<>();
			for (int[] r : INSIDE) out.add(at(r[0], r[1]));
			return out;
		}

		public Vec3d center() { return Vec3d.ofCenter(at(0, 0)).add(Vec3d.ofCenter(at(1, 1))).multiply(0.5); }
	}

	static void registerPoi(Block portal) {
		PointOfInterestHelper.register(POI_ID, 0, 1, portal);
	}

	public static boolean pearled(BlockState s) { return s.isOf(ModAutomation.TIDE_FRAME) && s.get(TideFrameBlock.PEARLED); }

	/**
	 * The gate that {@code frame} is part of, if its ring is complete. {@code needPearls}: every frame must hold a pearl.
	 * {@code needWater}: the opening must be all water (or already open); otherwise air also counts.
	 */
	@Nullable
	public static Gate find(WorldView world, BlockPos frame, boolean needPearls, boolean needWater) {
		for (Direction.Axis axis : List.of(Direction.Axis.X, Direction.Axis.Z)) {
			for (int[] r : RING) {
				BlockPos o = axis == Direction.Axis.X ? frame.add(-r[0], -r[1], 0) : frame.add(0, -r[1], -r[0]);
				Gate g = new Gate(o, axis);
				if (complete(world, g, needPearls, needWater)) return g;
			}
		}
		return null;
	}

	private static boolean complete(WorldView world, Gate g, boolean needPearls, boolean needWater) {
		for (BlockPos p : g.frames()) {
			BlockState s = world.getBlockState(p);
			if (!s.isOf(ModAutomation.TIDE_FRAME) || needPearls && !s.get(TideFrameBlock.PEARLED)) return false;
		}
		for (BlockPos p : g.inside()) {
			BlockState s = world.getBlockState(p);
			boolean water = s.isOf(net.minecraft.block.Blocks.WATER);
			if (!(water || s.isOf(ModAutomation.TIDE_PORTAL) || !needWater && s.isAir())) return false;
		}
		return true;
	}

	/** Opens the gate this frame belongs to, if all eight pearls are in and the opening is full of water. True if it opened now. */
	public static boolean tryOpen(World world, BlockPos frame) {
		Gate g = find(world, frame, true, true);
		if (g == null) return false;
		boolean any = false;
		BlockState portal = ModAutomation.TIDE_PORTAL.getDefaultState().with(Properties.HORIZONTAL_AXIS, g.axis());
		for (int[] r : INSIDE) {
			BlockPos p = g.at(r[0], r[1]);
			if (world.getBlockState(p).isOf(ModAutomation.TIDE_PORTAL)) continue;
			// no neighbor updates: the half-built opening must not collapse itself, and the water must not start flowing
			world.setBlockState(p, portal.with(TidePortalBlock.QUADRANT, r[0] + 2 * r[1]), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
			any = true;
		}
		// now tell the neighbors: water that spilled out front and back re-checks, finds the gate shut to it, and dries up
		if (any) for (BlockPos p : g.inside()) world.updateNeighbors(p, ModAutomation.TIDE_PORTAL);
		if (any) { // the sockets turn to face out of the gate
			Direction.Axis normal = g.axis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
			for (BlockPos p : g.frames()) world.setBlockState(p, world.getBlockState(p).with(TideFrameBlock.AXIS, normal), Block.NOTIFY_LISTENERS);
		}
		if (any && world instanceof ServerWorld sw) {
			Vec3d c = g.center();
			sw.playSound(null, BlockPos.ofFloored(c), SoundEvents.BLOCK_CONDUIT_ACTIVATE, SoundCategory.BLOCKS, 1f, 1f);
			sw.spawnParticles(net.minecraft.particle.ParticleTypes.NAUTILUS, c.x, c.y, c.z, 60, 0.8, 0.8, 0.8, 0.5);
		}
		return any;
	}

	/** The nearest open gate block within {@link #RANGE}, or null. */
	@Nullable
	public static BlockPos nearest(ServerWorld world, BlockPos from) {
		return world.getPointOfInterestStorage().getNearestPosition(e -> e.matchesKey(POI_KEY), from, RANGE, PointOfInterestStorage.OccupationStatus.ANY)
			.orElse(null);
	}

	/**
	 * A turtle reached the gate at {@code portal}: if it is releasable it goes, paying out like a hand release. The pearl and
	 * XP come back out on the side the turtle came from.
	 */
	public static boolean enter(ServerWorld world, TurtleEntity turtle, BlockPos portal) {
		if (turtle.isRemoved() || !turtle.isAlive() || !TurtleHooks.isReleasable(turtle)) return false;
		Release reward = Release.reward(TurtleHooks.genomeOf(turtle));
		BlockState s = world.getBlockState(portal);
		Direction.Axis axis = s.contains(Properties.HORIZONTAL_AXIS) ? s.get(Properties.HORIZONTAL_AXIS) : Direction.Axis.X;
		Vec3d c = Vec3d.ofCenter(portal);
		// the gate's normal: z for a gate running along x, and the other way round
		double side = axis == Direction.Axis.X ? Math.signum(turtle.getZ() - c.z) : Math.signum(turtle.getX() - c.x);
		if (side == 0) side = 1;
		Vec3d out = axis == Direction.Axis.X ? c.add(0, -0.3, 0.9 * side) : c.add(0.9 * side, -0.3, 0);
		if (reward.pearls() > 0) {
			ItemEntity pearl = new ItemEntity(world, out.x, out.y, out.z, new ItemStack(ModItems.PEARL, reward.pearls()), 0, 0.1, 0);
			pearl.setToDefaultPickupDelay();
			world.spawnEntity(pearl);
		}
		if (reward.xp() > 0) ExperienceOrbEntity.spawn(world, out, reward.xp());
		TurtleHooks.releaseEffects(world, turtle);
		world.playSound(null, portal, SoundEvents.BLOCK_BUBBLE_COLUMN_UPWARDS_INSIDE, SoundCategory.BLOCKS, 1f, 1.2f);
		turtle.discard();
		return true;
	}

	private TidePortal() {}
}
