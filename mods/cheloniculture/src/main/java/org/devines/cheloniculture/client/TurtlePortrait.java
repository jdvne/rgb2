package org.devines.cheloniculture.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.TurtleType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Draws a type as the real turtle model with its texture, seen from above and to the side. Dummies are never spawned. */
public final class TurtlePortrait {
	private static final Map<String, TurtleEntity> DUMMIES = new HashMap<>();
	private static World world;

	public static void draw(DrawContext ctx, TurtleType type, int x, int y, int width, int height) { draw(ctx, type, x, y, width, height, false); }

	/** @param gray in shades of gray: one the player hasn't scanned */
	public static void draw(DrawContext ctx, TurtleType type, int x, int y, int width, int height, boolean gray) {
		World current = MinecraftClient.getInstance().world;
		if (current == null) return;
		if (current != world) { DUMMIES.clear(); world = current; }
		TurtleEntity turtle = DUMMIES.computeIfAbsent(type.id(), id -> {
			TurtleEntity t = EntityType.TURTLE.create(current, SpawnReason.COMMAND);
			t.setAttached(ModAttachments.GENOME, Genome.of(type, List.of(), Map.of(), false));
			t.bodyYaw = t.prevBodyYaw = t.headYaw = t.prevHeadYaw = 135f;
			t.setYaw(135f);
			return t;
		});
		float size = Math.min(width, height) * 0.52f;
		Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI).rotateX((float) Math.toRadians(-40));
		ctx.draw();
		Grayscale.on = gray;
		try { InventoryScreen.drawEntity(ctx, x + width / 2f, y + height / 2f, size, new Vector3f(0, 0.15f, 0), rotation, null, turtle); }
		finally { Grayscale.on = false; }
		ctx.draw();
	}

	private TurtlePortrait() {}
}
