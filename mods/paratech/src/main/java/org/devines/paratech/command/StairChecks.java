package org.devines.paratech.command;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.BlockState;
import net.minecraft.block.StairsBlock;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.network.packet.c2s.play.TeleportConfirmC2SPacket;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.mixin.TeleportAccessor;
import org.devines.paratech.world.BuiltPiece;
import org.devines.paratech.world.StairLift;
import org.devines.paratech.world.StaircaseLayout;
import org.devines.paratech.world.Stairwell;

import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;

/** The self test's part about several people in one endless staircase. The rig is an intact staircase. */
final class StairChecks {
	private static final double LAP = Stairwell.LAP;

	static List<Stairwell> wells(Rig r) { return Stairwell.around(r.world, r.at(12, 0, 0).toCenterPos()); }

	static void run(Rig r, BiConsumer<Boolean, String> check) {
		List<Stairwell> wells = wells(r);
		Stairwell well = new Stairwell(r.at(8, 0, -1), Rigs.turn(r));
		check.accept(wells.equals(List.of(well)), "the staircase is found from its loop, the right way round: " + wells + ", not " + well);
		check.accept(Double.isNaN(Stairwell.progress(well.toLocal(r.at(2, 0, 0).toCenterPos()))), "outside the staircase is not on the stairs");
		boolean turns = true;
		for (BlockRotation rotation : BlockRotation.values()) {
			Stairwell w = new Stairwell(new BlockPos(100, 64, -30), rotation);
			Vec3d v = new Vec3d(3.2, -20, 8.7);
			turns &= w.toLocal(w.toWorld(v)).distanceTo(v) < 1e-6 && BlockPos.ofFloored(w.toWorld(v)).equals(new BlockPos(3, -20, 8).rotate(rotation).add(w.origin()));
		}
		check.accept(turns, "positions turn with the staircase");
		path(check);
		copies(check);
		check.accept(sees(Stairwell.spot(2 * LAP + 1).add(0, 1.62, 0), Stairwell.spot(2 * LAP + 8).add(0, 1.62, 0)), "a whole flight is in sight");
		String seen = hidden();
		check.accept(seen == null, "a switch between copies is never in sight, but " + seen);
		lift(r, well, check);
	}

	private static void path(BiConsumer<Boolean, String> check) {
		String bad = null;
		for (double p = 1.05; p < Stairwell.END; p += 0.1) { // the ground floor has no doorway
			Vec3d at = Stairwell.spot(p);
			if (Math.abs(Stairwell.progress(at) - p) > 1e-6 || Math.abs(Stairwell.progress(at.add(0, 1.25, 0)) - p) > 1e-6) bad = "progress at " + p + " is " + Stairwell.progress(at);
			if (solid(at.add(0, 0.9, 0)) || solid(at.add(0, 1.75, 0)) || !floor(at)) bad = "nobody can stand at " + p + ", " + at;
		}
		check.accept(bad == null, "the walk down is on the stairs: " + bad);
	}

	private static void copies(BiConsumer<Boolean, String> check) {
		// two people walk down and round, some way apart: each sees the other where the walk says, before, while and after either is lifted
		String bad = null;
		for (double gap = 0.5; gap <= 8.5; gap += 0.5) for (double p = Stairwell.FROM; p < Stairwell.FROM + 4 * LAP; p += 0.1) {
			Vec3d behind = looped(p), ahead = looped(p + gap), rise = Stairwell.spot(p + gap).subtract(Stairwell.spot(p));
			if (ahead.add(0, Stairwell.shift(behind, ahead), 0).subtract(behind).distanceTo(rise) > 1e-6) bad = "the one ahead by " + gap + " at " + p;
			if (behind.add(0, Stairwell.shift(ahead, behind), 0).subtract(ahead).distanceTo(rise.negate()) > 1e-6) bad = "the one behind by " + gap + " at " + p;
		}
		check.accept(bad == null, "people walking together stay together through the loop, but not " + bad);
		boolean top = true, open = true, both = true;
		for (double a = 0.1; a < Stairwell.LOOP; a += 0.7) for (double b = 0.1; b < Stairwell.LOOP; b += 0.7) {
			Vec3d me = Stairwell.spot(a), them = Stairwell.spot(b);
			int up = Stairwell.shift(me, them);
			if (Math.min(a, b) < Stairwell.FROM && up != 0) top = false;
			if (up != 0 && (solid(them.add(0, up + 0.9, 0)) || !floor(them.add(0, up, 0)))) open = false;
			if (up != -Stairwell.shift(them, me)) both = false;
		}
		check.accept(top, "near the top everyone is drawn where they are");
		check.accept(open, "a copy always stands on the stairs");
		check.accept(both, "two people see each other the same way");
		Vec3d deep = Stairwell.spot(Stairwell.LOOP - 0.5), lifted = Stairwell.spot(Stairwell.LOOP - LAP + 0.5);
		check.accept(Stairwell.shift(deep, lifted) == -StaircaseLayout.PERIOD && Stairwell.shift(deep, lifted.add(10, 0, 0)) == 0 && Stairwell.shift(deep.add(0, 0, 20), lifted) == 0,
			"only people in the stairwell are drawn at a copy");
		Vec3d in = Stairwell.spot(Stairwell.LOOP);
		check.accept(Stairwell.lifted(deep, in.add(0, StaircaseLayout.PERIOD, 0)) && !Stairwell.lifted(deep, in) && !Stairwell.lifted(in.add(0, StaircaseLayout.PERIOD, 0), deep), "a lift is told from a step");
	}

	/** Where somebody ends up who has walked that far down. */
	private static Vec3d looped(double walked) { return Stairwell.spot(walked < Stairwell.LOOP ? walked : walked - LAP * Math.ceil((walked - Stairwell.LOOP + 1e-9) / LAP)); }

	/** Two spots in sight of each other that are half a turn's walk or more apart, or null: there somebody would be seen to jump. */
	static String hidden() {
		double from = 2 * LAP;
		double[] xs = {0.3, 1, 1.7, 1.99, 2.3, 2.7, 3.01, 3.3, 4, 4.7}, body = {0.1, 1, 1.75}, eyes = {1.27, 1.62, 2.87}; // sneaking, standing, jumping
		for (double x : xs) for (double z = 0.3; z < 10; z += 0.7) {
			Vec3d me = stand(x, z, from);
			if (me == null) continue;
			for (double ox : xs) for (double oz = 0.3; oz < 10; oz += 0.7) for (int turn = -1; turn <= 1; turn++) {
				Vec3d them = stand(ox, oz, from + turn * LAP);
				if (them == null || Math.abs(Stairwell.progress(them) - Stairwell.progress(me)) < LAP / 2) continue;
				for (double eye : eyes) if (!solid(me.add(0, eye, 0))) for (double h : body) for (double side : new double[]{-0.3, 0.3})
					if (sees(me.add(0, eye, 0), them.add(side, h, 0))) return me + " and " + them;
			}
		}
		return null;
	}

	/** Feet on the stairs over that spot, in the turn that starts there. */
	private static Vec3d stand(double x, double z, double turn) {
		if (x >= 2 && x < 3 && z >= 2 && z < 8) return null;
		double depth = x < 2.5 ? MathHelper.clamp(Math.floor((z - 2) * 2) / 2, 0, 6) : 6 + MathHelper.clamp(Math.floor((8 - z) * 2) / 2, 0, 6);
		return new Vec3d(x, 1 - depth - turn / LAP * StaircaseLayout.PERIOD, z);
	}

	private static boolean sees(Vec3d eye, Vec3d to) {
		int steps = (int) (eye.distanceTo(to) / 0.1) + 1;
		for (int i = 0; i <= steps; i++) if (blocks(eye.lerp(to, i / (double) steps))) return false;
		return true;
	}

	/** As {@link #solid}, with the two halves of a stair. */
	private static boolean blocks(Vec3d p) {
		BlockState s = at(p);
		if (s == null || !(s.getBlock() instanceof StairsBlock)) return solid(p);
		return MathHelper.fractionalPart(p.y) < 0.5 || (MathHelper.fractionalPart(p.z) < 0.5) == (s.get(StairsBlock.FACING) == Direction.NORTH);
	}

	private static BlockState at(Vec3d p) { return StaircaseLayout.at(MathHelper.floor(p.x), MathHelper.floor(p.z), -MathHelper.floor(p.y)); }
	private static boolean solid(Vec3d p) { BlockState s = at(p); return s != null && s.isOpaqueFullCube(); }
	/** Something to stand on right under the feet. */
	private static boolean floor(Vec3d feet) { BlockState s = at(feet.add(0, -0.1, 0)); return s != null && !s.isAir() && !s.isOf(ModBlocks.SPATIAL_LOOP); }

	/** The loop lifts a player whatever stands up there. A boat is more in the way than another player ever is. */
	private static void lift(Rig r, Stairwell well, BiConsumer<Boolean, String> check) {
		Vec3d in = well.toWorld(Stairwell.spot(Stairwell.LOOP + 0.3)), up = in.add(0, StaircaseLayout.PERIOD, 0);
		Entity boat = EntityType.OAK_BOAT.create(r.world, SpawnReason.COMMAND);
		boat.refreshPositionAndAngles(up.x, up.y, up.z, 0, 0);
		r.world.spawnEntity(boat);
		check.accept(!r.world.getOtherEntities(null, boat.getBoundingBox(), e -> e == boat).isEmpty(), "a boat stands where the loop lifts to");
		FakePlayer player = FakePlayer.get(r.world, new GameProfile(UUID.nameUUIDFromBytes("stairs".getBytes()), "Stairs"));
		TeleportAccessor teleport = (TeleportAccessor) player.networkHandler;
		if (teleport.paratech$pendingTeleport() != null) confirm(player); // left from an earlier run
		player.setLoaded(true);
		int id = teleport.paratech$teleportId();
		step(r, player, in);
		StairLift.lifted(player);
		check.accept(player.getPos().distanceTo(up) < 1e-6 && teleport.paratech$teleportId() == id, "the loop lifts a player one turn, whoever stands there, and without a teleport: from " + in + " to " + player.getPos());
		boat.discard();
		StairLift.lifted(player);
		check.accept(player.getPos().distanceTo(up) < 1e-6 && teleport.paratech$pendingTeleport() != null, "saying so again gets nobody higher: they are told where they are, " + player.getPos());
		StairLift.lifted(player);
		check.accept(player.getPos().distanceTo(up) < 1e-6 && teleport.paratech$teleportId() == id + 1, "nor while that is unconfirmed");
		confirm(player);

		// a game that says nothing, some ticks away: until it confirms, the server has the player back in the loop every tick
		id = teleport.paratech$teleportId();
		for (int i = 0; i < StairLift.GRACE - 1; i++) { step(r, player, in); StairLift.tick(); }
		check.accept(teleport.paratech$teleportId() == id && player.getPos().equals(in), "the server gives a player's own game a moment");
		step(r, player, in);
		StairLift.tick();
		check.accept(teleport.paratech$teleportId() == id + 1 && player.getPos().distanceTo(up) < 1e-6, "then it lifts them itself: " + player.getPos());
		for (int i = 0; i < 3 * StairLift.GRACE; i++) { step(r, player, in); StairLift.tick(); }
		check.accept(teleport.paratech$teleportId() == id + 1 && player.getPos().equals(in), "a player whose client hasn't confirmed the lift isn't lifted again: " + (teleport.paratech$teleportId() - id) + " in all");
		confirm(player);
		check.accept(teleport.paratech$pendingTeleport() == null && player.getPos().distanceTo(up) < 1e-6, "once the client confirms, they are one turn up: " + player.getPos());
		Vec3d past = feet(player, well.toWorld(Stairwell.spot(Stairwell.LOOP + 5)));
		step(r, player, in);
		player.refreshPositionAndAngles(past.x, past.y, past.z, 0, 0);
		for (int i = 0; i < StairLift.GRACE; i++) StairLift.tick();
		check.accept(player.getPos().distanceTo(past.add(0, StaircaseLayout.PERIOD, 0)) < 1e-6, "nobody gets through to the bottom by keeping quiet: " + player.getPos());
		confirm(player);

		// broken, it lifts nobody
		BlockPos wall = well.origin();
		for (BlockPos p : StaircaseLayout.LOOP) r.world.setBlockState(BuiltPiece.place(p, wall, well.rotation()), net.minecraft.block.Blocks.AIR.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		step(r, player, in);
		StairLift.lifted(player);
		check.accept(player.getPos().equals(in), "without the loop a game's word lifts nobody: " + player.getPos());
		confirm(player);
		for (BlockPos p : StaircaseLayout.LOOP) r.world.setBlockState(BuiltPiece.place(p, wall, well.rotation()), ModBlocks.SPATIAL_LOOP.getDefaultState(), net.minecraft.block.Block.NOTIFY_LISTENERS | net.minecraft.block.Block.FORCE_STATE);
		for (int away : new int[]{0, 1, 4, 20}) walk(r, well, player, away, check);
		check.accept(StairWalker.greeting(player).stream().map(p -> (Object) p.getPacketType()).distinct().count() == 3, "the stand-in for a second player can be sent");
	}

	/** Where somebody there really has their feet: on the highest step any part of them is over. */
	private static Vec3d feet(FakePlayer player, Vec3d spot) {
		for (int i = 0; i < 4 && !player.getWorld().isBlockSpaceEmpty(player, player.getDimensions(player.getPose()).getBoxAt(spot)); i++) spot = spot.add(0, 0.5, 0);
		return spot;
	}

	/** Three times through the loop with a game so many ticks away: it lifts itself as {@code client/OwnLift} does, and the server goes along without a single teleport. */
	private static void walk(Rig r, Stairwell well, FakePlayer player, int away, BiConsumer<Boolean, String> check) {
		TeleportAccessor teleport = (TeleportAccessor) player.networkHandler;
		player.changeGameMode(net.minecraft.world.GameMode.SURVIVAL);
		Vec3d start = feet(player, well.toWorld(Stairwell.spot(Stairwell.LOOP - 4)));
		player.refreshPositionAndAngles(start.x, start.y, start.z, 0, 0);
		player.networkHandler.syncWithPlayerPosition();
		int id = teleport.paratech$teleportId(), lifts = 0, taken = 0, ticks = 0;
		// the player as their own game has them, and what that has said but the server hasn't heard yet
		FakePlayer own = FakePlayer.get(r.world, new GameProfile(UUID.nameUUIDFromBytes("own".getBytes()), "Own"));
		var onTheWay = new java.util.ArrayDeque<java.util.Map.Entry<Integer, Runnable>>();
		double at = Stairwell.LOOP - 4;
		String bad = null;
		for (; lifts < 3 || !onTheWay.isEmpty(); ticks++) {
			if (lifts < 3) {
				Vec3d to = feet(own, well.toWorld(Stairwell.spot(at += 0.25)));
				own.refreshPositionAndAngles(to.x, to.y, to.z, 0, 0);
				onTheWay.add(java.util.Map.entry(ticks + away, () -> {
					player.setWatchedSection(ChunkSectionPos.from(BlockPos.ofFloored(to))); // nobody sends a fake player chunks
					player.networkHandler.onPlayerMove(new PlayerMoveC2SPacket.PositionAndOnGround(to.x, to.y, to.z, true, false));
				}));
				if (StairLift.lifts(own, 0)) {
					at -= LAP;
					lifts++;
					onTheWay.add(java.util.Map.entry(ticks + away, () -> StairLift.lifted(player)));
				}
			}
			while (!onTheWay.isEmpty() && onTheWay.peek().getKey() <= ticks) onTheWay.poll().getValue().run();
			player.networkHandler.syncWithPlayerPosition();
			touch(r, player);
			StairLift.tick();
			taken = Math.max(taken, teleport.paratech$teleportId() - id);
			if (ticks > 2_000) { bad = "it never ends"; break; }
		}
		Vec3d end = feet(own, well.toWorld(Stairwell.spot(at)));
		check.accept(bad == null && taken == 0 && player.getPos().distanceTo(end) < 1e-6, "three times round with a game " + away + " ticks away nobody is teleported, and both agree where the player is: " + taken + " teleports, " + player.getPos() + " and " + end);
		if (teleport.paratech$pendingTeleport() != null) confirm(player);
	}

	/** Put a player there and let the loop's blocks around them act, as a tick does. */
	private static void step(Rig r, FakePlayer player, Vec3d in) {
		player.refreshPositionAndAngles(in.x, in.y, in.z, 0, 0);
		touch(r, player);
	}

	private static void touch(Rig r, FakePlayer player) {
		Vec3d in = player.getPos();
		for (BlockPos p : BlockPos.iterate(BlockPos.ofFloored(in.add(-1, 0, -1)), BlockPos.ofFloored(in.add(1, 2, 1)))) {
			BlockState s = r.world.getBlockState(p);
			if (s.isOf(ModBlocks.SPATIAL_LOOP)) s.onEntityCollision(r.world, p.toImmutable(), player);
		}
	}

	/** What a client answers to its latest teleport. */
	private static void confirm(FakePlayer player) {
		player.networkHandler.onTeleportConfirm(new TeleportConfirmC2SPacket(((TeleportAccessor) player.networkHandler).paratech$teleportId()));
	}

	private StairChecks() {}
}
