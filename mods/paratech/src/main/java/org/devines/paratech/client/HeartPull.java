package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.heart.HeartCall;
import org.devines.paratech.heart.HeartThings;

import java.util.HashMap;
import java.util.Map;

/** The Iron Hearts that call this player, as long as the server keeps saying so ({@link HeartCall}): where they make one walk, and their droning. */
public final class HeartPull {
	/** Until which tick of ours each one calls. */
	private static final Map<BlockPos, Integer> CALLS = new HashMap<>();
	private static int ticks;
	private static ClientWorld world;
	private static Drone drone;

	static void register() {
		ClientPlayNetworking.registerGlobalReceiver(HeartCall.ID, (sent, context) -> {
			if (context.client().world != world) { world = context.client().world; CALLS.clear(); }
			if (sent.calls()) CALLS.put(sent.core(), ticks + HeartCall.LASTS);
			else CALLS.remove(sent.core());
		});
		ClientTickEvents.END_CLIENT_TICK.register(HeartPull::tick);
	}

	private static void tick(MinecraftClient client) {
		if (client.world != world) { world = client.world; CALLS.clear(); }
		if (client.isPaused()) return;
		ticks++;
		CALLS.values().removeIf(until -> until < ticks);
		BlockPos from = client.player == null ? null : nearest(client.player);
		if (from == null || drone != null && !drone.isDone() && drone.core.equals(from)) return;
		client.getSoundManager().play(drone = new Drone(from, client.world));
		PackCore.signal("paratech:iron_heart_calls");
	}

	private static BlockPos nearest(ClientPlayerEntity player) {
		BlockPos best = null;
		for (BlockPos p : CALLS.keySet()) if (best == null || player.squaredDistanceTo(p.toCenterPos()) < player.squaredDistanceTo(best.toCenterPos())) best = p;
		return best;
	}

	/** Sideways and forward for a player who touches no key; null if nothing calls, or not one who flies or only watches, or the player is there. */
	public static float[] steer() {
		ClientPlayerEntity player = MinecraftClient.getInstance().player;
		if (CALLS.isEmpty() || player == null || player.getWorld() != world || !player.isAlive() || player.isSpectator() || player.getAbilities().flying || player.isSleeping()) return null;
		Vec3d to = nearest(player).toCenterPos().subtract(player.getPos());
		return HeartCall.steer(to.x, to.z, player.getYaw());
	}

	/** One long low note, in a loop, from the middle of it; swells when it begins and dies away when nobody calls any more. */
	private static final class Drone extends MovingSoundInstance {
		final BlockPos core;
		private final ClientWorld in;

		Drone(BlockPos core, ClientWorld in) {
			super(HeartThings.DRONE, SoundCategory.BLOCKS, net.minecraft.util.math.random.Random.create());
			this.core = core;
			this.in = in;
			Vec3d at = core.toCenterPos();
			x = at.x; y = at.y; z = at.z;
			repeat = true;
			repeatDelay = 0;
			volume = 0.01f;
		}

		@Override public boolean shouldAlwaysPlay() { return true; }

		@Override
		public void tick() {
			boolean on = drone == this && world == in && CALLS.containsKey(core) && MinecraftClient.getInstance().player instanceof ClientPlayerEntity p && core.equals(nearest(p));
			volume = MathHelper.clamp(volume + (on ? 0.025f : -0.05f), 0, 1);
			if (volume <= 0 || world != in) setDone();
		}
	}

	private HeartPull() {}
}
