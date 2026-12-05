package org.devines.cheloniculture.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.automation.StoredTurtle;

import java.util.Map;
import java.util.WeakHashMap;

/** Draws a stored turtle with the vanilla renderer, using a throwaway client entity that is never added to the world. */
final class TurtleDummies {
	private static final Map<StoredTurtle, TurtleEntity> CACHE = new WeakHashMap<>();

	private static final float MAX_SIZE = 1.5f;
	/** Tubes are tighter than machines: giants (large, ancient) shrink to just above a normal turtle there. */
	static final float TUBE_MAX_SIZE = 1.1f;

	/** How big a type is drawn in a tube. The World turtle carries elephants and a disc, so it goes in at half a turtle. */
	static float tubeSize(StoredTurtle data) {
		return data.genome().turtleType() == org.devines.cheloniculture.genetics.TurtleTypes.WORLD ? 0.5f : TUBE_MAX_SIZE;
	}

	/** A cached stand-in entity showing this turtle, or null. */
	static TurtleEntity get(StoredTurtle data, World world) {
		TurtleEntity t = CACHE.get(data);
		if (t == null || t.getWorld() != world) {
			t = EntityType.TURTLE.create(world, SpawnReason.LOAD);
			if (t == null) return null;
			t.setAttached(ModAttachments.GENOME, data.genome());
			if (data.tagSide().isPresent()) t.setAttached(ModAttachments.TAG_SIDE, data.tagSide().get());
			t.setBaby(data.baby());
			CACHE.put(data, t);
		}
		return t;
	}

	/** Paddle the stand-in's legs, once per game tick. */
	static void crawl(StoredTurtle data, World world) {
		TurtleEntity t = get(data, world);
		if (t == null || t.age == (int) world.getTime()) return;
		t.age = (int) world.getTime();
		t.setOnGround(true);
		t.limbAnimator.updateLimbs(0.6f, 1f, 1f);
	}

	static void draw(StoredTurtle data, World world, float yaw, float scale, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		draw(data, world, yaw, scale, MAX_SIZE, matrices, consumers, light);
	}

	static void draw(StoredTurtle data, World world, float yaw, float scale, float maxSize, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		TurtleEntity t = get(data, world);
		if (t == null) return;
		// type size shows in machines too, capped so giants stay roughly inside the glass and tubes
		float sized = scale * Math.min(maxSize, data.genome().turtleType().size());
		matrices.push();
		matrices.scale(sized, sized, sized);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yaw));
		var dispatcher = MinecraftClient.getInstance().getEntityRenderDispatcher();
		dispatcher.setRenderShadows(false);
		dispatcher.render(t, 0, 0, 0, 0f, matrices, consumers, light);
		dispatcher.setRenderShadows(true);
		matrices.pop();
	}

	private TurtleDummies() {}
}
