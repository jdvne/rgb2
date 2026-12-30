package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.network.ClientPlayerEntity;
import org.devines.paratech.world.StairLift;

/**
 * The player's own way through the loop of an endless staircase: up one turn between two ticks, with where they were last tick and their cape moved
 * along, so no frame shows it. The other half is {@link StairLift}. At the end of the tick the server has already been sent the step into the loop.
 */
final class OwnLift {
	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			ClientPlayerEntity player = client.player;
			if (player == null || client.world == null || client.isPaused() || client.getCameraEntity() != player || !StairLift.lifts(player, 0) || !ClientPlayNetworking.canSend(StairLift.Lifted.ID)) return;
			ClientPlayNetworking.send(new StairLift.Lifted());
			StairCopies.lift(player);
		});
	}

	private OwnLift() {}
}
