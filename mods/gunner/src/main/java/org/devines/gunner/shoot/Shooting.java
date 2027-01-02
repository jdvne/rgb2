package org.devines.gunner.shoot;

import net.minecraft.block.BlockState;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ProjectileDeflection;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.decoration.AbstractDecorationEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.tag.EntityTypeTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.event.GameEvent;
import org.devines.gunner.Enchants;
import org.devines.gunner.Gun;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mixin.FloatingTicksAccessor;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.move.Lean;
import org.devines.gunner.net.Net;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * One shot, by anybody: it works out what each bullet crosses at once, hurts it, and lets everyone near see and hear it. It asks for no ammunition, wears
 * nothing and keeps no time: for a player {@link Trigger} does, and a mob's goal spaces its own shots by {@code gun.stats.interval()}.
 * <pre>Shooting.fireAt(skeleton, skeleton.getMainHandStack(), target, 2f);</pre>
 */
public final class Shooting {
	/** What a shot did to one target: damage is what it lost, after armor. */
	public record Struck(Entity target, int pellets, boolean headshot, float damage, boolean killed) {}

	/** What came of a shot: everything hurt, where the bullets stopped, and the hit the shooter is told of, with a mark and a sound: null unless something lost health or broke. */
	public record Result(List<Struck> struck, List<Net.End> ends, @Nullable Net.Hit hit) {
		public float damage() { return (float) struck.stream().mapToDouble(Struck::damage).sum(); }
	}

	/** Players who are shown what each of their shots does, in numbers ({@code /gunner numbers}). */
	public static final Set<UUID> SHOWN_NUMBERS = new HashSet<>();

	/** Not looking through a scope. */
	public static final float UNSCOPED = -1;

	/** What a mob's shot does to a player. */
	public static float softened(float damage) { return Math.min(Tuning.MOB_DAMAGE_MOST, damage * Tuning.MOB_DAMAGE); }

	/** A shot at a target's chest, from its main hand, up to {@code inaccuracy} degrees off on top of the gun's own spread. */
	public static Result fireAt(LivingEntity shooter, ItemStack gun, Entity target, float inaccuracy) {
		return fire(shooter, gun, Hand.MAIN_HAND, target.getBoundingBox().getCenter().subtract(Lean.eye(shooter)), Gun.of(gun).stats.spread() + inaccuracy, UNSCOPED);
	}

	/**
	 * @param aim    which way, of any length
	 * @param spread how many degrees off that a bullet may go
	 * @param charge 0 to 1 through a scope, where heads count if it is a player's shot; {@link #UNSCOPED} otherwise
	 */
	public static Result fire(LivingEntity shooter, ItemStack stack, Hand hand, Vec3d aim, float spread, float charge) {
		return fire(shooter, stack, Gun.of(stack).stats, hand, Lean.eye(shooter), aim, spread, charge);
	}

	/** A shot that doesn't start at the eyes, of a weapon with numbers of its own: the gun gives only its sound. */
	public static Result fireFrom(LivingEntity shooter, ItemStack gun, Tuning.Stats stats, Hand hand, Vec3d muzzle, Vec3d aim, float spread) { return fire(shooter, gun, stats, hand, muzzle, aim, spread, UNSCOPED); }

	private static Result fire(LivingEntity shooter, ItemStack stack, Tuning.Stats stats, Hand hand, Vec3d from, Vec3d aim, float spread, float charge) {
		ServerWorld world = (ServerWorld) shooter.getWorld();
		Gun gun = Gun.of(stack);
		Vec3d way = aim.normalize();
		int rewind = Rewind.of(shooter), pierce = Enchants.level(stack, Enchantments.PIERCING);

		List<Vec3d> ways = pattern(way, stats.pellets(), spread, world.getRandom());
		Box around = new Box(from, from);
		for (Vec3d w : ways) around = around.union(new Box(from, from.add(w.multiply(stats.range()))));
		List<Target> targets = targets(world, shooter, around.expand(3), rewind);

		Map<Entity, Wound> wounds = new LinkedHashMap<>();
		List<Net.End> ends = new ArrayList<>();
		Bullet bullet = new Bullet(world, shooter, stack);
		Set<Entity> bounced = new LinkedHashSet<>();
		Map<BlockPos, BlockHitResult> blocks = new LinkedHashMap<>();
		float power = 1 + Tuning.POWER * Enchants.level(stack, Enchantments.POWER);
		if (charge > 0) power *= MathHelper.lerp(Math.min(1, charge), 1, Tuning.CHARGED);
		for (Vec3d w : ways) {
			Vec3d to = from.add(w.multiply(reach(world, from, w, stats.range())));
			BlockHitResult wall = world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, shooter));
			boolean block = wall.getType() != HitResult.Type.MISS;
			if (block) to = wall.getPos();
			List<Crossing> crossed = new ArrayList<>();
			for (Target t : targets) {
				Crossing c = t.cross(from, to, charge >= 0 && shooter instanceof PlayerEntity);
				if (c != null) crossed.add(c);
			}
			crossed.sort((a, b) -> Double.compare(a.distance, b.distance));
			float left = stats.damage() * power;
			int through = 0;
			for (Crossing c : crossed) {
				if (bullet.bouncesOff(c.target)) {
					bounced.add(c.target);
					to = from.add(w.multiply(c.distance));
					block = false;
					break;
				}
				if (Bullet.dodges(c.target)) { wounds.computeIfAbsent(c.target, x -> new Wound()); continue; }
				wounds.computeIfAbsent(c.target, x -> new Wound()).add(left * stats.falloff(c.distance) * (c.head ? Tuning.HEADSHOT : 1), c.head);
				left *= Tuning.PIERCED;
				if (through++ < pierce) continue;
				to = from.add(w.multiply(c.distance));
				block = false;
				break;
			}
			if (block) blocks.putIfAbsent(wall.getBlockPos(), wall);
			ends.add(new Net.End(to, block));
		}

		List<Struck> struck = new ArrayList<>();
		wounds.forEach((target, wound) -> {
			Struck s = hurt(world, shooter, bullet, stack, target, wound, way);
			if (s != null) struck.add(s);
		});
		for (Entity e : bounced) bullet.bounce(world, e);
		blocks.forEach((pos, hit) -> {
			bullet.setPosition(hit.getPos());
			BlockState state = world.getBlockState(pos);
			state.onProjectileHit(world, state, hit, bullet);
		});
		recoil(shooter, stack, stats, way);
		boolean silenced = GunItem.isSilenced(stack);
		show(world, shooter, hand, silenced, from, ends);
		sound(world, shooter, gun, silenced, from);
		if (!silenced) world.emitGameEvent(shooter, GameEvent.PROJECTILE_SHOOT, from);
		Net.Hit hit = struck.isEmpty() ? null : new Net.Hit((float) struck.stream().mapToDouble(Struck::damage).sum(), struck.stream().anyMatch(Struck::headshot), struck.stream().anyMatch(Struck::killed));
		if (shooter instanceof ServerPlayerEntity player && hit != null) Net.send(player, hit);
		if (shooter instanceof ServerPlayerEntity player && SHOWN_NUMBERS.contains(player.getUuid())) numbers(player, struck);
		return new Result(List.copyOf(struck), List.copyOf(ends), hit);
	}

	private static void numbers(ServerPlayerEntity player, List<Struck> struck) {
		for (Struck s : struck) player.sendMessage(Text.translatable(s.headshot ? "command.gunner.numbers.head" : "command.gunner.numbers.hit",
			s.target.getName(), String.format("%.1f", s.damage), s.pellets, String.format("%.1f", s.target.distanceTo(player))), false);
	}

	/** A lone bullet goes anywhere within the spread. Pellets keep to a pattern, one in the middle and the rest in a ring, or in two if they are many; it is turned at random, and each strays a little. */
	static List<Vec3d> pattern(Vec3d way, int pellets, float spread, Random random) {
		if (pellets == 1) return List.of(off(way, spread * Math.sqrt(random.nextDouble()), random.nextDouble() * Math.TAU));
		List<Vec3d> out = new ArrayList<>();
		double turn = random.nextDouble() * Math.TAU, stray = spread * Tuning.PELLET_JITTER;
		int inner = pellets > 7 ? 3 : 0, outer = pellets - 1 - inner;
		for (int i = 0; i < pellets; i++) {
			boolean in = i > outer;
			double r = i == 0 ? 0 : in ? 0.45 * (spread - stray) : spread - stray, angle = i == 0 ? 0 : turn + Math.TAU * (in ? (double) i / inner : (double) i / outer);
			out.add(off(off(way, r, angle), stray * random.nextDouble(), random.nextDouble() * Math.TAU));
		}
		return out;
	}

	/** A direction this many degrees off another, to the side that {@code angle} says. */
	private static Vec3d off(Vec3d way, double degrees, double angle) {
		if (degrees == 0) return way;
		Vec3d side = way.crossProduct(Math.abs(way.y) < 0.99 ? new Vec3d(0, 1, 0) : new Vec3d(1, 0, 0)).normalize(), up = side.crossProduct(way);
		double by = Math.toRadians(degrees);
		return way.multiply(Math.cos(by)).add(side.multiply(Math.sin(by) * Math.cos(angle))).add(up.multiply(Math.sin(by) * Math.sin(angle))).normalize();
	}

	/** How far a bullet gets before land that isn't loaded, which it must not load. */
	private static double reach(ServerWorld world, Vec3d from, Vec3d way, double range) {
		for (double d = 0; d < range; d += 4) {
			Vec3d p = from.add(way.multiply(d));
			if (!world.isChunkLoaded(ChunkSectionPos.getSectionCoordFloored(p.x), ChunkSectionPos.getSectionCoordFloored(p.z))) return Math.max(0, d - 4);
		}
		Vec3d end = from.add(way.multiply(range));
		return world.isChunkLoaded(ChunkSectionPos.getSectionCoordFloored(end.x), ChunkSectionPos.getSectionCoordFloored(end.z)) ? range : range - 4;
	}

	/** Whether a bullet would get from here to there, as far as blocks go. Loads nothing. */
	public static boolean clear(ServerWorld world, Entity shooter, Vec3d from, Vec3d to) {
		double far = from.distanceTo(to);
		return reach(world, from, to.subtract(from).normalize(), far) >= far && world.raycast(new RaycastContext(from, to, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, shooter)).getType() == HitResult.Type.MISS;
	}

	private record Crossing(Entity target, double distance, boolean head) {}

	/** @param leaned where the body is as well, if it leans round a corner; the head is only there */
	private record Target(Entity entity, Box body, @Nullable Box leaned, @Nullable Box head) {
		Crossing cross(Vec3d from, Vec3d to, boolean heads) {
			double b = Math.min(enter(body, from, to), leaned == null ? Double.MAX_VALUE : enter(leaned, from, to)), h = head == null ? Double.MAX_VALUE : enter(head, from, to);
			if (b == Double.MAX_VALUE && h == Double.MAX_VALUE) return null;
			return new Crossing(entity, Math.min(b, h), heads && h < b + 0.3);
		}

		private static double enter(Box box, Vec3d from, Vec3d to) {
			return box.contains(from) ? 0 : box.raycast(from, to).map(from::distanceTo).orElse(Double.MAX_VALUE);
		}
	}

	private static List<Target> targets(ServerWorld world, LivingEntity shooter, Box around, int rewind) {
		List<Target> out = new ArrayList<>();
		for (Entity e : world.getOtherEntities(shooter, around, e -> e.canBeHitByProjectile() && !e.isSpectator() && !(e instanceof AbstractDecorationEntity) && !e.isConnectedThroughVehicle(shooter)
			&& (shooter instanceof PlayerEntity || !shooter.isTeammate(e) && !MobGuns.spares(shooter, e)))) { // Doglins shoot past each other
			Vec3d back = Rewind.back(world, e, rewind), lean = Rewind.lean(world, e, rewind);
			Box body = Hitbox.body(e).offset(back), head = Hitbox.head(e);
			out.add(new Target(e, body, lean == Vec3d.ZERO ? null : body.offset(lean), head == null ? null : head.offset(back.add(lean))));
		}
		return out;
	}

	private static final class Wound {
		float damage;
		int pellets;
		boolean head;

		void add(float damage, boolean head) {
			this.damage += damage;
			this.pellets++;
			this.head |= head;
		}
	}

	/** All the pellets at once: armor and shields see one blow. Null if it hurt nobody (PvP off, a shield, a creative player, an enderman that is gone). */
	@Nullable private static Struck hurt(ServerWorld world, LivingEntity shooter, Bullet bullet, ItemStack stack, Entity target, Wound wound, Vec3d way) {
		if (target instanceof ProjectileEntity ball && ball.getType().isIn(EntityTypeTags.REDIRECTABLE_PROJECTILE)) { // a ghast's fireball: back where the shooter looks
			ball.deflect(ProjectileDeflection.REDIRECTED, shooter, shooter, true);
			return null;
		}
		LivingEntity body = target instanceof LivingEntity l ? l : target instanceof EnderDragonPart part ? part.owner : null;
		float before = body == null ? 0 : body.getHealth() + body.getAbsorptionAmount();
		boolean wasAlive = body != null && body.isAlive();
		float damage = shooter instanceof PlayerEntity || !(target instanceof PlayerEntity) || shooter instanceof EnderDragonEntity ? wound.damage : softened(wound.damage);
		if (!target.damage(world, new GunDamage(world, shooter, bullet, stack, wound.head), damage)) return null;
		if (body == null) return new Struck(target, wound.pellets, wound.head, wound.damage, target.isRemoved());
		float now = Math.max(0, body.getHealth()) + body.getAbsorptionAmount();
		if (now == before) return null;
		// a small hit doesn't push: many of them in a row would pin whoever they hit
		if (wound.damage >= Tuning.KNOCKBACK_FROM && body == target) {
			body.takeKnockback(Math.min(Tuning.KNOCKBACK_MOST, wound.damage * Tuning.KNOCKBACK), -way.x, -way.z);
			body.velocityModified = true;
		}
		if (body instanceof PlayerEntity) body.tiltScreen(-way.x, -way.z);
		return new Struck(target, wound.pellets, wound.head, Math.max(0, before - now), wasAlive && body.isDead());
	}

	/** Heavy Recoil: back the way the gun points, never faster than the limit, and no fall counts that the push has undone. */
	private static void recoil(LivingEntity shooter, ItemStack stack, Tuning.Stats stats, Vec3d way) {
		int level = Enchants.level(stack, Enchants.HEAVY_RECOIL);
		if (level == 0) return;
		Vec3d by = way.multiply(-stats.kick() * level);
		if (shooter instanceof ServerPlayerEntity player) {
			Net.send(player, new Net.Push(by)); // a player's own game moves them
			Vec3d after = pushed(player.getMovement(), by);
			if (by.y > 0) {
				((FloatingTicksAccessor) player.networkHandler).gunner$setFloatingTicks(0);
				player.fallDistance = (float) Math.min(player.fallDistance, after.y >= 0 ? 0 : after.y * after.y / 0.16);
			}
			return;
		}
		shooter.setVelocity(pushed(shooter.getVelocity(), by));
		shooter.velocityModified = true;
	}

	/** A velocity after a push, which adds nothing beyond the limit. */
	public static Vec3d pushed(Vec3d velocity, Vec3d by) {
		double most = by.length(), already = velocity.dotProduct(by.normalize());
		return velocity.add(by.normalize().multiply(MathHelper.clamp(Tuning.RECOIL_SPEED - already, 0, most)));
	}

	private static void show(ServerWorld world, LivingEntity shooter, Hand hand, boolean silenced, Vec3d from, List<Net.End> ends) {
		Net.Shot shot = new Net.Shot(shooter.getId(), (shooter.getMainArm() == Arm.LEFT) == (hand == Hand.MAIN_HAND), silenced, from, ends);
		for (ServerPlayerEntity p : world.getPlayers())
			if (p == shooter || p.squaredDistanceTo(from) < Tuning.SEEN * Tuning.SEEN || p.squaredDistanceTo(ends.getFirst().at()) < Tuning.SEEN * Tuning.SEEN) Net.send(p, shot);
	}

	/** To everyone who can hear it but the player who fired: their own game played it as they pressed the key. */
	private static void sound(ServerWorld world, LivingEntity shooter, Gun gun, boolean silenced, Vec3d from) {
		float pitch = 0.95f + world.getRandom().nextFloat() * 0.1f;
		long seed = world.getRandom().nextLong();
		SoundCategory category = shooter instanceof PlayerEntity ? SoundCategory.PLAYERS : SoundCategory.HOSTILE;
		for (ServerPlayerEntity p : world.getPlayers()) {
			if (p == shooter) continue;
			var sound = ModSounds.shotFrom(gun, silenced, p.getPos().distanceTo(from));
			if (sound != null) p.networkHandler.sendPacket(new PlaySoundS2CPacket(sound, category, from.x, from.y, from.z, ModSounds.heard(gun, silenced) / 16f, pitch, seed));
		}
	}

	private Shooting() {}
}
