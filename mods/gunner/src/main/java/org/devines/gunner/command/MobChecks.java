package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.ZombieEntity;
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
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import org.devines.gunner.Arsenal;
import org.devines.gunner.Gun;
import org.devines.gunner.ModData;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.GunGoal;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.shoot.Shooting;
import org.devines.gunner.wave.Waves;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for mobs with guns. */
final class MobChecks {
	static final List<EntityType<? extends MobEntity>> KINDS = List.of(EntityType.ZOMBIE, EntityType.HUSK, EntityType.ZOMBIE_VILLAGER, EntityType.DROWNED, EntityType.ZOMBIFIED_PIGLIN, EntityType.PIGLIN,
		EntityType.SKELETON, EntityType.STRAY, EntityType.BOGGED, EntityType.WITHER_SKELETON, EntityType.PILLAGER, EntityType.VEX);

	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	MobChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	private void clear() { for (Entity e : world.getOtherEntities(null, new Box(here).expand(80, 12, 12), e -> !e.isPlayer())) e.discard(); }

	private void floor(int length, Block block) {
		for (BlockPos p : BlockPos.iterate(here.add(-3, -1, -6), here.add(length, -1, 6))) world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	/** So that nobody steps off the floor. */
	private void fence(Block block) {
		for (BlockPos p : BlockPos.iterate(here.add(-3, 0, -6), here.add(26, 2, 6)))
			if (p.getX() == here.getX() - 3 || p.getX() == here.getX() + 26 || Math.abs(p.getZ() - here.getZ()) == 6) world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private List<ItemStack> items() { return world.getEntitiesByClass(ItemEntity.class, new Box(here).expand(80, 12, 12), e -> true).stream().map(ItemEntity::getStack).toList(); }

	/** Who spawns with what, and what is left of it when they die. */
	void armed() {
		Long own = player.getAttached(ModData.ARMED_SINCE);
		try {
			Arsenal.forget(player);
			Random random = Random.create(85);
			for (var type : KINDS) {
				MobEntity mob = (MobEntity) type.create(world, SpawnReason.COMMAND);
				if (mob instanceof ZombieEntity z) z.setBaby(false);
				Arsenal.forget(player);
				int before = 0, after = 0, rolls = 20_000;
				for (int i = 0; i < 2_000; i++) if (MobGuns.maybeArm(mob, player, random) || MobGuns.maybeArm(mob, null, random)) before++;
				player.setAttached(ModData.ARMED_SINCE, 0L);
				Set<Gun> guns = EnumSet.noneOf(Gun.class);
				for (int i = 0; i < rolls; i++) if (MobGuns.maybeArm(mob, player, random)) { after++; guns.add(Gun.of(mob.getMainHandStack())); }
				check.accept(before == 0, type + " has no gun before the player has had one, got " + before);
				check.accept(Math.abs(after - rolls * 0.01) < 60, "one " + type + " in 100 has a gun after that, got " + after + " of " + rolls);
				check.accept(guns.equals(EnumSet.copyOf(MobGuns.suiting(type))), type + " has the guns that suit it, got " + guns);
			}
			ZombieEntity baby = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
			baby.setBaby(true);
			int armed = 0;
			for (int i = 0; i < 5_000; i++) if (MobGuns.maybeArm(baby, player, random) || MobGuns.maybeArm(EntityType.CREEPER.create(world, SpawnReason.COMMAND), player, random)) armed++;
			check.accept(armed == 0, "no baby and no creeper has a gun");
		} finally { player.setAttached(ModData.ARMED_SINCE, own); }

		floor(6, Blocks.GLASS);
		HuskEntity husk = Rigs.target(world, here.add(3, 0, 0), Direction.WEST, 20);
		int dropped = 0, rolls = 10_000;
		for (int i = 0; i < rolls; i++) {
			MobGuns.arm(husk, Gun.PISTOL);
			MobGuns.died(husk, 0, true);
			if (husk.getMainHandStack().isEmpty()) dropped++;
		}
		check.accept(dropped > 60 && dropped < 145, "one gun in 100 is dropped, got " + dropped + " of " + rolls);
		check.accept(items().size() == dropped && items().stream().allMatch(s -> Gun.of(s) == Gun.PISTOL && s.getMaxDamage() - s.getDamage() <= s.getMaxDamage() * 0.1 && s.getDamage() < s.getMaxDamage()), "with less than a tenth of it left");
		clear();
		// through vanilla's own code: a mob's own gun hardly ever, one it picked up always, as it was
		ItemStack sword = Rigs.enchanted(world, Gun.PISTOL, net.minecraft.enchantment.Enchantments.POWER, 1), looting = new ItemStack(Items.DIAMOND_SWORD);
		looting.addEnchantment(world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT).getOrThrow(net.minecraft.enchantment.Enchantments.LOOTING), 3);
		player.setStackInHand(Hand.MAIN_HAND, looting);
		for (int i = 0; i < 200; i++) {
			HuskEntity h = Rigs.target(world, here.add(3, 0, 0), Direction.WEST, 20);
			MobGuns.arm(h, Gun.PISTOL);
			kill(h);
		}
		long kept = items().stream().filter(s -> Gun.of(s) != null).count();
		check.accept(kept <= 8, "Looting III makes no difference, got " + kept + " guns of 200");
		clear();
		for (int i = 0; i < 20; i++) {
			HuskEntity h = Rigs.target(world, here.add(3, 0, 0), Direction.WEST, 20);
			h.setCanPickUpLoot(true);
			h.tryEquip(world, sword.copy());
			kill(h);
		}
		check.accept(items().stream().filter(s -> ItemStack.areEqual(s, sword)).count() == 20, "a gun a mob picked up always drops, as it was, got " + items());
		clear();

		HuskEntity h = Rigs.target(world, here.add(3, 0, 0), Direction.WEST, 20);
		for (Item worse : List.of(Items.NETHERITE_SWORD, Items.NETHERITE_AXE, Items.BOW, Items.CROSSBOW, Items.TRIDENT)) {
			h.equipStack(EquipmentSlot.MAINHAND, new ItemStack(worse));
			ItemStack broken = GunItem.loaded(Gun.PISTOL);
			broken.setDamage(broken.getMaxDamage() - 1);
			check.accept(h.tryEquip(world, broken).getCount() == 1 && Gun.of(h.getMainHandStack()) == Gun.PISTOL, "a mob leaves " + worse + " for the worst gun");
			h.tryEquip(world, new ItemStack(worse));
			check.accept(Gun.of(h.getMainHandStack()) == Gun.PISTOL, "but never a gun for " + worse);
		}
		MobEntity piglin = Rigs.mob(EntityType.PIGLIN, world, here.add(3, 0, 0), Direction.WEST);
		piglin.setCanPickUpLoot(true);
		piglin.equipStack(EquipmentSlot.MAINHAND, new ItemStack(Items.GOLDEN_SWORD));
		check.accept(piglin.canGather(world, GunItem.loaded(Gun.PISTOL)) && !piglin.tryEquip(world, GunItem.loaded(Gun.PISTOL)).isEmpty() && Gun.of(piglin.getMainHandStack()) == Gun.PISTOL, "a piglin leaves even gold for a gun");
		clear();
		floor(6, Blocks.AIR);
	}

	private void kill(MobEntity mob) { mob.damage(world, world.getDamageSources().playerAttack(player), 10_000); }

	/** Each kind uses its gun on its own: after taking aim, from a distance. */
	void fights() {
		Difficulty was = world.getDifficulty();
		try {
			world.getServer().setDifficulty(Difficulty.NORMAL, true);
			floor(26, Blocks.SMOOTH_STONE);
			for (var type : KINDS) for (Gun gun : MobGuns.suiting(type)) {
				MobEntity mob = Rigs.mob(type, world, here, Direction.EAST);
				MobGuns.arm(mob, gun);
				// piglins fight wither skeletons of their own accord, and their minds take no orders
				MobEntity victim = type == EntityType.PIGLIN ? Rigs.mob(EntityType.WITHER_SKELETON, world, here.add(14, 0, 0), Direction.WEST) : Rigs.target(world, here.add(14, 0, 0), Direction.WEST, 1000);
				victim.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH).setBaseValue(1000);
				victim.setHealth(1000);
				victim.setAiDisabled(true);
				mob.setTarget(victim);
				int first = -1;
				double nearest = 99;
				for (int t = 0; t < 400 || first < 0 && t < 1_200; t++) { // a hunting rifle may miss a few times
					mob.tick();
					if (type != EntityType.PIGLIN && mob.getTarget() == null) mob.setTarget(victim);
					nearest = Math.min(nearest, mob.distanceTo(victim));
					victim.setVelocity(Vec3d.ZERO);
					if (first < 0 && victim.getHealth() < 1000) first = t;
				}
				float done = 1000 - victim.getHealth();
				check.accept(first + 1 >= gun.use.aim() && done > gun.stats.damage(), type + " shoots with its " + gun.id + ", after taking aim for " + gun.use.aim() + " ticks, got " + done + " from tick " + first);
				check.accept(nearest > 2.5, type + " keeps its distance with a " + gun.id + ", got " + nearest);
				clear();
			}
			aim();
		} finally {
			floor(26, Blocks.AIR);
			world.getServer().setDifficulty(was, true);
		}
		check.accept(Shooting.softened(Gun.SNIPER_RIFLE.stats.damage() * 3) == 10 && Shooting.softened(9 * 2.5f) == 10 && Shooting.softened(5) == 2.5f, "a mob's shot does half to a player, and never more than 10");
		for (Gun g : Gun.values()) check.accept(g.use.keep() < g.use.reach() && Tuning.mobAim(g, Difficulty.HARD) >= 10 && Tuning.mobSpread(g, Difficulty.EASY, true) > Tuning.mobSpread(g, Difficulty.HARD, true), g.id + " gives at least half a second's warning, and is fired better on Hard");
	}

	private void aim() {
		MobEntity skeleton = Rigs.mob(EntityType.SKELETON, world, here, Direction.EAST);
		MobGuns.arm(skeleton, Gun.SNIPER_RIFLE);
		HuskEntity victim = Rigs.target(world, here.add(20, 0, 0), Direction.WEST, 1000);
		skeleton.setTarget(victim);
		GunGoal goal = new GunGoal(skeleton, () -> false, true);
		for (int y = 0; y < 3; y++) for (int z = -2; z <= 2; z++) world.setBlockState(here.add(10, y, z), Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		goal.start();
		for (int t = 0; t < 200; t++) { skeleton.getVisibilityCache().clear(); goal.tick(); }
		check.accept(victim.getHealth() == 1000, "nobody shoots at a wall");
		for (int y = 0; y < 3; y++) for (int z = -2; z <= 2; z++) world.setBlockState(here.add(10, y, z), Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		int still = 0, moving = 0;
		for (int i = 0; i < 20; i++) {
			still += hits(goal, skeleton, victim, 0);
			moving += hits(goal, skeleton, victim, 0.28); // as fast as a player sprints
		}
		check.accept(still >= 14 && moving <= still / 2, "a sniper hits whoever stands still and mostly misses whoever runs across, got " + still + " and " + moving + " of 20");
		clear();
	}

	/** Whether its next shot hits. */
	private int hits(GunGoal goal, MobEntity shooter, HuskEntity victim, double speed) {
		victim.setHealth(1000);
		victim.setPosition(here.getX() + 20.5, here.getY(), here.getZ() + 0.5);
		goal.start();
		int aim = Tuning.mobAim(Gun.SNIPER_RIFLE, world.getDifficulty());
		for (int t = 0; t < aim + 9; t++) {
			victim.setPosition(here.getX() + 20.5, here.getY(), here.getZ() + 0.5 + (t - 25) * speed);
			shooter.getVisibilityCache().clear();
			goal.tick();
			if (victim.getHealth() < 1000) return 1;
		}
		return 0;
	}

	void doglins() {
		floor(26, Blocks.SMOOTH_STONE);
		long time = world.getTimeOfDay();
		try {
			Set<Gun> guns = EnumSet.noneOf(Gun.class);
			Set<Integer> outfits = new TreeSet<>();
			player.setStackInHand(Hand.MAIN_HAND, ItemStack.EMPTY);
			for (int i = 0; i < 120; i++) {
				Doglin d = Rigs.doglin(world, here.add(3, 0, 0), Direction.WEST);
				Gun gun = Gun.of(d.getMainHandStack());
				if (gun == null) { check.accept(false, "a Doglin always has a gun"); continue; }
				guns.add(gun);
				outfits.add(d.outfit());
				if (i == 0) check.accept(d.getMaxHealth() == 20 && d.getHealth() == 20, "a Doglin has a player's 20 health");
				kill(d);
				ItemStack ammo = items().stream().filter(s -> s.isOf(gun.ammo.item())).findFirst().orElse(ItemStack.EMPTY);
				check.accept(ammo.getCount() >= 3, "it drops some of what its " + gun.id + " fires, got " + items());
				clear();
			}
			check.accept(guns.size() == Gun.values().length && outfits.size() == Doglin.OUTFITS, "Doglins have all guns and outfits among them, got " + guns + " and " + outfits);

			Doglin d = Rigs.doglin(world, here.add(3, 0, 0), Direction.WEST);
			int dropped = 0;
			for (int i = 0; i < 3_000; i++) {
				MobGuns.arm(d, Gun.AK_RIFLE);
				MobGuns.died(d, 0, true);
				if (d.getMainHandStack().isEmpty()) dropped++;
			}
			check.accept(dropped > 240 && dropped < 365, "a Doglin drops its gun one time in ten, got " + dropped + " of 3000");
			check.accept(items().stream().allMatch(s -> s.getDamage() >= s.getMaxDamage() * 0.24 && s.getDamage() <= s.getMaxDamage() * 0.76), "with a quarter to three quarters of it left");
			clear();

			Doglin a = Rigs.doglin(world, here.add(3, 0, 0), Direction.EAST), b = Rigs.doglin(world, here.add(6, 0, 0), Direction.EAST);
			HuskEntity behind = Rigs.target(world, here.add(9, 0, 0), Direction.WEST, 1000);
			Shooting.Result r = Shooting.fireAt(a, GunItem.loaded(Gun.AK_RIFLE), behind, 0);
			check.accept(b.getHealth() == 20 && r.struck().size() == 1 && r.struck().getFirst().target() == behind, "a Doglin shoots past another, got " + r.struck());
			a.setOutfit(2);
			a.setPost(here, true);
			a.hunt(player.getUuid(), 4);
			NbtCompound nbt = a.writeNbt(new NbtCompound());
			clear();
			Doglin again = ModMobs.DOGLIN.create(world, SpawnReason.COMMAND);
			again.readNbt(nbt);
			check.accept(again.outfit() == 2 && here.equals(again.post()) && again.wave() == 4 && player.getUuid().equals(again.quarry()) && Gun.of(again.getMainHandStack()) != null && again.isPersistent(), "a Doglin is the same after it was saved");

			Waves.Clock was = Waves.clock(player);
			Waves.set(player, new Waves.Clock(6, 0));
			again.lookBack(player);
			boolean kept = again.isPersistent();
			Waves.set(player, new Waves.Clock(7, 0));
			again.lookBack(player);
			check.accept(kept && !again.isPersistent(), "one from a wave stays until three more have come");
			Waves.set(player, was);

			// by themselves, and they win
			for (EntityType<? extends MobEntity> type : List.of(EntityType.SKELETON, EntityType.WITHER_SKELETON)) {
				Doglin dog = Rigs.doglin(world, here, Direction.EAST);
				MobGuns.arm(dog, Gun.AK_RIFLE);
				MobEntity foe = Rigs.mob(type, world, here.add(16, 0, 0), Direction.WEST);
				int t = 0;
				fence(Blocks.GLASS);
				for (; t < 600 && foe.isAlive() && dog.isAlive(); t++) { dog.tick(); foe.tick(); }
				check.accept(!foe.isAlive() && dog.isAlive(), "a Doglin finds and kills a " + type + ", after " + t + " ticks, " + dog.getHealth() + " at " + dog.getPos() + " and " + foe.getHealth() + " at " + foe.getPos() + ", " + dog.getTarget());
				clear();
			}

			BlockPos spot = here.add(10, 0, 0);
			Random random = Random.create(1);
			world.setTimeOfDay(6_000);
			check.accept(Doglin.canSpawn(ModMobs.DOGLIN, world, SpawnReason.NATURAL, spot, random), "more turn up by day");
			for (int i = 0; i < Tuning.OUTPOST_MOST; i++) Rigs.doglin(world, here.add(i, 0, 3), Direction.EAST);
			check.accept(!Doglin.canSpawn(ModMobs.DOGLIN, world, SpawnReason.NATURAL, spot, random), "but not when there are " + Tuning.OUTPOST_MOST);
			clear();
			world.setTimeOfDay(18_000);
			check.accept(!Doglin.canSpawn(ModMobs.DOGLIN, world, SpawnReason.NATURAL, spot, random), "nor by night");
		} finally {
			fence(Blocks.AIR);
			world.setTimeOfDay(time);
			clear();
			floor(26, Blocks.AIR);
		}
	}
}
