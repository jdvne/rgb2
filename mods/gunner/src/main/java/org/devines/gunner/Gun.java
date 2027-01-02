package org.devines.gunner;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.devines.gunner.item.GunItem;
import org.jetbrains.annotations.Nullable;

/** The guns. What each does is in {@link Tuning}. New ones go at the end: the order is sent to clients. */
public enum Gun {
	PISTOL("pistol", Ammo.PISTOL, Tuning.PISTOL, Tuning.PISTOL_USE, Hold.ONE_HAND),
	SMG("submachine_gun", Ammo.PISTOL, Tuning.SMG, Tuning.SMG_USE, Hold.TWO_HANDS),
	ASSAULT_RIFLE("assault_rifle", Ammo.RIFLE, Tuning.ASSAULT_RIFLE, Tuning.ASSAULT_RIFLE_USE, Hold.TWO_HANDS),
	SNIPER_RIFLE("sniper_rifle", Ammo.HEAVY, Tuning.SNIPER_RIFLE, Tuning.SNIPER_RIFLE_USE, Hold.TWO_HANDS),
	HUNTING_RIFLE("hunting_rifle", Ammo.HEAVY, Tuning.HUNTING_RIFLE, Tuning.HUNTING_RIFLE_USE, Hold.TWO_HANDS),
	SHOTGUN("shotgun", Ammo.SHELL, Tuning.SHOTGUN, Tuning.SHOTGUN_USE, Hold.TWO_HANDS),
	AK_RIFLE("ak_rifle", Ammo.RIFLE, Tuning.AK_RIFLE, Tuning.AK_RIFLE_USE, Hold.TWO_HANDS),
	CLIP_SHOTGUN("clip_shotgun", Ammo.SHELL, Tuning.CLIP_SHOTGUN, Tuning.CLIP_SHOTGUN_USE, Hold.TWO_HANDS),
	JUDGE_SHOTGUN("judge_shotgun", Ammo.SHELL, Tuning.JUDGE_SHOTGUN, Tuning.JUDGE_SHOTGUN_USE, Hold.ONE_HAND),
	LIGHT_MACHINE_GUN("light_machine_gun", Ammo.RIFLE, Tuning.LIGHT_MACHINE_GUN, Tuning.LIGHT_MACHINE_GUN_USE, Hold.TWO_HANDS),
	REVOLVER("revolver", Ammo.PISTOL, Tuning.REVOLVER, Tuning.REVOLVER_USE, Hold.ONE_HAND);

	/** One-handed guns can be fired as a pair, one in each hand. */
	public enum Hold { ONE_HAND, TWO_HANDS }

	public final String id;
	public final Ammo ammo;
	public final Tuning.Stats stats;
	/** How mobs fight with it. */
	public final Tuning.Use use;
	public final Hold hold;

	Gun(String id, Ammo ammo, Tuning.Stats stats, Tuning.Use use, Hold hold) {
		this.id = id;
		this.ammo = ammo;
		this.stats = stats;
		this.use = use;
		this.hold = hold;
	}

	public Item item() { return ModItems.GUNS.get(this); }

	/** Has a scope: charges while scoped, and can hit heads. */
	public boolean scoped() { return this == SNIPER_RIFLE; }

	/** A revolver's bang comes out between its cylinder and barrel, where no silencer helps. */
	public boolean silenceable() { return this != REVOLVER && this != JUDGE_SHOTGUN; }

	@Nullable public static Gun of(ItemStack stack) { return stack.getItem() instanceof GunItem item ? item.gun : null; }
}
