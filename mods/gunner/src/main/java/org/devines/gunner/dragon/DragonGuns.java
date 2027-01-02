package org.devines.gunner.dragon;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonFight;
import net.minecraft.entity.boss.dragon.phase.PhaseType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.Unit;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModData;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.shoot.Shooting;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.Collection;
import java.util.Comparator;
import java.util.UUID;

/**
 * The Ender Dragon's two miniguns. It has none until a player in its fight takes a gun in hand, and then keeps them until it dies ({@link ModData#DRAGON_GUNS}, saved with it); the next
 * dragon starts without. They fire in bursts while it flies, not while it charges, lands, perches or dies. Each dragon has one of these on either side: the server's aims and fires, a client's
 * turns the same way, toward the target it is told ({@link ModData#DRAGON_AIM}).
 */
public final class DragonGuns {
	/** An Ender Dragon ({@code mixin/DragonGunsMixin}). */
	public interface Bearer { DragonGuns gunner$guns(); }

	/** Whom it aims at, an entity's id or -1, and whether the barrels spin. */
	public record Aim(int target, boolean spins) { public static final Aim NONE = new Aim(-1, false); }

	/** On its back, in pixels of its model (x to a side, y down, z backward): how far out a gun stands and how far back, how high it turns, where its barrels end, and how large it is. */
	public static final float SIDE = 8, ALONG = -9, HIGH = 8, LONG = 26, SCALE = 1.3f;

	/** One of the two: 1 on the model's +x, -1 on the other. Radians, as its model turns. */
	public static final class Turret {
		public final int side;
		public float yaw, pitch, lastYaw, lastPitch;

		Turret(int side) { this.side = side; }

		/** What it turns about, in the back's own space. */
		Vector3f pivot() { return new Vector3f(side * SIDE / 16, (1 - HIGH * SCALE) / 16, ALONG / 16); }

		/** Where its barrels end. */
		public Vector3f end() { return pivot().add(way().mul(LONG * SCALE / 16)); }

		Vector3f way() { return new Vector3f(-MathHelper.sin(yaw) * MathHelper.cos(pitch), MathHelper.sin(pitch), -MathHelper.cos(yaw) * MathHelper.cos(pitch)); }

		/** Toward a point of the back's own space. @return how far off it then still points, in radians */
		double turn(@Nullable Vector3f to) {
			lastYaw = yaw;
			lastPitch = pitch;
			float wantYaw = 0, wantPitch = 0;
			if (to != null) {
				Vector3f way = to.sub(pivot(), new Vector3f());
				wantYaw = (float) MathHelper.atan2(-way.x, -way.z);
				wantPitch = (float) MathHelper.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z));
			}
			float most = radians(Tuning.DRAGON_TURN);
			yaw += MathHelper.clamp(MathHelper.clamp(wantYaw, side > 0 ? -radians(Tuning.DRAGON_OUT) : -radians(Tuning.DRAGON_IN), side > 0 ? radians(Tuning.DRAGON_IN) : radians(Tuning.DRAGON_OUT)) - yaw, -most, most);
			pitch += MathHelper.clamp(MathHelper.clamp(wantPitch, -radians(Tuning.DRAGON_UP), radians(Tuning.DRAGON_DOWN)) - pitch, -most, most);
			return Math.max(Math.abs(MathHelper.wrapDegrees((wantYaw - yaw) * 57.2958f)), Math.abs(wantPitch - pitch) * 57.2958f) / 57.2958;
		}

		boolean reaches(Vector3f to) {
			Vector3f way = to.sub(pivot(), new Vector3f());
			double out = Math.toDegrees(MathHelper.atan2(way.x * side, -way.z)), down = Math.toDegrees(MathHelper.atan2(way.y, Math.sqrt(way.x * way.x + way.z * way.z)));
			return out <= Tuning.DRAGON_OUT && out >= -Tuning.DRAGON_IN && down <= Tuning.DRAGON_DOWN && down >= -Tuning.DRAGON_UP;
		}
	}

	private static final int LOST = 20;

	private final EnderDragonEntity dragon;
	public final Turret[] turrets = {new Turret(1), new Turret(-1)};
	/** For the client: how far the barrels have turned, in radians, and how fast they do. */
	public float spin, lastSpin, speed;
	private int rest = Tuning.DRAGON_REST / 2, spun, left, hidden, clock;
	@Nullable private LivingEntity target;
	@Nullable private Vec3d aim;

	public DragonGuns(EnderDragonEntity dragon) { this.dragon = dragon; }

	public static DragonGuns of(EnderDragonEntity dragon) { return ((Bearer) dragon).gunner$guns(); }

	public static boolean armed(EnderDragonEntity dragon) { return dragon.hasAttached(ModData.DRAGON_GUNS); }

	// ---- who gets them ---------------------------------------------------------------------------------------------

	/** In the dragon's fight: alive, in neither Creative nor Spectator, and as near as its boss bar is shown (192 blocks from the middle of the island). */
	public static boolean fights(PlayerEntity player, BlockPos origin) {
		return player.isAlive() && !player.isCreative() && !player.isSpectator() && player.squaredDistanceTo(origin.getX(), origin.getY() + 128, origin.getZ()) < Tuning.DRAGON_FIGHT * Tuning.DRAGON_FIGHT;
	}

	/** The one rule: this is the dragon of a fight, and somebody in it has a gun in a hand. */
	public static boolean called(EnderDragonEntity dragon, @Nullable UUID fought, Collection<? extends PlayerEntity> players) {
		if (!dragon.getUuid().equals(fought)) return false; // one that a command summoned
		for (PlayerEntity p : players)
			if (fights(p, dragon.getFightOrigin()) && (Gun.of(p.getMainHandStack()) != null || Gun.of(p.getOffHandStack()) != null)) return true;
		return false;
	}

	/** They appear with a growl and smoke. */
	public static void arm(EnderDragonEntity dragon) {
		dragon.setAttached(ModData.DRAGON_GUNS, Unit.INSTANCE);
		ServerWorld world = (ServerWorld) dragon.getWorld();
		world.playSoundFromEntity(null, dragon, SoundEvents.ENTITY_ENDER_DRAGON_GROWL, SoundCategory.HOSTILE, 10, 0.6f);
		world.playSoundFromEntity(null, dragon, ModSounds.LOADED.value(), SoundCategory.HOSTILE, 10, 0.5f);
		for (Turret t : of(dragon).turrets) {
			Vec3d at = of(dragon).world(t.pivot());
			for (ServerPlayerEntity p : world.getPlayers()) {
				world.spawnParticles(p, ParticleTypes.LARGE_SMOKE, true, true, at.x, at.y, at.z, 40, 0.8, 0.6, 0.8, 0.05);
				world.spawnParticles(p, ParticleTypes.FLASH, true, true, at.x, at.y, at.z, 1, 0, 0, 0, 0);
			}
		}
	}

	// ---- where they are --------------------------------------------------------------------------------------------

	/** From the space of the dragon's back, in blocks, to the world's, from its feet: what its renderer and {@code DragonEntityModel.setAngles} do. */
	public static Matrix4f back(float yaw, double rise, float bend, float wing) {
		float beat = MathHelper.sin(wing * MathHelper.TAU - 1) + 1;
		beat = (beat * beat + beat * 2) * 0.05f;
		return new Matrix4f().rotateY(radians(-yaw)).rotateX(radians((float) rise * 10)).translate(0, 0, 1).scale(-1, -1, 1).translate(0, -1.501f, 0)
			.translate(0, beat - 2, -3).rotateX(radians(beat * 2)).translate(0, 3 / 16f, 8 / 16f).rotateZ(radians(-bend * 1.5f));
	}

	private Matrix4f back() {
		var frames = dragon.frameTracker;
		return back(frames.getFrame(7).yRot(), frames.getFrame(5).y() - frames.getFrame(10).y(), MathHelper.wrapDegrees(frames.getFrame(5).yRot() - frames.getFrame(10).yRot()), dragon.wingPosition);
	}

	private Vec3d world(Vector3f onBack) { return dragon.getPos().add(new Vec3d(back().transformPosition(onBack))); }

	/** Where the barrels of one end in the world. */
	public Vec3d muzzle(Turret t) { return world(t.end()); }

	/** Which way they point. */
	public Vec3d way(Turret t) { return new Vec3d(back().transformDirection(t.way())); }

	@Nullable private Vector3f onBack(@Nullable Vec3d at) { return at == null ? null : back().invert().transformPosition(at.subtract(dragon.getPos()).toVector3f()); }

	// ---- every tick -----------------------------------------------------------------------------------------------

	/** From the dragon's own tick, on both sides. */
	public void tick() {
		if (dragon.getWorld() instanceof ServerWorld world) {
			if (!Gunner.enabled()) return;
			if (!armed(dragon)) {
				EnderDragonFight fight = world.getEnderDragonFight();
				if (fight == null || !dragon.isAlive() || !called(dragon, fight.getDragonUuid(), world.getPlayers())) return;
				arm(dragon);
			}
			fight(world.getPlayers());
			return;
		}
		Aim to = dragon.getAttachedOrElse(ModData.DRAGON_AIM, Aim.NONE);
		Entity at = dragon.getWorld().getEntityById(to.target);
		Vector3f point = onBack(at == null ? null : at.getBoundingBox().getCenter());
		if (!dragon.isDead()) for (Turret t : turrets) t.turn(point);
		speed = MathHelper.clamp(speed + (to.spins ? 0.04f : -0.03f), 0, 0.9f);
		lastSpin = spin;
		spin += speed;
	}

	/** While it flies. Perched or charging it has its breath and its teeth, and players their turn. */
	public static boolean fires(EnderDragonEntity dragon) {
		PhaseType<?> phase = dragon.getPhaseManager().getCurrent().getType();
		return dragon.isAlive() && (phase == PhaseType.HOLDING_PATTERN || phase == PhaseType.STRAFE_PLAYER || phase == PhaseType.LANDING_APPROACH || phase == PhaseType.TAKEOFF || phase == PhaseType.HOVER);
	}

	/** One tick of the server's: rest, pick somebody, spin up, fire. */
	public void fight(Collection<? extends PlayerEntity> players) {
		if (!fires(dragon) || target != null && !isFair(target)) halt();
		if (rest > 0) rest--;
		if (target == null && fires(dragon) && clock++ % 5 == 0) target = pick(players);
		if (target != null) {
			boolean sees = sees(target);
			hidden = sees ? 0 : hidden + 1;
			Vec3d middle = target.getBoundingBox().getCenter();
			if (sees) aim = aim == null ? middle : aim.lerp(middle, Tuning.DRAGON_TRACKING);
			if (hidden > LOST) halt(); // it goes on for a moment at where they were
		}
		Vector3f point = onBack(aim);
		boolean[] ready = new boolean[2];
		for (int i = 0; i < 2; i++) ready[i] = turrets[i].turn(point) < radians(4) && point != null;
		if (target != null && rest == 0) {
			if (spun++ == 0) dragon.getWorld().playSoundFromEntity(null, dragon, SoundEvents.ENTITY_BREEZE_WHIRL, SoundCategory.HOSTILE, 6, 0.7f);
			if (spun == Tuning.DRAGON_SPIN) left = Tuning.DRAGON_BURST;
			if (left > 0) {
				// by turns, so that it is one long burr
				int i = left % 2;
				if (ready[i]) shoot(turrets[i]);
				if (--left == 0) pause();
			}
		}
		Aim now = new Aim(target == null ? -1 : target.getId(), spun > 0);
		if (!now.equals(dragon.getAttachedOrElse(ModData.DRAGON_AIM, Aim.NONE))) dragon.setAttached(ModData.DRAGON_AIM, now);
	}

	/** One bullet, where the barrels point. */
	public Shooting.Result shoot(Turret t) {
		return Shooting.fireFrom(dragon, new ItemStack(Gun.LIGHT_MACHINE_GUN.item()), Tuning.DRAGON, t.side > 0 ? Hand.MAIN_HAND : Hand.OFF_HAND, muzzle(t), way(t), Tuning.DRAGON.spread());
	}

	private void pause() {
		rest = Tuning.DRAGON_REST + dragon.getRandom().nextInt(Tuning.DRAGON_REST_MORE);
		spun = left = 0;
		target = null; // somebody else's turn, perhaps
	}

	private void halt() {
		if (spun > 0) pause();
		target = null;
		aim = null;
		hidden = 0;
	}

	/** The nearest player in the fight whom a gun reaches and sees; without one, the dragon's target, which only a test gives it. */
	@Nullable private LivingEntity pick(Collection<? extends PlayerEntity> players) {
		LivingEntity found = players.stream().filter(p -> isFair(p) && sees(p)).min(Comparator.comparingDouble(dragon::squaredDistanceTo)).orElse(null);
		return found != null ? found : dragon.getTarget() != null && isFair(dragon.getTarget()) && sees(dragon.getTarget()) ? dragon.getTarget() : null;
	}

	private boolean isFair(LivingEntity e) {
		return e.isAlive() && e.getWorld() == dragon.getWorld() && dragon.distanceTo(e) <= Tuning.DRAGON_REACH && !(e instanceof PlayerEntity p && (p.isCreative() || p.isSpectator()));
	}

	/** Whether either gun can turn to somebody with nothing in between. */
	private boolean sees(LivingEntity e) {
		Vec3d middle = e.getBoundingBox().getCenter();
		Vector3f point = onBack(middle);
		for (Turret t : turrets) if (t.reaches(point) && Shooting.clear((ServerWorld) dragon.getWorld(), dragon, world(t.pivot()), middle)) return true;
		return false;
	}

	private static float radians(double degrees) { return (float) Math.toRadians(degrees); }
}
