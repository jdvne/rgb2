package org.devines.gunner;

import net.minecraft.item.Item;

/** What guns fire. Similar guns share a kind. */
public enum Ammo {
	/** Pistol, submachine gun, revolver. */
	PISTOL("pistol_round"),
	/** Assault rifle, AK rifle, light machine gun. */
	RIFLE("rifle_round"),
	/** Sniper and hunting rifle. */
	HEAVY("heavy_round"),
	/** All shotguns. */
	SHELL("shotgun_shell");

	public final String id;

	Ammo(String id) { this.id = id; }

	public Item item() { return ModItems.AMMO.get(this); }
}
