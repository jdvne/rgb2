package org.devines.cheloniculture.client;

import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.World;
import org.devines.cheloniculture.automation.NurseryBlockEntity;
import org.devines.cheloniculture.automation.StoredTurtle;

import java.util.List;

/** The hatchlings seen through the nursery glass, shuffling about on its sand. */
public class NurseryRenderer implements BlockEntityRenderer<NurseryBlockEntity> {
	@Override
	public void render(NurseryBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		World world = be.getWorld();
		if (world == null || !be.isMaster()) return;
		List<StoredTurtle> turtles = be.occupants();
		float time = (world.getTime() + tickDelta) / 60f;
		int lit = WorldRenderer.getLightmapCoordinates(world, be.getPos().up(2));
		for (int i = 0; i < Math.min(8, turtles.size()); i++) {
			float angle = time * (i % 2 == 0 ? 1 : -1) + i * 1.7f;
			matrices.push();
			// three columns by three rows on the 2x2 floor
			matrices.translate(0.45 + (i % 3) * 0.55 + Math.cos(angle) * 0.1, 0.5, 0.45 + (i / 3) * 0.55 + Math.sin(angle) * 0.1);
			TurtleDummies.draw(turtles.get(i), world, (float) Math.toDegrees(-angle) + (i % 2 == 0 ? 0 : 180), 0.75f, matrices, consumers, lit);
			matrices.pop();
		}
	}

	@Override public boolean rendersOutsideBoundingBox(NurseryBlockEntity be) { return true; }
}
