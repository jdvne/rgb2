package org.devines.gunner.mob;

import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Util;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.ServerWorldAccess;
import org.devines.gunner.Arsenal;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** Which mobs have guns, and what becomes of those. How they fight is {@link GunGoal}; that they can, the mixins on vanilla's mobs. */
public final class MobGuns {
	/** What suits a mob; empty for one that never spawns with a gun. */
	public static List<Gun> suiting(EntityType<?> type) {
		if (type == EntityType.SKELETON || type == EntityType.STRAY || type == EntityType.BOGGED) return List.of(Gun.SNIPER_RIFLE, Gun.HUNTING_RIFLE);
		if (type == EntityType.WITHER_SKELETON) return List.of(Gun.AK_RIFLE, Gun.SHOTGUN);
		if (type == EntityType.ZOMBIE || type == EntityType.ZOMBIE_VILLAGER || type == EntityType.HUSK) return List.of(Gun.PISTOL, Gun.REVOLVER, Gun.SHOTGUN);
		if (type == EntityType.DROWNED) return List.of(Gun.PISTOL, Gun.JUDGE_SHOTGUN);
		if (type == EntityType.PIGLIN) return List.of(Gun.AK_RIFLE, Gun.SMG, Gun.CLIP_SHOTGUN);
		if (type == EntityType.ZOMBIFIED_PIGLIN) return List.of(Gun.AK_RIFLE, Gun.REVOLVER, Gun.SHOTGUN);
		return List.of();
	}

	/** At the end of vanilla's own outfitting. Not in world generation, which runs on other threads and has no nearest player. */
	public static void spawned(MobEntity mob, ServerWorldAccess world, SpawnReason reason) {
		if (!Gunner.enabled() || reason == SpawnReason.CONVERSION || !(world instanceof ServerWorld w)) return;
		maybeArm(mob, w.getClosestPlayer(mob, -1), w.getRandom());
	}

	/** One in a hundred, if the nearest player has had a gun. Babies never. */
	public static boolean maybeArm(MobEntity mob, @Nullable PlayerEntity nearest, Random random) {
		if (nearest == null || !Arsenal.hasHadGun(nearest) || mob.isBaby() || random.nextFloat() >= Tuning.MOB_GUN) return false;
		List<Gun> guns = suiting(mob.getType());
		if (guns.isEmpty()) return false;
		arm(mob, Util.getRandom(guns, random));
		return true;
	}

	/** Gives a mob a gun of its own. The chance of 0 is for vanilla, which then neither drops it nor leaves it lying when the mob finds a better one; {@link #died} does the dropping. */
	public static void arm(MobEntity mob, Gun gun) {
		mob.equipStack(EquipmentSlot.MAINHAND, GunItem.loaded(gun));
		mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
	}

	/**
	 * Before vanilla drops a dead mob's equipment. A gun it picked up (chance over 1) is vanilla's, which always drops it as it was. Its own gun drops by our odds,
	 * whatever Looting or the chance on the mob say.
	 */
	public static void died(MobEntity mob, float chance, boolean byPlayer) {
		ItemStack gun = mob.getMainHandStack();
		if (Gun.of(gun) == null || chance > 1) return;
		mob.setEquipmentDropChance(EquipmentSlot.MAINHAND, 0);
		boolean doglin = mob instanceof Doglin;
		Random random = mob.getRandom();
		if (!byPlayer || random.nextFloat() >= (doglin ? Tuning.DOGLIN_GUN_DROP : Tuning.MOB_GUN_DROP)) return;
		ItemStack dropped = gun.copy();
		float left = doglin ? Tuning.DOGLIN_GUN_LEAST + random.nextFloat() * (Tuning.DOGLIN_GUN_MOST - Tuning.DOGLIN_GUN_LEAST) : random.nextFloat() * Tuning.MOB_GUN_LEFT;
		dropped.setDamage(dropped.getMaxDamage() - Math.max(1, (int) (dropped.getMaxDamage() * left)));
		GunItem.setRounds(dropped, random.nextInt(Gun.of(dropped).stats.magazine() + 1));
		mob.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		mob.dropStack((ServerWorld) mob.getWorld(), dropped);
	}

	/** Any gun before any other weapon. Null where vanilla should decide: between two guns, or between none. */
	@Nullable public static Boolean prefers(ItemStack found, ItemStack held, EquipmentSlot slot) {
		if (slot != EquipmentSlot.MAINHAND || !Gunner.enabled()) return null;
		boolean a = Gun.of(found) != null, b = Gun.of(held) != null;
		return a == b ? null : a;
	}

	/** Lets one of vanilla's mobs use guns. */
	public static GunGoal goal(MobEntity mob) { return new GunGoal(mob, () -> !(mob instanceof PiglinEntity), !(mob instanceof PiglinEntity)); }

	/** Before a zombie's fists, and where a skeleton's bow is. */
	public static int priority(MobEntity mob) { return mob instanceof ZombieEntity ? 1 : 4; }

	private MobGuns() {}
}
