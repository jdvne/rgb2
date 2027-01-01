package org.devines.gunner.wave;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.Difficulty;
import net.minecraft.world.World;
import org.devines.gunner.Arsenal;
import org.devines.gunner.ModData;
import org.devines.gunner.ModSounds;
import org.devines.gunner.Tuning;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.ModMobs;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Grunt Waves: after a player's first gun, every 20 days of their own time in the Overworld a band of Doglins comes for them, each time a bigger one. A night slept
 * through counts as the time it skips, but never skips a warning. Saved on the player ({@link Clock}).
 */
public final class Waves {
	/** @param fought waves so far; @param time ticks since the last one */
	public record Clock(int fought, int time) {
		public static final Codec<Clock> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.INT.fieldOf("fought").forGetter(Clock::fought), Codec.INT.fieldOf("time").forGetter(Clock::time)).apply(i, Clock::new));
		static final Clock NEW = new Clock(0, 0);

		/** Ticks until the attack; below 0 while it looks for a place to come from. */
		public int left() { return Tuning.WAVE_EVERY - time; }
	}

	/** Which way each player's wave comes from, in radians: the barking is over there too. Forgotten when the game stops. */
	private static final Map<UUID, Double> FROM = new HashMap<>();
	private static long lastTime = -1;

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(Waves::tick);
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> { FROM.clear(); lastTime = -1; });
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> FROM.remove(handler.player.getUuid()));
	}

	public static Clock clock(PlayerEntity player) { return player.getAttachedOrElse(ModData.WAVES, Clock.NEW); }
	public static void set(PlayerEntity player, Clock clock) { player.setAttached(ModData.WAVES, clock); }
	public static int fought(PlayerEntity player) { return clock(player).fought; }

	/** Whether this player's time runs: armed once, in the Overworld, playing for real. */
	public static boolean runs(ServerPlayerEntity player) {
		return Arsenal.hasHadGun(player) && player.getWorld().getRegistryKey() == World.OVERWORLD && player.isAlive() && !player.isCreative() && !player.isSpectator()
			&& player.getWorld().getDifficulty() != Difficulty.PEACEFUL;
	}

	private static void tick(MinecraftServer server) {
		long now = server.getOverworld().getTimeOfDay(), passed = lastTime < 0 ? 1 : now - lastTime;
		lastTime = now;
		for (ServerPlayerEntity p : List.copyOf(server.getPlayerManager().getPlayerList())) if (runs(p)) pass(p, passed);
	}

	/** A tick in which the sun moved on by this much: 1, or what a night's sleep skips. Anything else is somebody setting the clock, or one that stands still: 1. */
	public static void pass(ServerPlayerEntity player, long sun) {
		Clock c = clock(player);
		int warning = Tuning.WAVE_WARNINGS[0], step = sun < 1 || sun > 24_000 ? 1 : (int) sun;
		// no further than to the first warning
		if (step > 1) step = Math.max(1, Math.min(step, c.left() - warning));
		c = new Clock(c.fought, c.time + step);
		set(player, c);
		int left = c.left();
		if (left > warning) return;
		if (left > 0) { warn(player, left); return; }
		if (-left % Tuning.WAVE_RETRY == 0 && !attack(player, 0).isEmpty()) return;
		if (-left >= Tuning.WAVE_GIVE_UP) { set(player, new Clock(c.fought, 0)); FROM.remove(player.getUuid()); } // at sea, in the sky: it passes by
	}

	private static double from(ServerPlayerEntity player) { return FROM.computeIfAbsent(player.getUuid(), x -> player.getRandom().nextDouble() * Math.TAU); }

	/** Everyone it will fall on hears them, nearer and more often as time runs out. */
	private static void warn(ServerPlayerEntity player, int left) {
		int stage = 0;
		while (stage + 1 < Tuning.WAVE_WARNINGS.length && left <= Tuning.WAVE_WARNINGS[stage + 1]) stage++;
		boolean said = left == Tuning.WAVE_WARNINGS[stage];
		if (!said && left % Tuning.WAVE_BARKS[stage] != 0) return;
		double angle = from(player) + (player.getRandom().nextDouble() - 0.5) * 0.6;
		for (ServerPlayerEntity p : company(player)) {
			if (said) p.sendMessage(Text.translatable("message.gunner.wave." + stage), true);
			Vec3d at = p.getEyePos().add(Math.cos(angle) * 12, 0, Math.sin(angle) * 12);
			var sound = Registries.SOUND_EVENT.getEntry(said && stage == 0 ? ModSounds.DOGLIN_HOWL : ModSounds.DOGLIN_BARK);
			p.networkHandler.sendPacket(new PlaySoundS2CPacket(sound, SoundCategory.HOSTILE, at.x, at.y, at.z, 1 + 0.9f * stage, 0.75f + 0.08f * stage + p.getRandom().nextFloat() * 0.1f, p.getRandom().nextLong()));
		}
	}

	/** The player and whoever is near enough to share their wave. */
	public static List<ServerPlayerEntity> company(ServerPlayerEntity player) {
		List<ServerPlayerEntity> out = new ArrayList<>(List.of(player));
		for (ServerPlayerEntity p : player.getServerWorld().getPlayers()) if (p != player && runs(p) && p.squaredDistanceTo(player) < Tuning.WAVE_SHARED * Tuning.WAVE_SHARED) out.add(p);
		return out;
	}

	/** As many as the furthest along of them is due, and some more for each of the others. */
	public static int size(List<ServerPlayerEntity> company) {
		int most = company.stream().mapToInt(p -> Tuning.waveSize(fought(p) + 1)).max().orElse(0);
		return Math.min(Tuning.WAVE_MOST, most + Tuning.WAVE_COMPANY * (company.size() - 1));
	}

	/**
	 * The attack itself. Everyone it falls on has had their wave: their clocks start over together, so the same Doglins never count twice.
	 *
	 * @param size how many, or 0 for as many as are due
	 * @return who came; nobody if there is nowhere to come from
	 */
	public static List<Doglin> attack(ServerPlayerEntity player, int size) {
		ServerWorld world = player.getServerWorld();
		List<ServerPlayerEntity> company = company(player);
		if (size == 0) size = size(company);
		List<BlockPos> spots = WaveSpots.find(world, player, from(player), size);
		List<Doglin> came = new ArrayList<>();
		if (spots.isEmpty()) return came;
		for (ServerPlayerEntity p : company) set(p, new Clock(fought(p) + 1, 0));
		FROM.remove(player.getUuid());
		Random random = world.getRandom();
		for (int i = 0; i < spots.size(); i++) {
			ServerPlayerEntity quarry = company.get(i % company.size());
			BlockPos at = spots.get(i);
			Doglin d = ModMobs.DOGLIN.create(world, SpawnReason.EVENT);
			d.draw(random, fought(quarry) <= Tuning.WAVE_GREEN);
			d.refreshPositionAndAngles(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (float) MathHelper.wrapDegrees(Math.toDegrees(Math.atan2(player.getZ() - at.getZ(), player.getX() - at.getX())) - 90), 0);
			d.initialize(world, world.getLocalDifficulty(at), SpawnReason.EVENT, null);
			d.hunt(quarry.getUuid(), fought(quarry));
			world.spawnEntityAndPassengers(d);
			came.add(d);
		}
		return came;
	}

	private Waves() {}
}
