package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.passive.ArmadilloEntity;
import net.minecraft.entity.projectile.FireballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Properties;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.net.Net;
import org.devines.gunner.shoot.Shooting;

import java.util.function.BiConsumer;

/** That a bullet is to everything what an arrow is, though it never flies: {@link Selftest}'s part for the table "As projectiles" in docs/gunner.md. */
final class ProjectileChecks {
	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	ProjectileChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	private BlockPos at(int distance) { return here.add(distance, 0, 0); }

	private HuskEntity husk(int distance) { return Rigs.target(world, at(distance), Direction.WEST, 1000); }

	/** One heavy round at the middle of something. */
	private Shooting.Result shoot(Entity e) { return shoot(e, GunItem.loaded(Gun.HUNTING_RIFLE)); }

	private Shooting.Result shoot(Entity e, ItemStack gun) { return Shooting.fire(player, gun, Hand.MAIN_HAND, e.getBoundingBox().getCenter().subtract(player.getEyePos()), 0, Shooting.UNSCOPED); }

	private ItemStack piercing() { return Rigs.enchanted(world, Gun.HUNTING_RIFLE, Enchantments.PIERCING, 4); }

	private void clear() { for (Entity e : world.getOtherEntities(null, new Box(here).expand(80, 16, 16), e -> !e.isPlayer())) e.discard(); }

	void run() {
		for (Runnable part : new Runnable[]{this::armor, this::bounces, this::dodges, this::others, this::things, this::blocks}) {
			try { part.run(); } finally { clear(); }
		}
	}

	private void armor() {
		HuskEntity husk = husk(6);
		float bare = shoot(husk).damage();
		for (var slot : new EquipmentSlot[]{EquipmentSlot.CHEST, EquipmentSlot.LEGS}) husk.equipStack(slot, Rigs.enchanted(world, new ItemStack(Items.ELYTRA), Enchantments.PROJECTILE_PROTECTION, 4)); // no armor points of its own
		float worn = shoot(husk).damage();
		check.accept(Math.abs(worn - bare * (1 - 16 / 25f)) < 0.05, "two pieces of Projectile Protection IV take 64% off a bullet, got " + worn + " of " + bare);
		clear();
		HuskEntity blocking = husk(6);
		blocking.equipStack(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
		blocking.setCurrentHand(Hand.OFF_HAND);
		for (int i = 0; i < 8; i++) blocking.tick();
		check.accept(shoot(blocking).struck().isEmpty() && shoot(blocking, piercing()).struck().size() == 1, "a shield stops a bullet, but not one with Piercing");
		blocking.setBodyYaw(-90);
		blocking.setHeadYaw(-90);
		blocking.setYaw(-90);
		check.accept(shoot(blocking).struck().size() == 1, "nor one from behind");
	}

	/** Unhurt, no hit told, and nobody behind it hurt, Piercing or not. */
	private void stops(LivingEntity e, String what) {
		HuskEntity behind = husk(16);
		for (ItemStack gun : new ItemStack[]{GunItem.loaded(Gun.HUNTING_RIFLE), piercing()}) {
			float before = e.getHealth();
			Shooting.Result r = shoot(e, gun);
			check.accept(e.getHealth() == before && r.struck().isEmpty() && r.hit() == null && !r.ends().getFirst().block() && r.ends().getFirst().at().x < behind.getX() - 1, "a bullet ends at " + what + " and does nothing, got " + r);
		}
		clear();
	}

	private void hurts(Entity e, String what) {
		Shooting.Result r = shoot(e);
		check.accept(r.struck().size() == 1 && r.damage() > 0, "a bullet hurts " + what + ", got " + r.struck());
		clear();
	}

	private void bounces() {
		stops(Rigs.wither(world, at(8), Direction.WEST, true), "a wither with its armor up");
		hurts(Rigs.wither(world, at(8), Direction.WEST, false), "a wither above half health");
		stops(Rigs.shulker(world, at(8), 0), "a closed shulker");
		hurts(Rigs.shulker(world, at(8), 100), "an open shulker");
		HuskEntity safe = husk(8); // as a creative player is
		safe.setInvulnerable(true);
		Shooting.Result none = shoot(safe);
		check.accept(none.struck().isEmpty() && none.hit() == null && safe.hurtTime == 0, "a shot at somebody who can't be hurt is no hit, got " + none);
		clear();
		stops(Rigs.still(world, EntityType.BREEZE, at(8), Direction.WEST), "a breeze");
		for (boolean perched : new boolean[]{true, false}) {
			EnderDragonEntity dragon = Rigs.dragon(world, at(20), Direction.WEST, perched);
			float before = dragon.getHealth();
			Shooting.Result r = shoot(dragon.head);
			check.accept(perched ? dragon.getHealth() == before && r.struck().isEmpty() : dragon.getHealth() < before && r.struck().size() == 1, "a bullet " + (perched ? "does nothing to a perched dragon" : "hurts a dragon in flight") + ", got " + r.struck() + ", lost " + (before - dragon.getHealth()));
			clear();
		}
	}

	private void dodges() {
		EndermanEntity enderman = Rigs.still(world, EntityType.ENDERMAN, at(8), Direction.WEST);
		HuskEntity behind = husk(12);
		for (int i = 0; i < 5; i++) {
			Shooting.Result r = Shooting.fire(player, GunItem.loaded(Gun.HUNTING_RIFLE), Hand.MAIN_HAND, new Vec3d(1, 0, 0), 0, Shooting.UNSCOPED);
			check.accept(enderman.getHealth() == enderman.getMaxHealth() && r.struck().size() == 1 && r.struck().getFirst().target() == behind, "a bullet never hits an enderman, and flies on, got " + r.struck());
		}
		clear();
		for (ItemStack gun : new ItemStack[]{GunItem.loaded(Gun.HUNTING_RIFLE), GunItem.loaded(Gun.SHOTGUN), piercing()}) {
			enderman = Rigs.still(world, EntityType.ENDERMAN, at(8), Direction.WEST); // the last one is gone
			Shooting.Result r = shoot(enderman, gun);
			check.accept(r.hit() == null && r.struck().isEmpty() && enderman.hurtTime == 0 && r.ends().stream().noneMatch(Net.End::block) && r.ends().getFirst().at().x > here.getX() + 20, "a shot at an enderman alone is no hit: no mark, sound, number or dust, got " + r);
			clear();
		}
		// with ground to go to
		for (BlockPos p : BlockPos.iterate(here.add(0, -1, -12), here.add(24, -1, 12))) world.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		try {
			enderman = Rigs.still(world, EntityType.ENDERMAN, at(8), Direction.WEST);
			Vec3d stood = enderman.getPos();
			for (int i = 0; i < 20 && enderman.getPos().equals(stood); i++) shoot(enderman);
			check.accept(!enderman.getPos().equals(stood) && enderman.getHealth() == enderman.getMaxHealth(), "it teleports away from one, still at " + enderman.getPos());
		} finally { for (BlockPos p : BlockPos.iterate(here.add(0, -1, -12), here.add(24, -1, 12))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS); }
	}

	private void others() {
		HuskEntity shooter = husk(2);
		var guardian = Rigs.still(world, EntityType.GUARDIAN, at(8), Direction.WEST);
		Shooting.Result r = Shooting.fireAt(shooter, GunItem.loaded(Gun.PISTOL), guardian, 0);
		check.accept(r.struck().size() == 1 && shooter.getHealth() == shooter.getMaxHealth(), "a guardian's thorns don't reach who shoots it, lost " + (shooter.getMaxHealth() - shooter.getHealth()));
		clear();
		var creaking = Rigs.still(world, EntityType.CREAKING, at(8), Direction.WEST);
		creaking.initHomePos(here.up(4));
		r = shoot(creaking);
		check.accept(creaking.isAlive() && creaking.getHealth() == creaking.getMaxHealth() && r.struck().isEmpty(), "a creaking with a heart isn't hurt, and no hit is told, got " + r.struck());
		clear();
		ArmadilloEntity armadillo = Rigs.still(world, EntityType.ARMADILLO, at(5), Direction.WEST);
		armadillo.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH).setBaseValue(100);
		armadillo.setHealth(100);
		float open = shoot(armadillo).damage();
		armadillo.setState(ArmadilloEntity.State.SCARED);
		float rolled = shoot(armadillo).damage();
		check.accept(rolled > 0 && rolled < open * 0.6, "an armadillo rolled up takes less than half, got " + rolled + " of " + open);
	}

	private <T extends Entity> T put(EntityType<T> type, int distance, double up) {
		T e = type.create(world, SpawnReason.COMMAND);
		e.refreshPositionAndAngles(here.getX() + distance + 0.5, here.getY() + up, here.getZ() + 0.5, 0, 0);
		world.spawnEntity(e);
		return e;
	}

	private void things() {
		FireballEntity ball = put(EntityType.FIREBALL, 8, 1);
		ball.setVelocity(-0.5, 0, 0);
		Shooting.Result r = shoot(ball);
		check.accept(!ball.isRemoved() && ball.getOwner() == player && ball.getVelocity().x > 0 && r.struck().isEmpty(), "a ghast's fireball is shot back, got " + ball.getVelocity() + " of " + ball.getOwner());
		clear();
		var bolt = put(EntityType.SHULKER_BULLET, 6, 1);
		shoot(bolt);
		check.accept(bolt.isRemoved(), "a shulker's bullet is shot down");
		clear();
		var crystal = put(EntityType.END_CRYSTAL, 12, 0);
		shoot(crystal);
		check.accept(crystal.isRemoved(), "an end crystal blows up");
		clear();
		var boat = put(EntityType.OAK_BOAT, 6, 0);
		shoot(boat);
		check.accept(boat.isRemoved() || boat.getDamageWobbleStrength() > 0, "a boat is damaged");
		clear();
		var stand = put(EntityType.ARMOR_STAND, 6, 0);
		for (int i = 0; i < 3; i++) shoot(stand);
		check.accept(!stand.isRemoved() && shoot(stand).struck().isEmpty(), "an armor stand is left alone");
		clear();
	}

	private void blocks() {
		BlockPos pos = at(5).up();
		Vec3d aim = pos.toCenterPos().subtract(player.getEyePos());
		try {
			for (Block b : new Block[]{Blocks.TARGET, Blocks.DECORATED_POT, Blocks.CHORUS_FLOWER, Blocks.TNT, Blocks.OAK_BUTTON, Blocks.BELL}) {
				BlockState state = b.getDefaultState();
				if (b == Blocks.OAK_BUTTON || b == Blocks.BELL) state = state.with(Properties.HORIZONTAL_FACING, Direction.WEST);
				world.setBlockState(pos.east(), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
				world.setBlockState(pos, state, Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
				Shooting.fire(player, GunItem.loaded(Gun.HUNTING_RIFLE), Hand.MAIN_HAND, aim, 0, Shooting.UNSCOPED);
				BlockState now = world.getBlockState(pos);
				check.accept(now.isOf(b), b + " isn't broken by a bullet, got " + now);
				if (b == Blocks.TARGET) check.accept(now.get(Properties.POWER) >= 13, "a target gives power by how near the middle it is hit, got " + now.get(Properties.POWER));
				if (b == Blocks.OAK_BUTTON) check.accept(!now.get(Properties.POWERED), "a button isn't pressed by one");
				if (b == Blocks.BELL) check.accept(world.getBlockEntity(pos) instanceof net.minecraft.block.entity.BellBlockEntity bell && bell.ringing, "a bell rings");
			}
		} finally { for (BlockPos p : new BlockPos[]{pos, pos.east()}) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE); }
		check.accept(world.getOtherEntities(null, new Box(here).expand(12), e -> e.getType() == EntityType.TNT).isEmpty(), "and TNT isn't lit");
	}
}
