package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientBlockEntityEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.devines.packcore.PackCore;
import org.devines.paratech.world.ObeliskBlock;
import org.devines.paratech.world.ObeliskLayout;

import java.util.HashSet;
import java.util.Set;

/** This player's memory of the nearest basalt obelisk. Unnoticed, it isn't drawn at all; see {@link ObeliskBlock}. */
final class ObeliskMemory {
	/** How far a stare looks: from the edge of its range to the far corner of the roof. */
	private static final double STARE_REACH = 96;

	private static final Set<BlockPos> HEARTS = new HashSet<>();
	/** The obelisk this player is aware of. */
	private static BlockPos known;
	private static int stare;

	static void register() {
		ObeliskBlock.unnoticed = true;
		ClientBlockEntityEvents.BLOCK_ENTITY_LOAD.register((be, world) -> { if (be instanceof ObeliskBlock.HeartEntity) HEARTS.add(be.getPos().toImmutable()); });
		ClientBlockEntityEvents.BLOCK_ENTITY_UNLOAD.register((be, world) -> { if (be instanceof ObeliskBlock.HeartEntity) HEARTS.remove(be.getPos()); });
		ClientTickEvents.END_CLIENT_TICK.register(ObeliskMemory::tick);
	}

	private static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null) { known = null; ObeliskBlock.unnoticed = true; HEARTS.clear(); return; }
		if (known != null) {
			if (HEARTS.contains(known) && !ObeliskLayout.outOfRange(known, player.getPos())) return;
			show(client, known, false);
			known = null;
			player.sendMessage(Text.translatable("message.paratech.obelisk_forgotten"), true);
			player.playSound(SoundEvents.AMBIENT_CAVE.value(), 0.4f, 1.6f);
			PackCore.signal("paratech:obelisk_forgotten");
			return;
		}
		boolean staring = false;
		for (BlockPos heart : HEARTS) {
			boolean seen = !ObeliskLayout.outOfRange(heart, player.getPos()) && looksAt(client, player, ObeliskLayout.box(heart));
			staring |= seen;
			if (!ObeliskLayout.noticed(heart, player.getPos(), seen ? stare : 0)) continue;
			known = heart;
			stare = 0;
			show(client, heart, true);
			player.sendMessage(Text.translatable("message.paratech.obelisk_noticed"), true);
			PackCore.signal("paratech:obelisk_noticed");
			return;
		}
		stare = staring ? stare + 1 : 0;
	}

	private static boolean looksAt(MinecraftClient client, ClientPlayerEntity player, Box box) {
		Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(STARE_REACH));
		if (box.raycast(eye, end).isEmpty()) return false;
		BlockHitResult hit = client.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK && ObeliskBlock.is(client.world.getBlockState(hit.getBlockPos()));
	}

	private static void show(MinecraftClient client, BlockPos heart, boolean noticed) {
		ObeliskBlock.unnoticed = !noticed;
		Box b = ObeliskLayout.box(heart);
		client.worldRenderer.scheduleBlockRenders((int) b.minX, (int) b.minY, (int) b.minZ, (int) b.maxX, (int) b.maxY, (int) b.maxZ);
	}

	private ObeliskMemory() {}
}
