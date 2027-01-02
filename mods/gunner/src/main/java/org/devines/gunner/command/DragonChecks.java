package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.phase.PhaseType;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.mob.EndermanEntity;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameMode;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.devines.gunner.dragon.DragonGuns;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.shoot.Shooting;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for the Ender Dragon's miniguns. Logs what a burst does to whom: the table in docs/gunner.md. */
final class DragonChecks {
	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	DragonChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	void run() {
		GameMode mode = player.interactionManager.getGameMode();
		try { called(); } finally { player.changeGameMode(mode); }
		kept();
		phases();
		try { aims(); passes(); }
		finally { clear(); }
		damage();
	}

	private void clear() { for (Entity e : world.getOtherEntities(null, new Box(here).expand(80, 20, 20), e -> !e.isPlayer())) e.discard(); }

	private EnderDragonEntity dragon() { return EntityType.ENDER_DRAGON.create(world, SpawnReason.COMMAND); }

	/** Who makes a dragon take up guns, and who doesn't. */
	private void called() {
		EnderDragonEntity d = dragon();
		UUID id = d.getUuid();
		ItemStack gun = GunItem.loaded(Gun.PISTOL);
		List<FakePlayer> fighters = List.of(player);
		player.changeGameMode(GameMode.SURVIVAL);
		player.setPosition(20, 70, 20);
		player.getInventory().clear();
		player.getInventory().setStack(20, gun.copy());
		player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.BOW));
		check.accept(!DragonGuns.called(d, id, fighters), "a gun put away gives the dragon none");
		player.setStackInHand(Hand.MAIN_HAND, gun.copy());
		check.accept(DragonGuns.called(d, id, fighters), "a gun in the main hand does");
		check.accept(!DragonGuns.called(d, null, fighters) && !DragonGuns.called(d, UUID.nameUUIDFromBytes(new byte[1]), fighters), "but only to the dragon of the fight");
		check.accept(!DragonGuns.called(d, id, List.of()), "and only with somebody in it");
		player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
		player.setStackInHand(Hand.OFF_HAND, gun.copy());
		check.accept(DragonGuns.called(d, id, fighters), "a gun in the other hand does too");
		player.setPosition(300, 70, 0);
		check.accept(!DragonGuns.called(d, id, fighters), "one on an outer island doesn't");
		player.setPosition(20, 70, 20);
		for (GameMode m : List.of(GameMode.CREATIVE, GameMode.SPECTATOR)) {
			player.changeGameMode(m);
			check.accept(!DragonGuns.called(d, id, fighters), "nor one in " + m);
		}
	}

	/** Until it dies, whatever anybody holds; the next has none. */
	private void kept() {
		EnderDragonEntity d = Rigs.dragon(world, here.add(20, 4, 0), Direction.WEST, false);
		d.setAiDisabled(false); // a live one, as /summon makes it
		d.getPhaseManager().setPhase(PhaseType.HOVER);
		HuskEntity near = Rigs.target(world, here.add(4, 0, 0), Direction.EAST, 1000);
		d.setTarget(near);
		for (int i = 0; i < 400; i++) d.tick();
		check.accept(!DragonGuns.armed(d) && near.getHealth() == 1000, "a dragon without guns gets none by itself and shoots nobody");
		DragonGuns.arm(d);
		for (int i = 0; i < 400; i++) d.tick();
		check.accept(DragonGuns.armed(d) && near.getHealth() < 1000, "one that has them keeps and uses them with no gun about");
		NbtCompound nbt = d.writeNbt(new NbtCompound());
		EnderDragonEntity again = dragon();
		check.accept(!DragonGuns.armed(again), "a new dragon has none");
		again.readNbt(nbt);
		check.accept(DragonGuns.armed(again), "and they are saved with it");
		clear();
	}

	private void phases() {
		EnderDragonEntity d = dragon();
		Set<PhaseType<?>> fires = Set.of(PhaseType.HOLDING_PATTERN, PhaseType.STRAFE_PLAYER, PhaseType.LANDING_APPROACH, PhaseType.TAKEOFF, PhaseType.HOVER);
		for (PhaseType<?> p : List.of(PhaseType.HOLDING_PATTERN, PhaseType.STRAFE_PLAYER, PhaseType.LANDING_APPROACH, PhaseType.TAKEOFF, PhaseType.HOVER, PhaseType.LANDING, PhaseType.CHARGING_PLAYER, PhaseType.SITTING_FLAMING, PhaseType.SITTING_SCANNING, PhaseType.SITTING_ATTACKING, PhaseType.DYING)) {
			d.getPhaseManager().setPhase(p);
			check.accept(DragonGuns.fires(d) == fires.contains(p), "a dragon " + (fires.contains(p) ? "fires" : "doesn't fire") + " in phase " + p);
		}
	}

	/** Armed and held still, facing the player's end of the range. */
	private EnderDragonEntity ready(int distance, int up) {
		EnderDragonEntity d = Rigs.dragon(world, here.add(distance, up, 0), Direction.WEST, false);
		DragonGuns.arm(d);
		d.tick();
		check.accept(d.frameTracker.getFrame(7).yRot() == d.getYaw(), "a dragon held still is turned as it stands, got " + d.frameTracker.getFrame(7) + " for " + d.getYaw());
		return d;
	}

	private void aims() {
		EnderDragonEntity still = dragon();
		still.setPosition(here.toCenterPos());
		DragonGuns guns = DragonGuns.of(still);
		Vec3d a = guns.muzzle(guns.turrets[0]), b = guns.muzzle(guns.turrets[1]);
		check.accept(a.z < still.getZ() - 3 && a.z > still.getZ() - 6 && a.z == b.z && a.y > still.getY() + 2 && a.y < still.getY() + 6 && Math.abs(a.distanceTo(b) - 1) < 0.01 && Math.abs(a.x + b.x - 2 * still.getX()) < 0.01, "its barrels end over its shoulders, one on each side, got " + a + " and " + b + " of " + still.getPos());
		EnderDragonEntity d = ready(30, 8);
		guns = DragonGuns.of(d);
		HuskEntity victim = Rigs.target(world, here, Direction.EAST, 1000);
		d.setTarget(victim);
		int first = -1, last = -1;
		float health = 1000;
		for (int t = 0; t < 600 && (last < 0 || t < last + Tuning.DRAGON_REST); t++) {
			guns.fight(List.of());
			if (victim.getHealth() == health) continue;
			health = victim.getHealth();
			if (first < 0) first = t;
			last = first >= 0 && t - first < Tuning.DRAGON_BURST ? t : last;
			check.accept(t - first < Tuning.DRAGON_BURST, "no bullet comes before the barrels have rested " + Tuning.DRAGON_REST + " ticks");
		}
		check.accept(first > Tuning.DRAGON_SPIN, "it hits, and its barrels spin up first, got tick " + first);
		for (DragonGuns.Turret t : guns.turrets) {
			Vec3d to = victim.getBoundingBox().getCenter().subtract(guns.muzzle(t)).normalize();
			check.accept(guns.way(t).dotProduct(to) > Math.cos(Math.toRadians(5)), "both guns point at whom they shoot, got " + guns.way(t) + " for " + to);
		}
		// behind a wall
		for (BlockPos p : BlockPos.iterate(here.add(2, -2, -4), here.add(2, 8, 4))) world.setBlockState(p, Blocks.OBSIDIAN.getDefaultState(), Block.NOTIFY_LISTENERS);
		health = victim.getHealth();
		for (int t = 0; t < 600; t++) guns.fight(List.of());
		check.accept(victim.getHealth() == health, "obsidian is cover");
		for (BlockPos p : BlockPos.iterate(here.add(2, -2, -4), here.add(2, 8, 4))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		// behind its tail no gun can turn
		victim.setPosition(here.getX() + 50.5, here.getY(), here.getZ() + 0.5);
		health = victim.getHealth();
		for (int t = 0; t < 600; t++) guns.fight(List.of());
		check.accept(victim.getHealth() == health, "nor does it shoot behind itself");
		clear();
	}

	private void passes() {
		EnderDragonEntity d = ready(30, 0);
		DragonGuns guns = DragonGuns.of(d);
		DragonGuns.Turret t = guns.turrets[0];
		Vec3d from = guns.muzzle(t), way = new Vec3d(-1, 0, 0);
		float whole = d.getHealth();
		EndermanEntity enderman = Rigs.still(world, EntityType.ENDERMAN, here, Direction.EAST);
		enderman.setPosition(from.x - 6, from.y - 1.5, from.z);
		HuskEntity behind = Rigs.target(world, here, Direction.EAST, 1000);
		behind.setPosition(from.x - 10, from.y - 1, from.z);
		ItemStack gun = new ItemStack(Gun.LIGHT_MACHINE_GUN.item());
		Vec3d stood = enderman.getPos();
		Shooting.Result r = Shooting.fireFrom(d, gun, Tuning.DRAGON, Hand.MAIN_HAND, from, way, 0);
		check.accept(r.struck().size() == 1 && r.struck().getFirst().target() == behind && Math.abs(r.damage() - Tuning.DRAGON.damage()) < 0.01 && behind.getAttacker() == d, "a bullet of the dragon's does " + Tuning.DRAGON.damage() + ", and is the dragon's, got " + r.struck());
		check.accept(enderman.getPos().equals(stood) && enderman.getTarget() == null && enderman.getHealth() == enderman.getMaxHealth(), "an enderman in between doesn't notice");
		EndCrystalEntity crystal = new EndCrystalEntity(world, from.x - 4, from.y - 1, from.z);
		world.spawnEntity(crystal);
		float health = behind.getHealth();
		r = Shooting.fireFrom(d, gun, Tuning.DRAGON, Hand.MAIN_HAND, from, way, 0);
		check.accept(r.struck().isEmpty() && !crystal.isRemoved() && behind.getHealth() == health, "an end crystal stops it and stays whole");
		for (int i = 0; i < 40; i++) Shooting.fireFrom(d, gun, Tuning.DRAGON, Hand.MAIN_HAND, guns.muzzle(t), d.getPos().subtract(from), 10);
		check.accept(d.getHealth() == whole, "it can't shoot itself");
		clear();
	}

	/** What whole bursts do to somebody who stands still in the open. */
	private void damage() {
		Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS}, netherite = {Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
		for (int far : new int[]{20, 40, 60}) {
			float[] got = new float[3];
			for (int i = 0; i < 3; i++) {
				EnderDragonEntity d = ready(far, 12);
				HuskEntity victim = Rigs.target(world, here, Direction.EAST, 1000);
				for (Item worn : i == 1 ? iron : i == 2 ? netherite : new Item[0]) {
					ItemStack stack = new ItemStack(worn);
					stack.set(net.minecraft.component.DataComponentTypes.UNBREAKABLE, new net.minecraft.component.type.UnbreakableComponent(false));
					victim.equipStack(victim.getPreferredEquipmentSlot(stack), stack);
				}
				victim.tick();
				victim.setPosition(here.getX() + 0.5, here.getY(), here.getZ() + 0.5);
				d.setTarget(victim);
				int bursts = 20, cycle = Tuning.DRAGON_SPIN + Tuning.DRAGON_BURST + Tuning.DRAGON_REST + Tuning.DRAGON_REST_MORE / 2;
				for (int t = 0; t < bursts * cycle; t++) DragonGuns.of(d).fight(List.of());
				got[i] = (1000 - victim.getHealth()) / bursts;
				clear();
			}
			Gunner.LOGGER.info("dragon: from {} blocks a burst does {} to nobody's armor, {} to iron, {} to netherite", far, got[0], got[1], got[2]);
			check.accept(got[2] > 0 && got[2] < 10, "netherite loses less than half its health to a burst from " + far + " blocks, got " + got[2]);
			check.accept(got[1] < 18 && got[1] > got[2], "iron lives through one from " + far + ", got " + got[1]);
			check.accept(far > 20 || got[1] > 6, "but three would kill it up close, got " + got[1]);
		}
	}
}
