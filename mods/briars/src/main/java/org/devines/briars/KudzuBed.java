package org.devines.briars;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.BedBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.VillagerEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.GameRules;
import org.devines.briars.block.KudzuBlock;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/**
 * The easter egg: fall asleep in a bed with kudzu growing right next to it and, if the night is about to be skipped, the
 * kudzu grows over the bed and over you while your eyes close, and you don't wake up. The bed is left under a
 * {@code briars:kudzu_shroud} (the only way kudzu ever covers a bed), which counts as kudzu next to it, so that bed stays
 * deadly until you shear it clean. Leaving the bed while it creeps in saves you. {@code doKudzuSpread} turns it off.
 * Villagers go the same way, a few seconds after they fall asleep: they never skip a night, so theirs doesn't wait for one.
 * The client draws it ({@code client/ConsumeOverlay}); the timings are in {@link Thorns}.
 */
public final class KudzuBed {
	private KudzuBed() {}

	/** Tells the client to play the creeping kudzu for {@code ticks} ticks (0: stop, you got out of bed). */
	public record Consume(int ticks) implements CustomPayload {
		public static final Id<Consume> ID = new Id<>(Identifier.of(Briars.MOD_ID, "consume"));
		public static final PacketCodec<RegistryByteBuf, Consume> CODEC = PacketCodec.tuple(PacketCodecs.VAR_INT, Consume::ticks, Consume::new);
		@Override public Id<? extends CustomPayload> getId() { return ID; }
	}

	/** Players being consumed: ticks since it started. */
	private static final Map<UUID, Integer> CONSUMING = new HashMap<>();

	/** Villagers being consumed: ticks since it started. */
	private static final Map<VillagerEntity, Integer> CONSUMING_VILLAGERS = new WeakHashMap<>();

	public static void register() {
		PayloadTypeRegistry.playS2C().register(Consume.ID, Consume.CODEC);
		ServerTickEvents.END_WORLD_TICK.register(KudzuBed::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> CONSUMING.remove(handler.player.getUuid()));
	}

	private static void tick(ServerWorld world) {
		if (world.getTime() % Thorns.VILLAGER_CHECK == 0) findVillagers(world);
		creepOverVillagers(world);
		for (ServerPlayerEntity player : world.getPlayers()) {
			UUID id = player.getUuid();
			Integer t = CONSUMING.get(id);
			if (t == null) {
				if (!shouldConsume(world, player)) continue;
				CONSUMING.put(id, 0);
				send(player, Thorns.CONSUME_TICKS);
				Briars.LOGGER.info("Kudzu is consuming {} in their sleep", player.getName().getString());
			} else if (!player.isAlive() || !player.isSleeping()) {
				CONSUMING.remove(id);
				if (player.isAlive()) send(player, 0); // got out of bed in time
			} else if (t + 1 >= Thorns.CONSUME_TICKS) {
				CONSUMING.remove(id);
				player.getSleepingPosition().ifPresent(bed -> shroud(world, bed));
				player.damage(world, world.getDamageSources().create(Briars.KUDZU), Float.MAX_VALUE);
			} else CONSUMING.put(id, t + 1);
		}
	}

	/** Starts on every villager asleep in an overgrown bed. Looked up, not an event: kudzu may reach a bed that is already slept in. */
	static void findVillagers(ServerWorld world) {
		if (!world.getGameRules().getBoolean(Briars.KUDZU_SPREADS)) return;
		for (VillagerEntity villager : world.getEntitiesByType(EntityType.VILLAGER, v -> v.isAlive() && v.isSleeping()))
			if (villager.getSleepingPosition().map(bed -> overgrown(world, bed)).orElse(false)) CONSUMING_VILLAGERS.putIfAbsent(villager, 0);
	}

	/** One more tick for the villagers it has started on. Waking up (a bell, a hit, the morning) or switching the kudzu off saves them. */
	static void creepOverVillagers(ServerWorld world) {
		if (CONSUMING_VILLAGERS.isEmpty()) return;
		boolean on = world.getGameRules().getBoolean(Briars.KUDZU_SPREADS);
		for (VillagerEntity villager : List.copyOf(CONSUMING_VILLAGERS.keySet())) {
			if (villager.getWorld() != world) continue;
			int t = CONSUMING_VILLAGERS.get(villager) + 1;
			BlockPos bed = villager.getSleepingPosition().orElse(null);
			if (!on || bed == null || !villager.isAlive() || villager.isRemoved()) CONSUMING_VILLAGERS.remove(villager);
			else if (t >= Thorns.CONSUME_TICKS) {
				CONSUMING_VILLAGERS.remove(villager);
				shroud(world, bed);
				world.playSound(null, bed, SoundEvents.BLOCK_ROOTED_DIRT_BREAK, SoundCategory.BLOCKS, 1, 0.5f);
				villager.damage(world, world.getDamageSources().create(Briars.KUDZU), Float.MAX_VALUE);
			} else {
				CONSUMING_VILLAGERS.put(villager, t);
				// rustling, for anyone near enough to hear it
				if (t % 8 == 1) world.playSound(null, bed, SoundEvents.BLOCK_VINE_STEP, SoundCategory.BLOCKS, 0.3f + 0.7f * t / Thorns.CONSUME_TICKS, 0.6f);
			}
		}
	}

	private static void send(ServerPlayerEntity player, int ticks) {
		if (ServerPlayNetworking.canSend(player, Consume.ID)) ServerPlayNetworking.send(player, new Consume(ticks));
	}

	/** Asleep (eyes just closing) in an overgrown bed, in survival, with the night about to be skipped. */
	static boolean shouldConsume(ServerWorld world, ServerPlayerEntity player) {
		if (!world.getGameRules().getBoolean(Briars.KUDZU_SPREADS)) return false;
		if (!player.isSleeping() || player.getSleepTimer() < Thorns.CONSUME_AFTER || player.isCreative() || player.isSpectator()) return false;
		return player.getSleepingPosition().map(bed -> overgrown(world, bed)).orElse(false) && nightWillSkip(world);
	}

	/** Vanilla's rule (its sleep manager is private): enough of the players are asleep for the night to be skipped. */
	public static boolean nightWillSkip(ServerWorld world) {
		int percent = world.getGameRules().getInt(GameRules.PLAYERS_SLEEPING_PERCENTAGE);
		if (percent > 100) return false;
		int total = 0, sleeping = 0;
		for (ServerPlayerEntity p : world.getPlayers()) {
			if (p.isSpectator()) continue;
			total++;
			if (p.isSleeping()) sleeping++;
		}
		return sleeping > 0 && sleeping >= Math.max(1, MathHelper.ceil(total * percent / 100f));
	}

	/** Kudzu (any of it, or a shroud) growing in a block touching either half of the bed at {@code pos}, diagonals included. */
	public static boolean overgrown(ServerWorld world, BlockPos pos) {
		BlockState bed = world.getBlockState(pos);
		if (!(bed.getBlock() instanceof BedBlock)) return false;
		BlockPos other = pos.offset(BedBlock.getOppositePartDirection(bed));
		for (BlockPos half : new BlockPos[] {pos, other})
			for (BlockPos p : BlockPos.iterate(half.add(-Thorns.BED_REACH, -Thorns.BED_REACH, -Thorns.BED_REACH), half.add(Thorns.BED_REACH, Thorns.BED_REACH, Thorns.BED_REACH))) {
				if (p.equals(pos) || p.equals(other)) continue;
				BlockState s = world.getBlockState(p);
				if (KudzuBlock.isKudzu(s) || s.isOf(ModBlocks.KUDZU_SHROUD)) return true;
			}
		return false;
	}

	/** Covers both halves of the bed at {@code pos} with kudzu; returns how many halves it covered. */
	public static int shroud(ServerWorld world, BlockPos pos) {
		BlockState bed = world.getBlockState(pos);
		if (!(bed.getBlock() instanceof BedBlock)) return 0;
		int n = 0;
		for (BlockPos half : new BlockPos[] {pos, pos.offset(BedBlock.getOppositePartDirection(bed))}) {
			BlockPos above = half.up();
			BlockState there = world.getBlockState(above);
			if ((there.isAir() || there.isReplaceable() && there.getFluidState().isEmpty()) && world.setBlockState(above, ModBlocks.KUDZU_SHROUD.getDefaultState(), Block.NOTIFY_ALL)) n++;
			else if (there.isOf(ModBlocks.KUDZU_SHROUD)) n++;
		}
		return n;
	}
}
