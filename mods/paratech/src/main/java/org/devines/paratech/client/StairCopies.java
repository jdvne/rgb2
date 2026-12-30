package org.devines.paratech.client;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.devines.packcore.PackCore;
import org.devines.paratech.world.StaircaseLayout;
import org.devines.paratech.world.Stairwell;

import java.util.ArrayList;
import java.util.List;

/** Draws the others in an endless staircase at the nearest copy of where they are; the rule is {@link Stairwell#shift}. */
public final class StairCopies {
	/** Ticks between looks for a staircase around the viewer. */
	private static final int LOOK = 10;

	/** Where a player was before they were moved to be drawn. */
	private record Real(AbstractClientPlayerEntity player, double y, double prevY, double lastRenderY, double capeY, double prevCapeY) {
		static Real of(AbstractClientPlayerEntity p) { return new Real(p, p.getY(), p.prevY, p.lastRenderY, p.capeY, p.prevCapeY); }

		void move(double up) {
			player.setPosition(player.getX(), y + up, player.getZ());
			player.prevY = prevY + up;
			player.lastRenderY = lastRenderY + up;
			player.capeY = capeY + up;
			player.prevCapeY = prevCapeY + up;
		}
	}

	/** The intact staircase the viewer is in. */
	private static Stairwell well;
	private static boolean shown;

	static void register() {
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			Entity viewer = client.getCameraEntity();
			if (client.world == null || viewer == null || client.world.getPlayers().size() < 2) { well = null; return; }
			if (client.world.getTime() % LOOK != 0 || well != null && holds(viewer) && well.intact(client.world)) return;
			well = null;
			for (Stairwell found : Stairwell.around(client.world, viewer.getPos())) if (!Double.isNaN(Stairwell.progress(found.toLocal(viewer.getPos())))) well = found;
		});
	}

	private static boolean holds(Entity e) { return !Double.isNaN(Stairwell.progress(well.toLocal(e.getPos()))); }

	/**
	 * Draw a frame with the others moved to the copy to be seen. They are really moved, and back afterwards, so that culling, light,
	 * shadow, name and whatever other mods draw on them go along.
	 */
	public static void draw(Runnable frame) {
		List<Real> moved = new ArrayList<>();
		try {
			move(moved);
			frame.run();
		} finally {
			for (Real r : moved) r.move(0);
		}
	}

	private static void move(List<Real> moved) {
		MinecraftClient client = MinecraftClient.getInstance();
		Entity viewer = client.getCameraEntity();
		if (well == null || client.world == null || viewer == null || !well.intact(client.world)) return;
		Vec3d from = well.toLocal(viewer.getPos());
		for (AbstractClientPlayerEntity p : client.world.getPlayers()) {
			if (p == viewer || !(p instanceof OtherClientPlayerEntity) || p.hasVehicle()) continue;
			int up = Stairwell.shift(from, well.toLocal(p.getPos()));
			if (up == 0) continue;
			Real real = Real.of(p);
			moved.add(real);
			real.move(up);
		}
		if (shown == moved.isEmpty()) {
			shown = !shown;
			if (shown) PackCore.signal("paratech:stair_copy");
		}
	}

	/** Somebody's next position has come in. If the loop lifted them, put them up there at once: gliding up would show them passing through the floors. */
	public static void moving(OtherClientPlayerEntity player, Vec3d to) {
		if (well == null || !well.intact(player.getWorld())) return;
		Vec3d last = new Vec3d(player.getLerpTargetX(), player.getLerpTargetY(), player.getLerpTargetZ());
		if (Stairwell.lifted(well.toLocal(last), well.toLocal(to))) lift(player);
	}

	/** Up one turn, along with everything the next frame is worked out from. */
	static void lift(AbstractClientPlayerEntity player) { Real.of(player).move(StaircaseLayout.PERIOD); }

	private StairCopies() {}
}
