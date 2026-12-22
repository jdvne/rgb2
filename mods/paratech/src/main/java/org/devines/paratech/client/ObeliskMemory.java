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
	/** Blocks from the obelisk at which it can't be missed, and at which it is forgotten again. */
	private static final double NOTICE = 10, FORGET = 48;
	/** Or stare right at it, from this far, for this many ticks. */
	private static final double STARE_RANGE = 96;
	private static final int STARE_TICKS = 60;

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

	private static Box box(BlockPos heart) {
		BlockPos ground = heart.subtract(ObeliskLayout.HEART);
		int r = ObeliskLayout.RADIUS;
		return new Box(ground.getX() - r, ground.getY() + 1, ground.getZ() - r, ground.getX() + r + 1, ground.getY() + ObeliskLayout.TOP + 1, ground.getZ() + r + 1);
	}

	private static void tick(MinecraftClient client) {
		ClientPlayerEntity player = client.player;
		if (player == null || client.world == null) { known = null; ObeliskBlock.unnoticed = true; HEARTS.clear(); return; }
		if (known != null) {
			if (HEARTS.contains(known) && box(known).squaredMagnitude(player.getPos()) <= FORGET * FORGET) return;
			show(client, known, false);
			known = null;
			player.sendMessage(Text.translatable("message.paratech.obelisk_forgotten"), true);
			player.playSound(SoundEvents.AMBIENT_CAVE.value(), 0.4f, 1.6f);
			PackCore.signal("paratech:obelisk_forgotten");
			return;
		}
		boolean staring = false;
		for (BlockPos heart : HEARTS) {
			Box box = box(heart);
			boolean seen = looksAt(client, player, box);
			staring |= seen;
			if (box.squaredMagnitude(player.getPos()) > NOTICE * NOTICE && !(seen && stare >= STARE_TICKS)) continue;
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
		Vec3d eye = player.getEyePos(), end = eye.add(player.getRotationVec(1).multiply(STARE_RANGE));
		if (box.raycast(eye, end).isEmpty()) return false;
		BlockHitResult hit = client.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, player));
		return hit.getType() == HitResult.Type.BLOCK && ObeliskBlock.is(client.world.getBlockState(hit.getBlockPos()));
	}

	private static void show(MinecraftClient client, BlockPos heart, boolean noticed) {
		ObeliskBlock.unnoticed = !noticed;
		Box b = box(heart);
		client.worldRenderer.scheduleBlockRenders((int) b.minX, (int) b.minY, (int) b.minZ, (int) b.maxX, (int) b.maxY, (int) b.maxZ);
	}

	private ObeliskMemory() {}
}
