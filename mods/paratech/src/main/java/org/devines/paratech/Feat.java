package org.devines.paratech;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.advancement.criterion.AbstractCriterion;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.predicate.entity.EntityPredicate;
import net.minecraft.predicate.entity.LootContextPredicate;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.util.math.BlockPos;
import org.devines.paratech.world.Drones;

import java.util.Locale;
import java.util.Optional;

/**
 * What players do that an advancement is for and vanilla has no criterion for. An advancement asks for one with the criterion
 * {@code paratech:event} and its name here; the place where it happens calls {@link #by} or {@link #near}. Fake players achieve nothing.
 */
public enum Feat implements StringIdentifiable {
	DRONE_SCRAP_BROKEN,
	/** With their own eyes, whether or not it does anything to them. */
	HAZARD_SEEN,
	EVERY_HAZARD,
	/** With amnestics or worm essence. */
	HAZARD_CLEARED,
	PROCESSING_POWERED, GATEWAY_USED, THAUMATURGY_STARTED, THAUMATURGY_2_STARTED;

	/** Blocks within which players have a part in what a machine does by itself. */
	public static final int NEAR = 32;
	private static final Codec<Feat> CODEC = StringIdentifiable.createCodec(Feat::values);
	private static final Event EVENT = new Event();

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }

	public void by(PlayerEntity player) { if (player instanceof ServerPlayerEntity p && !(p instanceof FakePlayer)) EVENT.trigger(p, this); }

	/** By everyone around, for what nobody does by hand. */
	public void near(ServerWorld world, BlockPos pos) { for (ServerPlayerEntity player : world.getPlayers(p -> !p.isSpectator() && p.squaredDistanceTo(pos.toCenterPos()) <= NEAR * NEAR)) by(player); }

	/** Whether this player has yet to do it, and it would get them something. */
	public boolean awaited(PlayerEntity player) { return player instanceof ServerPlayerEntity p && !(p instanceof FakePlayer) && EVENT.awaits(p, this); }

	public static void register() {
		Registry.register(Registries.CRITERION, Paratech.id("event"), EVENT);
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, be) -> { if (Drones.isDrone(state)) DRONE_SCRAP_BROKEN.by(player); });
	}

	private static final class Event extends AbstractCriterion<Event.Conditions> {
		private record Conditions(Optional<LootContextPredicate> player, Feat event) implements AbstractCriterion.Conditions {
			static final Codec<Conditions> CODEC = RecordCodecBuilder.create(i -> i.group(
				EntityPredicate.LOOT_CONTEXT_PREDICATE_CODEC.optionalFieldOf("player").forGetter(Conditions::player),
				Feat.CODEC.fieldOf("event").forGetter(Conditions::event)).apply(i, Conditions::new));
		}

		@Override public Codec<Conditions> getConditionsCodec() { return Conditions.CODEC; }

		void trigger(ServerPlayerEntity player, Feat feat) { trigger(player, c -> c.event == feat); }

		/** Vanilla only asks about criteria the player hasn't met, and keeps that list to itself: so ask, and grant nothing. */
		boolean awaits(ServerPlayerEntity player, Feat feat) {
			boolean[] any = {false};
			trigger(player, c -> { any[0] |= c.event == feat; return false; });
			return any[0];
		}
	}
}
