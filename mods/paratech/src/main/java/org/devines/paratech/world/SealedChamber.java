package org.devines.paratech.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.BlockRotation;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.gen.structure.Structure.Context;
import org.devines.packcore.PackCore;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** Where sealed chambers go, and the warning for whoever gets inside the bounds of one. */
public final class SealedChamber {
	/** Which chamber a player is in (its middle), and since when (world time). */
	private record Visit(ServerWorld world, BlockPos chamber, long since) {}

	private static final Map<UUID, Visit> VISITS = new HashMap<>();
	/** Chambers built by commands, which the world has no structure record of. Kept until the server stops. */
	private static final Map<ServerWorld, List<BuiltPiece>> BUILT = new WeakHashMap<>();
	private static final int LOOK = 5;

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(world -> { if (world.getTime() % LOOK == 0) for (ServerPlayerEntity player : world.getPlayers()) look(world, player, world.getTime()); });
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> VISITS.remove(handler.player.getUuid()));
	}

	public static void track(ServerWorld world, BuiltPiece piece) {
		List<BuiltPiece> all = BUILT.computeIfAbsent(world, w -> new ArrayList<>());
		all.removeIf(p -> p.origin().equals(piece.origin()));
		all.add(piece);
	}

	public static void forget(ServerWorld world, BuiltPiece piece) { BUILT.getOrDefault(world, new ArrayList<>()).remove(piece); }

	/** The chamber around a spot. */
	@Nullable
	public static BuiltPiece at(ServerWorld world, BlockPos pos) {
		for (BuiltPiece p : BUILT.getOrDefault(world, List.of())) if (p.room().contains(pos)) return p;
		Structure chamber = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("sealed_chamber")));
		if (chamber == null) return null;
		var start = world.getStructureAccessor().getStructureAt(pos, chamber);
		return start.hasChildren() && start.getChildren().getFirst() instanceof BuiltPiece p && p.room().contains(pos) ? p : null;
	}

	/** Warns a player who has just come in, and keeps the warning up for a while; true if it did. */
	public static boolean look(ServerWorld world, ServerPlayerEntity player, long now) {
		BuiltPiece chamber = player.isSpectator() ? null : at(world, player.getBlockPos());
		if (chamber == null) { VISITS.remove(player.getUuid()); return false; }
		Visit visit = VISITS.get(player.getUuid());
		if (visit == null || visit.world != world || !visit.chamber.equals(chamber.origin())) {
			VISITS.put(player.getUuid(), visit = new Visit(world, chamber.origin(), now));
			PackCore.signal("paratech:chamber_entered");
		}
		// the text stays for three seconds by itself
		if (now - visit.since > Tuning.CHAMBER_WARNING - 60 || (now - visit.since) % 20 >= LOOK) return false;
		player.sendMessage(Text.translatable("message.paratech.chamber").formatted(Formatting.GOLD), true);
		return true;
	}

	/** Whether the warning is on this player's screen, so nothing else should be put there. */
	public static boolean warned(ServerPlayerEntity player) {
		Visit visit = VISITS.get(player.getUuid());
		return visit != null && visit.world == player.getServerWorld() && player.getServerWorld().getTime() - visit.since < Tuning.CHAMBER_WARNING;
	}

	/** A height at this spot that is in the biome, well under the ground and inside solid rock, any of them as likely as the next; or null. */
	@Nullable
	static BlockPos site(Context context, BlockRotation rotation, int x, int z, int surface) {
		List<Integer> heights = new ArrayList<>();
		for (int y = context.world().getBottomY() + Tuning.CHAMBER_BOTTOM; y <= surface - Tuning.CHAMBER_COVER - ChamberLayout.TOP; y++)
			if (context.biomePredicate().test(context.biomeSource().getBiome(x >> 2, y >> 2, z >> 2, context.noiseConfig().getMultiNoiseSampler()))) heights.add(y);
		// the rock last, since it is slow: the finder looks at a lot of places that are nowhere near a Deep Dark
		if (!heights.isEmpty()) heights = ChamberRock.solid(context, BuiltPiece.room(new BlockPos(x, 0, z), rotation), heights);
		return heights.isEmpty() ? null : new BlockPos(x, heights.get(context.random().nextInt(heights.size())), z);
	}

	private SealedChamber() {}
}
