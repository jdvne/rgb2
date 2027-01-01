package org.devines.paratech.machine;

import com.google.common.collect.MapMaker;
import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.server.world.ServerWorld;
import org.devines.paratech.mixin.KillerAccessor;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/**
 * Whom a mob that a damage machine kills believes it was last hurt by, so that it drops what it drops for players, experience included.
 * Nothing more: the blow itself has no attacker, so no mob turns on anyone, and no statistic, advancement or score changes.
 */
final class Executioner extends FakePlayer {
	private static final GameProfile PROFILE = new GameProfile(UUID.nameUUIDFromBytes("paratech:damage_machine".getBytes(StandardCharsets.UTF_8)), "[Damage Machine]");
	private static final Map<ServerWorld, Executioner> ALL = new MapMaker().weakKeys().weakValues().makeMap();

	private Executioner(ServerWorld world) { super(world, PROFILE); }

	/** Hurt a mob; if it lives, it has forgotten about the player again, and whoever really hurt it before still counts. */
	static boolean strike(ServerWorld world, MobEntity mob, DamageSource source, float amount) {
		KillerAccessor memory = (KillerAccessor) mob;
		var before = memory.paratech$attackingPlayer();
		int timer = memory.paratech$playerHitTimer();
		memory.paratech$attackingPlayer(ALL.computeIfAbsent(world, Executioner::new));
		memory.paratech$playerHitTimer(100);
		try { return mob.damage(world, source, amount); } finally {
			if (mob.isAlive()) {
				memory.paratech$attackingPlayer(before);
				memory.paratech$playerHitTimer(timer);
			}
		}
	}

	@Override public void updateKilledAdvancementCriterion(Entity killed, DamageSource source) {}
}
