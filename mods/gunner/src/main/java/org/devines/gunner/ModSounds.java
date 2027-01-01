package org.devines.gunner;

import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.SoundEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** The sounds are made by {@code tools/gen_gunner_sounds.py}. */
public final class ModSounds {
	/** A shot up close; one with a silencer; either kind of gun far away. */
	public static final Map<Gun, RegistryEntry<SoundEvent>> SHOT = shots();
	public static final RegistryEntry<SoundEvent> SILENCED = sound("shot.silenced"), DISTANT = sound("shot.distant"), DISTANT_HEAVY = sound("shot.distant_heavy");
	public static final RegistryEntry<SoundEvent> EMPTY = sound("gun.empty"), RELOAD = sound("gun.reload"), LOADED = sound("gun.loaded"), ROUND_IN = sound("gun.round_in"), CHARGED = sound("gun.charged");
	/** Only the shooter hears these. */
	public static final RegistryEntry<SoundEvent> HIT = sound("hit"), HEADSHOT = sound("headshot");
	public static final RegistryEntry<SoundEvent> THROW = sound("grenade.throw"), BOUNCE = sound("grenade.bounce");

	/** Vanilla's wolf, deeper: made in sounds.json. */
	public static final SoundEvent DOGLIN_AMBIENT = doglin("ambient"), DOGLIN_BARK = doglin("bark"), DOGLIN_HOWL = doglin("howl"), DOGLIN_HURT = doglin("hurt"), DOGLIN_DEATH = doglin("death");

	private static SoundEvent doglin(String name) { return sound("entity.doglin." + name).value(); }

	private static Map<Gun, RegistryEntry<SoundEvent>> shots() {
		Map<Gun, RegistryEntry<SoundEvent>> out = new EnumMap<>(Gun.class);
		for (Gun g : Gun.values()) out.put(g, sound("shot." + g.id));
		return Collections.unmodifiableMap(out);
	}

	private static RegistryEntry<SoundEvent> sound(String name) { return Registry.registerReference(Registries.SOUND_EVENT, Gunner.id(name), SoundEvent.of(Gunner.id(name))); }

	/** How far off this gun is heard. */
	public static int heard(Gun gun, boolean silenced) { return silenced ? Tuning.SILENCED_HEARD : gun.stats.heard(); }

	/** What somebody this far from a shot hears; null if nothing. */
	@Nullable public static RegistryEntry<SoundEvent> shotFrom(Gun gun, boolean silenced, double distance) {
		int heard = heard(gun, silenced);
		if (distance > heard) return null;
		if (silenced) return SILENCED;
		if (distance <= heard * Tuning.DISTANT) return SHOT.get(gun);
		return gun.ammo == Ammo.HEAVY || gun.ammo == Ammo.SHELL ? DISTANT_HEAVY : DISTANT;
	}

	static void register() {}

	private ModSounds() {}
}
