package org.devines.gunner;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;

/** Who has had a gun. Saved, and never forgotten: crafting, finding, being given one all count, once it is in the inventory ({@code GunItem.inventoryTick}). */
public final class Arsenal {
	/** Whether this player has ever had a gun. */
	public static boolean hasHadGun(PlayerEntity player) { return player.hasAttached(ModData.ARMED_SINCE); }

	/** The Overworld's time ({@code getTime}) when this player first had one; -1 if never. */
	public static long since(PlayerEntity player) { return player.getAttachedOrElse(ModData.ARMED_SINCE, -1L); }

	/** Whether anybody in this world ever has, online or not. */
	public static boolean anyoneHasHadGun(MinecraftServer server) { return server.getOverworld().hasAttached(ModData.ARMED_SINCE); }

	public static void obtained(ServerPlayerEntity player) {
		if (hasHadGun(player)) return;
		long now = player.server.getOverworld().getTime();
		player.setAttached(ModData.ARMED_SINCE, now);
		if (!anyoneHasHadGun(player.server)) player.server.getOverworld().setAttached(ModData.ARMED_SINCE, now);
	}

	/** As if this player never had one. For commands and tests; the world's own mark stays. */
	public static void forget(ServerPlayerEntity player) { player.removeAttached(ModData.ARMED_SINCE); }

	private Arsenal() {}
}
