package org.devines.gunner;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.component.ComponentType;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Unit;
import net.minecraft.util.dynamic.Codecs;
import org.devines.gunner.dragon.DragonGuns;
import org.devines.gunner.move.Posture;
import org.devines.gunner.wave.Waves;

/** What is kept on items, players and worlds, and the kinds of damage. */
public final class ModData {
	/** Rounds in a gun. */
	public static final ComponentType<Integer> AMMO = Registry.register(Registries.DATA_COMPONENT_TYPE, Gunner.id("ammo"),
		ComponentType.<Integer>builder().codec(Codecs.NON_NEGATIVE_INT).packetCodec(PacketCodecs.VAR_INT).build());
	/** There on a gun with a silencer; its model shows it. */
	public static final ComponentType<Unit> SILENCED = Registry.register(Registries.DATA_COMPONENT_TYPE, Gunner.id("silenced"),
		ComponentType.<Unit>builder().codec(Unit.CODEC).packetCodec(PacketCodec.unit(Unit.INSTANCE)).build());

	/** On a player, for good: the Overworld's time when they first had a gun ({@link Arsenal}). On the Overworld: when anybody first had. */
	public static final AttachmentType<Long> ARMED_SINCE = AttachmentRegistry.create(Gunner.id("armed_since"), b -> b.persistent(Codec.LONG).copyOnDeath());
	/** A player's Grunt Waves: how many there were and how long ago the last was. */
	public static final AttachmentType<Waves.Clock> WAVES = AttachmentRegistry.create(Gunner.id("waves"), b -> b.persistent(Waves.Clock.CODEC).copyOnDeath());
	/** Looking through a scope or along the sights, so that others see it raised. */
	public static final AttachmentType<Boolean> SCOPED = AttachmentRegistry.create(Gunner.id("scoped"), b -> b.syncWith(PacketCodecs.BOOLEAN.cast(), AttachmentSyncPredicate.all()));

	/** Crawling or sliding. Not sent to the player it is about: their own game decides, and keeps its own. */
	public static final AttachmentType<Posture> POSTURE = AttachmentRegistry.create(Gunner.id("posture"),
		b -> b.syncWith(PacketCodecs.BYTE.xmap(i -> Posture.values()[Math.floorMod(i, Posture.values().length)], p -> (byte) p.ordinal()).cast(), AttachmentSyncPredicate.allButTarget()));
	/** Leaning to the right, 1, or to the left, -1. Nor is this. */
	public static final AttachmentType<Integer> LEAN = AttachmentRegistry.create(Gunner.id("lean"), b -> b.syncWith(PacketCodecs.INTEGER.cast(), AttachmentSyncPredicate.allButTarget()));

	/** On an Ender Dragon that has its miniguns, until it dies. */
	public static final AttachmentType<Unit> DRAGON_GUNS = AttachmentRegistry.create(Gunner.id("dragon_guns"), b -> b.persistent(Unit.CODEC).syncWith(PacketCodec.unit(Unit.INSTANCE), AttachmentSyncPredicate.all()));
	/** Whom they aim at. */
	public static final AttachmentType<DragonGuns.Aim> DRAGON_AIM = AttachmentRegistry.create(Gunner.id("dragon_aim"), b -> b.syncWith(
		PacketCodec.tuple(PacketCodecs.VAR_INT, DragonGuns.Aim::target, PacketCodecs.BOOLEAN, DragonGuns.Aim::spins, DragonGuns.Aim::new).cast(), AttachmentSyncPredicate.all()));

	public static final RegistryKey<DamageType> BULLET = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Gunner.id("bullet"));
	public static final RegistryKey<DamageType> GRENADE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Gunner.id("grenade"));

	static void register() {}

	private ModData() {}
}
