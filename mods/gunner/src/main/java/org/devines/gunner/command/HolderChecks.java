package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.ai.brain.MemoryModuleType;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.IllagerEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PillagerEntity;
import net.minecraft.entity.passive.AllayEntity;
import net.minecraft.entity.projectile.thrown.SnowballEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gun;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.shoot.Shooting;

import java.util.List;
import java.util.function.BiConsumer;

/** The part of {@link Selftest} for those with guns who are no zombies or skeletons: pillagers, vexes, and the allays and golems that players arm. */
final class HolderChecks {
	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	HolderChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	void run() {
		floor(Blocks.SMOOTH_STONE);
		try {
			raiders();
			vexInWall();
			allay();
			golems();
			pattern();
			golemsFight();
		} finally {
			clear();
			floor(Blocks.AIR);
		}
	}

	private void clear() { for (Entity e : world.getOtherEntities(null, new Box(here).expand(80, 12, 12), e -> !e.isPlayer())) e.discard(); }

	private void floor(Block block) {
		for (BlockPos p : BlockPos.iterate(here.add(-3, -1, -6), here.add(26, -1, 6))) world.setBlockState(p, block.getDefaultState(), Block.NOTIFY_LISTENERS | Block.FORCE_STATE);
	}

	private List<ItemStack> items() { return world.getEntitiesByClass(ItemEntity.class, new Box(here).expand(80, 12, 12), e -> true).stream().map(ItemEntity::getStack).toList(); }

	/** One that a bullet hardly marks. */
	private <T extends MobEntity> T tough(EntityType<T> type, int distance, int side) {
		T m = Rigs.still(world, type, here.add(distance, 0, side), Direction.WEST);
		m.getAttributeInstance(net.minecraft.entity.attribute.EntityAttributes.MAX_HEALTH).setBaseValue(1000);
		m.setHealth(1000);
		return m;
	}

	private void raiders() {
		PillagerEntity pillager = (PillagerEntity) Rigs.mob(EntityType.PILLAGER, world, here, Direction.EAST);
		check.accept(pillager.getState() != IllagerEntity.State.CROSSBOW_HOLD || pillager.isHolding(Items.CROSSBOW), "a pillager without a gun is as ever");
		MobGuns.arm(pillager, Gun.ASSAULT_RIFLE);
		pillager.addBonusForWave(world, 7, false);
		check.accept(Gun.of(pillager.getMainHandStack()) == Gun.ASSAULT_RIFLE, "a raid's later waves leave a pillager its gun");
		check.accept(pillager.getState() == IllagerEntity.State.CROSSBOW_HOLD && !pillager.isLeftHanded(), "a pillager aims a gun as it does a crossbow");
		List<MobEntity> friends = List.of(tough(EntityType.VINDICATOR, 4, 0), tough(EntityType.WITCH, 6, 0), tough(EntityType.VEX, 8, 0), tough(EntityType.RAVAGER, 11, 0));
		HuskEntity victim = Rigs.target(world, here.add(15, 0, 0), Direction.WEST, 1000);
		Shooting.Result r = Shooting.fireAt(pillager, pillager.getMainHandStack(), victim, 0);
		check.accept(r.struck().size() == 1 && r.struck().getFirst().target() == victim && friends.stream().allMatch(f -> f.getHealth() == 1000), "a pillager shoots past its own, got " + r.struck());
		clear();
	}

	/** It must come out of a wall before it shoots. */
	private void vexInWall() {
		MobEntity vex = Rigs.mob(EntityType.VEX, world, here.add(2, 1, 0), Direction.EAST);
		MobGuns.arm(vex, Gun.PISTOL);
		HuskEntity victim = Rigs.target(world, here.add(8, 0, 0), Direction.WEST, 1000);
		vex.setTarget(victim);
		for (BlockPos p : BlockPos.iterate(here.add(1, 0, -1), here.add(3, 3, 1))) world.setBlockState(p, Blocks.STONE.getDefaultState(), Block.NOTIFY_LISTENERS);
		var goal = MobGuns.goal(vex);
		goal.start();
		for (int t = 0; t < 200; t++) { vex.getVisibilityCache().clear(); goal.tick(); }
		check.accept(victim.getHealth() == 1000, "a vex in a wall doesn't shoot");
		for (BlockPos p : BlockPos.iterate(here.add(1, 0, -1), here.add(3, 3, 1))) world.setBlockState(p, Blocks.AIR.getDefaultState(), Block.NOTIFY_LISTENERS);
		for (int t = 0; t < 200; t++) { vex.getVisibilityCache().clear(); goal.tick(); }
		check.accept(victim.getHealth() < 1000, "and does once it is out");
		clear();
	}

	/** A click with this in the main hand. */
	private ActionResult click(MobEntity mob, ItemStack with, boolean sneaking) {
		player.setStackInHand(Hand.MAIN_HAND, with);
		player.setSneaking(sneaking);
		try { return mob.interact(player, Hand.MAIN_HAND); } finally { player.setSneaking(false); }
	}

	/** One to tell from any other: worn, named, enchanted, silenced if it can be. */
	private ItemStack special(Gun gun) {
		ItemStack stack = Rigs.enchanted(world, gun, Enchantments.POWER, 2);
		stack.setDamage(37);
		stack.set(DataComponentTypes.CUSTOM_NAME, Text.literal("Marked"));
		if (gun.silenceable()) stack.set(org.devines.gunner.ModData.SILENCED, net.minecraft.util.Unit.INSTANCE);
		GunItem.setRounds(stack, 1);
		return stack;
	}

	private void allay() {
		AllayEntity allay = (AllayEntity) Rigs.mob(EntityType.ALLAY, world, here.add(0, 1, 0), Direction.EAST);
		ItemStack gun = special(Gun.PISTOL);
		click(allay, gun.copy(), false);
		check.accept(ItemStack.areEqual(allay.getMainHandStack(), gun) && player.getMainHandStack().isEmpty() && allay.getBrain().getOptionalRegisteredMemory(MemoryModuleType.LIKED_PLAYER).filter(player.getUuid()::equals).isPresent(), "an allay takes a gun and likes who gave it");
		HuskEntity idle = Rigs.target(world, here.add(5, 0, 2), Direction.WEST, 1000), after = Rigs.target(world, here.add(9, 0, 0), Direction.WEST, 1000);
		MobEntity villager = tough(EntityType.VILLAGER, 4, 0), golem = tough(EntityType.IRON_GOLEM, 6, 0), pig = tough(EntityType.PIG, 3, -2);
		allay.getVisibilityCache().clear();
		check.accept(MobGuns.enemy(allay, player) == null, "it leaves a monster alone that leaves its player alone, got " + MobGuns.enemy(allay, player));
		after.setTarget(player);
		check.accept(MobGuns.enemy(allay, player) == after, "and shoots one that is after its player, got " + MobGuns.enemy(allay, player));
		after.setTarget(null);
		pig.setAttacker(player);
		check.accept(MobGuns.enemy(allay, player) == null, "never an animal that its player hit");
		after.setAttacker(player);
		check.accept(MobGuns.enemy(allay, player) == after, "but a monster that its player hit");
		allay.setTarget(after);
		for (int i = 0; i < 20; i++) Shooting.fireAt(allay, allay.getMainHandStack(), after, 8);
		Shooting.Result r = Shooting.fireAt(allay, allay.getMainHandStack(), after, 0);
		check.accept(r.struck().size() == 1 && after.getHealth() < 1000 && villager.getHealth() == 1000 && golem.getHealth() == 1000 && pig.getHealth() == 1000 && idle.getHealth() == 1000, "its bullets go past villagers, golems, animals and idle monsters, got " + r.struck());
		check.accept(ItemStack.areEqual(allay.getMainHandStack(), gun), "and cost its gun nothing");
		float before = after.getHealth();
		var goal = MobGuns.goal(allay);
		goal.start();
		for (int t = 0; t < 400; t++) { allay.getVisibilityCache().clear(); goal.tick(); }
		float done = (before - after.getHealth()) / 20;
		check.accept(done > 1 && done < 6, "an allay with a pistol does 1 to 6 damage a second, got " + done);
		check.accept(click(allay, ItemStack.EMPTY, false).isAccepted() && allay.getMainHandStack().isEmpty() && items().isEmpty() && ItemStack.areEqual(player.getMainHandStack(), gun), "an empty hand takes the gun back, as it was, got " + player.getMainHandStack());
		click(allay, gun.copy(), false);
		for (Entity e : List.of(idle, after, villager, golem, pig)) e.discard();
		allay.damage(world, world.getDamageSources().lava(), 10_000); // its own player can't hurt it
		check.accept(items().size() == 1 && ItemStack.areEqual(items().getFirst(), gun), "a dead allay leaves the gun as it was given, got " + items());
		clear();
	}

	private void golems() {
		for (EntityType<? extends MobEntity> type : List.of(EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM)) for (Gun gun : Gun.values()) {
			boolean fits = type == EntityType.SNOW_GOLEM ? gun == Gun.SMG : gun == Gun.SHOTGUN || gun == Gun.CLIP_SHOTGUN || gun == Gun.JUDGE_SHOTGUN;
			MobEntity golem = Rigs.still(world, type, here.add(3, 0, 0), Direction.WEST);
			ItemStack given = special(gun);
			ActionResult result = click(golem, given.copy(), false);
			if (!fits) {
				check.accept(!result.isAccepted() && golem.getMainHandStack().isEmpty() && ItemStack.areEqual(player.getMainHandStack(), given), type + " takes no " + gun.id);
				golem.discard();
				continue;
			}
			check.accept(result.isAccepted() && player.getMainHandStack().isEmpty() && ItemStack.areEqual(golem.getMainHandStack(), given), type + " takes a " + gun.id);
			check.accept(!click(golem, GunItem.loaded(gun), false).isAccepted() && !player.getMainHandStack().isEmpty(), type + " takes only one");
			check.accept(!click(golem, ItemStack.EMPTY, false).isAccepted() && !golem.getMainHandStack().isEmpty(), type + " keeps it unless you sneak");
			check.accept(click(golem, ItemStack.EMPTY, true).isAccepted() && golem.getMainHandStack().isEmpty() && ItemStack.areEqual(player.getMainHandStack(), given), type + " gives its " + gun.id + " back as it was");
			player.getAbilities().creativeMode = true;
			try { click(golem, given.copy(), false); } finally { player.getAbilities().creativeMode = false; }
			check.accept(!player.getMainHandStack().isEmpty() && ItemStack.areEqual(golem.getMainHandStack(), given), "a creative player keeps the gun and " + type + " has it");
			NbtCompound nbt = golem.writeNbt(new NbtCompound());
			golem.discard();
			MobEntity again = type.create(world, SpawnReason.COMMAND);
			again.readNbt(nbt);
			again.setUuid(java.util.UUID.nameUUIDFromBytes((type + gun.id).getBytes()));
			world.spawnEntity(again);
			again.damage(world, world.getDamageSources().lava(), 10_000);
			check.accept(items().stream().filter(s -> ItemStack.areEqual(s, given)).count() == 1, type + " drops its " + gun.id + " as it was given, after a restart and killed by nobody, got " + items());
			clear();
		}
		MobEntity iron = Rigs.still(world, EntityType.IRON_GOLEM, here.add(3, 0, 0), Direction.WEST), snow = Rigs.still(world, EntityType.SNOW_GOLEM, here.add(5, 0, 0), Direction.WEST);
		click(iron, GunItem.loaded(Gun.SHOTGUN), false);
		click(snow, GunItem.loaded(Gun.SMG), false);
		iron.setHealth(50);
		check.accept(click(iron, new ItemStack(Items.IRON_INGOT), false).isAccepted() && iron.getHealth() == 75, "an iron golem with a gun is still mended, got " + iron.getHealth());
		check.accept(click(snow, new ItemStack(Items.SHEARS), false).isAccepted() && !((net.minecraft.entity.passive.SnowGolemEntity) snow).hasPumpkin(), "a snow golem with a gun is still sheared");
		clear();
	}

	/** Nine pellets wide apart, with friends all about the one they are meant for. */
	private void pattern() {
		for (EntityType<? extends MobEntity> type : List.of(EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM)) {
			MobEntity golem = Rigs.still(world, type, here, Direction.EAST);
			click(golem, GunItem.loaded(type == EntityType.IRON_GOLEM ? Gun.SHOTGUN : Gun.SMG), false);
			MobEntity villager = tough(EntityType.VILLAGER, 5, 0), other = tough(EntityType.IRON_GOLEM, 7, 0), wolf = tough(EntityType.WOLF, 6, 1);
			HuskEntity victim = Rigs.target(world, here.add(10, 0, 0), Direction.WEST, 1000);
			golem.setTarget(victim);
			player.refreshPositionAndAngles(here.getX() + 4.5, here.getY(), here.getZ() + 0.5, -90, 0);
			float health = player.getHealth();
			boolean only = true;
			for (int i = 0; i < 30; i++) only &= Shooting.fireAt(golem, golem.getMainHandStack(), victim, 10).struck().stream().allMatch(s -> s.target() == victim);
			check.accept(only && victim.getHealth() < 1000 && player.getHealth() == health && villager.getHealth() == 1000 && other.getHealth() == 1000 && wolf.getHealth() == 1000, type + " hits neither villagers, players, golems nor pets");
			clear();
		}
		player.refreshPositionAndAngles(here.getX() + 0.5, here.getY(), here.getZ() + 0.5, -90, 0);
	}

	private void golemsFight() {
		for (EntityType<? extends MobEntity> type : List.of(EntityType.IRON_GOLEM, EntityType.SNOW_GOLEM)) {
			MobEntity golem = Rigs.mob(type, world, here, Direction.EAST);
			click(golem, GunItem.loaded(type == EntityType.IRON_GOLEM ? Gun.SHOTGUN : Gun.SMG), false);
			HuskEntity victim = Rigs.target(world, here.add(9, 0, 0), Direction.WEST, 1000);
			int snowballs = 0;
			double nearest = 99;
			for (int t = 0; t < 400; t++) {
				if (golem.getTarget() == null) golem.setTarget(victim);
				golem.tick();
				nearest = Math.min(nearest, golem.distanceTo(victim));
				snowballs += world.getEntitiesByClass(SnowballEntity.class, new Box(here).expand(40, 12, 12), e -> true).size();
			}
			check.accept(victim.getHealth() < 1000 && nearest > 2.5 && snowballs == 0, type + " shoots from a distance, and throws nothing, got " + (1000 - victim.getHealth()) + " damage from " + nearest + " blocks, " + snowballs + " snowballs");
			clear();
		}
		MobEntity golem = Rigs.mob(EntityType.IRON_GOLEM, world, here, Direction.EAST);
		click(golem, GunItem.loaded(Gun.SHOTGUN), false);
		HuskEntity close = Rigs.target(world, here.add(2, 0, 0), Direction.WEST, 1000);
		golem.setTarget(close);
		golem.setOnGround(true); // vanilla's goal looks for a way once a second, and no time passes here
		boolean punched = false;
		for (int t = 0; t < 60 && !punched; t++) {
			golem.tick();
			LivingEntity by = close.getAttacker();
			punched = by == golem && close.getRecentDamageSource() != null && close.getRecentDamageSource().isDirect();
		}
		check.accept(punched, "an iron golem punches whoever is close, last hurt by " + close.getRecentDamageSource());
		clear();
	}
}
