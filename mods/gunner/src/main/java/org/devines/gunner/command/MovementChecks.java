package org.devines.gunner.command;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.move.Lean;
import org.devines.gunner.move.Motion;
import org.devines.gunner.move.Moves;
import org.devines.gunner.move.Posture;
import org.devines.gunner.shoot.Shooting;
import org.devines.gunner.shoot.Trigger;

import java.util.UUID;
import java.util.function.BiConsumer;

/** The self-test's part for crawling, sliding, dashing and leaning. East is ahead, so south is to the right. */
final class MovementChecks {
	private static final int LENGTH = 24, HALF = 6;
	private static final int LEFT = 1, RIGHT = 2, JUMP = 4, SNEAK = 8, CRAWL = 16, SPRINT = 32, AIM = 64;

	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	MovementChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	/** A player whose own game is this server: it moves itself by {@link Motion}, as a client does. */
	private static final class Walker extends PlayerEntity {
		final Motion motion = new Motion();
		private int was;

		Walker(ServerWorld world, Vec3d at) {
			super(world, BlockPos.ofFloored(at), -90, new GameProfile(UUID.randomUUID(), "walker"));
			refreshPositionAndAngles(at.x, at.y, at.z, -90, 0);
			setOnGround(true);
		}

		@Override public boolean isMainPlayer() { return true; }
		@Override public boolean isSpectator() { return false; }
		@Override public boolean isCreative() { return false; }

		/** So many ticks with these keys down and going forward this hard (1 is the key). */
		Walker go(int ticks, int keys, float forward) {
			for (int i = 0; i < ticks; i++) {
				boolean sneak = (keys & SNEAK) != 0, pressed = (keys & SPRINT) != 0 && (was & SPRINT) == 0;
				setSneaking(sneak);
				motion.step(this, new Motion.Keys((keys & LEFT) != 0, (keys & RIGHT) != 0, (keys & JUMP) != 0, sneak, pressed, (keys & CRAWL) != 0 && (was & CRAWL) == 0, (keys & CRAWL) != 0, false, (keys & AIM) != 0, true));
				was = keys;
				boolean slow = sneak || isCrawling();
				setSprinting((keys & SPRINT) != 0 && forward > 0 && !slow && Moves.posture(this) == null);
				float by = slow ? (float) getAttributeValue(EntityAttributes.SNEAKING_SPEED) : 1;
				forwardSpeed = motion.noForward ? 0 : forward * by;
				sidewaysSpeed = motion.noSideways ? 0 : ((keys & LEFT) != 0 ? by : 0) - ((keys & RIGHT) != 0 ? by : 0);
				setJumping((keys & JUMP) != 0 && !motion.noJump);
				age++;
				tick();
				Moves.tick(this);
			}
			return this;
		}
	}

	void run() {
		try {
			rules();
			floor();
			slides();
			crawls();
			dashes();
			leans();
			hits();
			server();
		} finally {
			for (BlockPos p : BlockPos.iterate(here.add(-3, -2, -HALF), here.add(LENGTH, 3, HALF))) set(p, Blocks.AIR);
		}
	}

	private void set(BlockPos pos, Block block) { if (!world.getBlockState(pos).isOf(block)) world.setBlockState(pos, block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE); }

	private void set(int ahead, int side, int up, Block block) { set(here.add(ahead, up, side), block); }

	private void floor() {
		for (int f = -3; f <= LENGTH; f++) for (int s = -HALF; s <= HALF; s++) {
			set(f, s, -1, Blocks.STONE);
			for (int y = 0; y <= 3; y++) set(f, s, y, Blocks.AIR);
		}
	}

	private Walker walker() { return new Walker(world, new Vec3d(here.getX() + 0.5, here.getY(), here.getZ() + 0.5)).go(3, 0, 0); }

	private double ahead(Entity e) { return e.getX() - here.getX() - 0.5; }

	private double side(Entity e) { return e.getZ() - here.getZ() - 0.5; }

	private static String f(double d) { return String.format("%.2f", d); }

	private void rules() {
		var taps = new Motion.DoubleTap();
		check.accept(!taps.press(1, 10) && !taps.press(0, 12) && taps.press(1, 10 + Tuning.DASH_TAP), "two taps within " + Tuning.DASH_TAP + " ticks are a double tap");
		check.accept(!taps.press(1, 11 + Tuning.DASH_TAP) && !taps.press(1, 30) && !taps.press(-1, 32) && !taps.press(1, 34), "a third, slow ones, and left and right in turn are not");
		double slide = 0, dash = 0;
		boolean slows = true;
		for (int i = 0; i < Tuning.SLIDE_TICKS; i++) { slide += Motion.slideSpeed(i); slows &= i == 0 || Motion.slideSpeed(i) < Motion.slideSpeed(i - 1); }
		for (int i = 0; i < Tuning.DASH_TICKS; i++) dash += Motion.dashSpeed(i);
		check.accept(slows && slide > 4.5 && slide <= Tuning.SPRINT * Tuning.SLIDE_TICKS + 0.01, "a slide slows down, and gets no further than a sprint would have, got " + f(slide));
		check.accept(Math.abs(dash - 3) < 0.01, "a dash goes 3 blocks, got " + f(dash));
	}

	private void slides() {
		Walker w = walker().go(14, SPRINT, 1);
		double from = ahead(w);
		w.go(1, SPRINT | SNEAK, 1);
		check.accept(Moves.posture(w) == Posture.SLIDING && w.getHeight() < 0.7, "crouching at a sprint slides, 0.6 high, got " + Moves.posture(w) + ", " + w.getHeight());
		w.go(Tuning.SLIDE_TICKS, SPRINT | SNEAK, 1);
		double slid = ahead(w) - from;
		check.accept(Moves.posture(w) == null && w.getPose() == EntityPose.CROUCHING && slid > 4.4 && slid < 5.6, "for some 5 blocks, then crouches while the key is held, got " + f(slid) + ", " + w.getPose());
		w.go(1, SPRINT, 1).go(1, SPRINT | SNEAK, 1);
		check.accept(Moves.posture(w) == null, "and not again without a run up");
		w.discard();

		w = walker().go(14, SPRINT, 1).go(1, SPRINT | SNEAK, 1).go(Tuning.SLIDE_TICKS + 2, 0, 0);
		check.accept(w.getPose() == EntityPose.STANDING, "a tap is enough, and then the player stands");
		w.discard();

		w = walker().go(14, 0, 1).go(2, SNEAK, 1);
		check.accept(Moves.posture(w) == null, "crouching at a walk doesn't slide");
		w.discard();

		int edge = 8; // where the floor ends
		for (int f = edge; f <= LENGTH; f++) for (int s = -HALF; s <= HALF; s++) set(f, s, -1, Blocks.AIR);
		w = walker().go(14, SPRINT, 1).go(1, SPRINT | SNEAK, 1).go(30, 0, 1 - 1);
		check.accept(w.getY() == here.getY() && ahead(w) > edge - 1.5 && ahead(w) < edge + 0.3, "a slide stops at a ledge, with the key let go too, got " + f(ahead(w)) + " of " + (edge - 0.5) + ", " + f(w.getY() - here.getY()) + " up");
		w.discard();
		w = walker().go(1, CRAWL, 1).go(200, 0, 1);
		check.accept(w.getY() == here.getY() && ahead(w) > edge - 1 && Moves.posture(w) == Posture.CRAWLING, "and so does crawling, got " + f(ahead(w)));
		w.discard();
		floor();

		for (int s = -1; s <= 1; s++) set(6, s, 0, Blocks.STONE);
		w = walker().go(14, SPRINT, 1).go(1, SPRINT | SNEAK, 1).go(8, SNEAK, 0);
		check.accept(Moves.posture(w) == null && ahead(w) < 5.3, "and at a wall, got " + f(ahead(w)));
		w.discard();
		floor();

		w = walker().go(14, SPRINT, 1).go(4, SPRINT | SNEAK, 1).go(1, JUMP, 0);
		check.accept(Moves.posture(w) == null && w.getVelocity().y > 0.2 && w.getVelocity().horizontalLength() <= Tuning.SPRINT + 0.21, "a jump ends a slide, no faster than a sprinting jump, got " + w.getVelocity());
		w.discard();
	}

	private void crawls() {
		Walker w = walker().go(2, CRAWL, 0);
		check.accept(w.isCrawling() && w.getHeight() < 0.7 && Moves.isProne(w), "the key lies down in the open, and held it does no more");
		double from = ahead(w);
		w.go(40, 0, 1);
		double speed = (ahead(w) - from) / 2;
		check.accept(speed > 1 && speed < 1.5, "crawling is as slow as vanilla's, got " + f(speed) + " blocks a second");
		check.accept(Trigger.steadied(w, 1) == Tuning.PRONE_SPREAD && Trigger.steadied(player, 1) == 1, "a gun is steadier lying down");
		w.go(1, CRAWL, 0).go(1, 0, 0);
		check.accept(w.getPose() == EntityPose.STANDING, "the key again stands up");
		w.go(1, CRAWL, 0).go(1, 0, 0).go(3, JUMP, 0);
		check.accept(w.getPose() == EntityPose.STANDING && w.getY() == here.getY(), "a jump only stands up, until it is let go");
		w.go(1, 0, 0).go(1, JUMP, 0);
		check.accept(w.getY() > here.getY(), "and then jumps again");
		w.discard();
		w = walker().go(1, CRAWL, 0).go(1, 0, 0).go(1, SPRINT, 1);
		check.accept(Moves.posture(w) == null, "a sprint stands up");
		w.discard();

		w = walker().go(1, CRAWL, 0);
		set(0, 0, 1, Blocks.STONE);
		w.go(1, SPRINT, 0);
		check.accept(Moves.posture(w) == Posture.CRAWLING, "but not with no room above");
		w.go(1, CRAWL, 0).go(1, 0, 0);
		check.accept(w.isCrawling(), "nor does the key, for now");
		w.go(40, 0, 1);
		check.accept(w.getPose() == EntityPose.STANDING, "once out from under it, the player stands");
		w.discard();
		floor();
	}

	private void dashes() {
		for (int key : new int[]{LEFT, RIGHT}) {
			Walker w = walker().go(1, key, 0).go(2, 0, 0);
			double from = side(w);
			w.go(1, key, 0).go(Tuning.DASH_TICKS + 4, 0, 0);
			double gone = (side(w) - from) * (key == LEFT ? -1 : 1);
			check.accept(gone > 2.7 && gone < 3.4, "a double tap dashes 3 blocks to that side, got " + f(gone));
			from = side(w);
			int back = key == LEFT ? RIGHT : LEFT;
			w.go(1, back, 0).go(1, 0, 0).go(1, back, 0).go(8, 0, 0);
			check.accept(Math.abs(side(w) - from) < 1, "and not again at once, got " + f(Math.abs(side(w) - from)));
			w.discard();
		}
		for (int with : new int[]{SNEAK, SNEAK | AIM}) {
			Walker w = walker().go(3, with, 0).go(1, with | RIGHT, 0).go(1, with, 0).go(1, with | RIGHT, 0).go(6, with, 0);
			check.accept(side(w) < 0.5, "no dash while crouching or leaning, got " + f(side(w)));
			w.discard();
		}
		set(0, 2, 0, Blocks.STONE);
		Walker w = walker().go(1, RIGHT, 0).go(1, 0, 0).go(1, RIGHT, 0).go(8, 0, 0);
		check.accept(side(w) < 1.3 && !w.motion.isDashing(), "a wall stops a dash, got " + f(side(w)));
		w.discard();
		floor();
	}

	private void leans() {
		Walker w = walker().go(3, SNEAK | AIM, 0);
		double was = side(w);
		w.go(6, SNEAK | AIM | RIGHT, 0);
		Vec3d out = Lean.offset(w);
		check.accept(Math.abs(out.z - Tuning.LEAN) < 0.01 && Math.abs(out.x) < 0.01 && side(w) == was, "aiming and crouching, right leans " + Tuning.LEAN + " to the right, and doesn't step, got " + out);
		w.go(8, SNEAK | AIM | LEFT, 0);
		check.accept(Math.abs(Lean.offset(w).z + Tuning.LEAN) < 0.01, "and left to the left");
		double from = ahead(w);
		w.go(10, SNEAK | AIM | LEFT, 1);
		check.accept(ahead(w) - from > 0.3 && Lean.offset(w).z < -0.5, "forward still walks");
		w.go(6, SNEAK | AIM | LEFT | RIGHT, 0);
		check.accept(Lean.offset(w) == Vec3d.ZERO, "both keys are neither");
		w.go(6, SNEAK | AIM | RIGHT, 0).go(6, AIM | RIGHT, 0);
		check.accept(Lean.offset(w) == Vec3d.ZERO, "standing up straightens");
		w.go(3, SNEAK, 0).go(6, SNEAK | RIGHT, 0);
		check.accept(Lean.offset(w) == Vec3d.ZERO, "nobody leans who doesn't aim");
		w.discard();

		set(0, 1, 1, Blocks.GLASS);
		w = walker().go(3, SNEAK | AIM, 0).go(6, SNEAK | AIM | RIGHT, 0);
		double room = Lean.offset(w).z, left = 0.5 - side(w) - Tuning.LEAN_HEAD / 2;
		check.accept(room <= left + 1e-6 && room > left - 0.06, "a block stops a lean with the head this side of it, got " + f(room) + " of " + f(left));
		w.discard();
		floor();
	}

	/** Behind a wall whose end is just to the right: what can hit whoever leans out from it. */
	private void hits() {
		for (int s = -3; s <= 0; s++) for (int y = 0; y < 3; y++) set(2, s, y, Blocks.STONE);
		Walker w = walker().go(3, SNEAK | AIM, 0);
		world.spawnEntity(w);
		var shooter = Rigs.target(world, here.add(10, 0, 1), net.minecraft.util.math.Direction.WEST, 100);
		var arrow = EntityType.ARROW.create(world, net.minecraft.entity.SpawnReason.COMMAND);
		var gun = GunItem.loaded(Gun.HUNTING_RIFLE);
		Vec3d eye = shooter.getEyePos();
		try {
			for (boolean leans : new boolean[]{false, true}) {
				w.go(6, SNEAK | AIM | (leans ? RIGHT : 0), 0);
				Vec3d to = new Vec3d(w.getX(), w.getY() + 1, w.getZ() + Tuning.LEAN + 0.05), way = to.subtract(eye);
				boolean shot = Shooting.fire(shooter, gun, Hand.MAIN_HAND, way, 0, Shooting.UNSCOPED).ends().getFirst().at().distanceTo(to) < 1;
				w.setHealth(20);
				Vec3d past = eye.add(way.multiply(1.5));
				Box around = new Box(eye, past).expand(1);
				boolean arrowHits = ProjectileUtil.getEntityCollision(world, arrow, eye, past, around, e -> e == w, 0.05f) != null, blow = ProjectileUtil.raycast(shooter, eye, past, around, e -> e == w, 1000) != null;
				check.accept(shot == leans && arrowHits == leans && blow == leans, "round a corner " + (leans ? "somebody who leans is" : "nobody is") + " hit by a bullet, an arrow and a blow, got " + shot + ", " + arrowHits + ", " + blow);
			}
			Vec3d middle = new Vec3d(w.getX(), w.getY() + 0.7, w.getZ()), behind = middle.add(-4, 0, 0);
			check.accept(ProjectileUtil.getEntityCollision(world, arrow, behind, middle, new Box(behind, middle).expand(1), e -> e == w, 0) != null, "and where they stand as before, so that leaning dodges nothing");
			check.accept(w.getBoundingBox().getLengthZ() < 0.61, "the box that collides stays as it was");
		} finally {
			w.discard();
			shooter.discard();
			arrow.discard();
		}

		// the other way: the same wall, and a target that only a leaned eye sees
		var husk = Rigs.target(world, here.add(10, 0, 1), net.minecraft.util.math.Direction.WEST, 100);
		try {
			player.setStackInHand(Hand.MAIN_HAND, GunItem.loaded(Gun.ASSAULT_RIFLE));
			Trigger.scope(player, true);
			player.setSneaking(true);
			player.setPose(EntityPose.CROUCHING);
			for (boolean leans : new boolean[]{false, true}) {
				player.setPlayerInput(new PlayerInput(false, false, false, leans, false, true, false));
				for (int i = 0; i < 6; i++) Moves.serverTick(player);
				Vec3d way = husk.getBoundingBox().getCenter().subtract(Lean.eye(player));
				player.setYaw((float) Math.toDegrees(Math.atan2(-way.x, way.z)));
				var shot = Shooting.fire(player, player.getMainHandStack(), Hand.MAIN_HAND, husk.getBoundingBox().getCenter().subtract(Lean.eye(player)), 0, Shooting.UNSCOPED);
				check.accept(shot.struck().isEmpty() != leans, "a shot from behind a corner " + (leans ? "goes round it, leaning" : "hits the wall, upright") + ", got " + shot.ends() + " from " + Lean.eye(player));
			}
			check.accept(player.getAttachedOrElse(ModData.LEAN, 0) == 1, "the server works out the lean from the keys it knows of");
			Trigger.scope(player, false);
			for (int i = 0; i < 6; i++) Moves.serverTick(player);
			check.accept(Lean.offset(player) == Vec3d.ZERO, "and ends it when the gun is lowered");
		} finally {
			husk.discard();
			player.setSneaking(false);
			player.setPose(EntityPose.STANDING);
			player.setPlayerInput(PlayerInput.DEFAULT);
			for (int i = 0; i < 6; i++) Moves.serverTick(player);
		}
		floor();
	}

	/** What a client asks for that can't be. */
	private void server() {
		for (int i = 0; i < 30; i++) Moves.serverTick(player);
		Moves.request(player, Posture.SLIDING);
		check.accept(Moves.posture(player) == null, "no slide without a sprint");
		player.setSprinting(true);
		Moves.request(player, Posture.SLIDING);
		player.setSprinting(false);
		check.accept(Moves.posture(player) == Posture.SLIDING, "one after a sprint");
		for (int i = 0; i < Tuning.SLIDE_TICKS + 21; i++) Moves.serverTick(player);
		check.accept(Moves.posture(player) == null, "which the server ends if the client doesn't");
		Moves.request(player, Posture.CRAWLING);
		boolean crawls = Moves.posture(player) == Posture.CRAWLING;
		player.getAbilities().flying = true;
		Moves.serverTick(player);
		check.accept(crawls && Moves.posture(player) == null, "crawling is allowed, and flying ends it");
		Moves.request(player, Posture.CRAWLING);
		check.accept(Moves.posture(player) == null, "nobody crawls in flight");
		player.getAbilities().flying = false;
	}
}
