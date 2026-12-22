package org.devines.paratech.world;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Heightmap;
import net.minecraft.world.gen.structure.Structure;
import org.devines.packcore.PackCore;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.Paratech;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

/** While a staircase's anomaly is intact it holds one player: anyone else who steps into its bounds is put back where they were. */
public final class StaircaseGuard {
	private record Outside(ServerWorld world, Vec3d pos) {}

	/** Who is in each occupied staircase, by where its ground floor is. */
	private static final Map<ServerWorld, Map<BlockPos, UUID>> INSIDE = new WeakHashMap<>();
	/** Where each player last stood outside any staircase. */
	private static final Map<UUID, Outside> OUTSIDE = new HashMap<>();
	/** Staircases built by commands and tutorials, which the world has no structure record of. Kept until the server stops. */
	private static final Map<ServerWorld, List<BuiltPiece>> BUILT = new WeakHashMap<>();

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(StaircaseGuard::tick);
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> OUTSIDE.remove(handler.player.getUuid()));
	}

	public static void track(ServerWorld world, BuiltPiece piece) {
		List<BuiltPiece> all = BUILT.computeIfAbsent(world, w -> new ArrayList<>());
		all.removeIf(p -> p.origin().equals(piece.origin()));
		all.add(piece);
	}

	/** The staircase around a spot, if its anomaly is still there. */
	@Nullable
	public static BuiltPiece intactAt(ServerWorld world, BlockPos pos) {
		for (BuiltPiece p : BUILT.getOrDefault(world, List.of())) if (p.getBoundingBox().contains(pos) && intact(world, p)) return p;
		Structure staircase = world.getRegistryManager().getOrThrow(RegistryKeys.STRUCTURE).get(RegistryKey.of(RegistryKeys.STRUCTURE, Paratech.id("paraspatial_staircase")));
		if (staircase == null) return null;
		var start = world.getStructureAccessor().getStructureAt(pos, staircase);
		return start.hasChildren() && start.getChildren().getFirst() instanceof BuiltPiece p && intact(world, p) ? p : null;
	}

	private static boolean intact(ServerWorld world, BuiltPiece piece) {
		return StaircaseLayout.LOOP.stream().map(piece::toWorld).anyMatch(p -> world.isPosLoaded(p) && world.getBlockState(p).isOf(ModBlocks.SPATIAL_LOOP));
	}

	/** Who a staircase belongs to: whoever has it, for as long as they are in it, then the first of those inside. */
	@Nullable
	public static UUID holder(@Nullable UUID now, List<UUID> inside) { return inside.isEmpty() ? null : now != null && inside.contains(now) ? now : inside.getFirst(); }

	private static void tick(ServerWorld world) {
		Map<BlockPos, List<ServerPlayerEntity>> inside = new LinkedHashMap<>();
		Map<BlockPos, BuiltPiece> pieces = new HashMap<>();
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator()) continue;
			BuiltPiece piece = intactAt(world, player.getBlockPos());
			if (piece == null) { OUTSIDE.put(player.getUuid(), new Outside(world, player.getPos())); continue; }
			pieces.put(piece.origin(), piece);
			inside.computeIfAbsent(piece.origin(), k -> new ArrayList<>()).add(player);
		}
		Map<BlockPos, UUID> holders = INSIDE.computeIfAbsent(world, w -> new HashMap<>());
		holders.keySet().retainAll(inside.keySet());
		inside.forEach((at, players) -> {
			UUID holder = holder(holders.get(at), players.stream().map(ServerPlayerEntity::getUuid).toList());
			holders.put(at, holder);
			for (ServerPlayerEntity p : players) if (!p.getUuid().equals(holder)) putOut(world, p, pieces.get(at));
		});
	}

	private static void putOut(ServerWorld world, ServerPlayerEntity player, BuiltPiece piece) {
		Outside last = OUTSIDE.get(player.getUuid());
		Vec3d to = last != null && last.world == world && last.pos.squaredDistanceTo(player.getPos()) < 24 * 24 ? last.pos
			: world.getTopPosition(Heightmap.Type.MOTION_BLOCKING_NO_LEAVES, piece.toWorld(new BlockPos(0, 0, StaircaseLayout.Z0 - 2))).toBottomCenterPos();
		player.stopRiding();
		player.requestTeleport(to.x, to.y, to.z);
		player.sendMessage(Text.translatable("message.paratech.staircase_occupied"), true);
		world.playSound(null, player.getBlockPos(), SoundEvents.BLOCK_IRON_DOOR_CLOSE, SoundCategory.BLOCKS, 0.6f, 0.6f);
		PackCore.signal("paratech:staircase_occupied");
	}

	private StaircaseGuard() {}
}
