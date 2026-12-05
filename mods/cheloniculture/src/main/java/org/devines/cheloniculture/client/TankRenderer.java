package org.devines.cheloniculture.client;

import net.minecraft.block.Blocks;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.devines.cheloniculture.automation.StoredTurtle;
import org.devines.cheloniculture.automation.TankBlockEntity;
import org.devines.cheloniculture.automation.TankShape;
import org.devines.packcore.PackCore;

import java.util.List;

/** The tank's stored turtles, drawn paddling in the water and basking on the sand. They are not entities. */
public class TankRenderer implements BlockEntityRenderer<TankBlockEntity> {
	@Override
	public void render(TankBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		TankShape shape = be.shape();
		World world = be.getWorld();
		List<StoredTurtle> turtles = be.turtles();
		if (shape == null || world == null || turtles.isEmpty()) return;
		if (PackCore.hasSignalListeners()) PackCore.signal("cheloniculture:tank_turtles");
		int cols = shape.width() / 2, count = Math.min(turtles.size(), shape.capacity());
		float time = (world.getTime() + tickDelta) / 40f;
		BlockPos origin = be.getPos();
		for (int i = 0; i < count; i++) {
			// one 2x2 square per turtle, circling slowly inside it
			float angle = time * (i % 2 == 0 ? 1 : -1) + i * 2.4f;
			double x = shape.min().getX() + (i % cols) * 2 + 1 + Math.cos(angle) * 0.4;
			double z = shape.min().getZ() + (i / cols) * 2 + 1 + Math.sin(angle) * 0.4;
			BlockPos cell = BlockPos.ofFloored(x, shape.min().getY(), z);
			double y = shape.min().getY() + ((world.getBlockState(cell).isOf(Blocks.WATER) || world.getBlockState(cell).isOf(Blocks.LAVA)) ? 0.55 + Math.sin(angle * 2) * 0.08 : 1.0);
			float yaw = (float) Math.toDegrees(-angle) + (i % 2 == 0 ? 0 : 180);
			matrices.push();
			matrices.translate(x - origin.getX(), y - origin.getY(), z - origin.getZ());
			TurtleDummies.draw(turtles.get(i), world, yaw, 0.7f, matrices, consumers, WorldRenderer.getLightmapCoordinates(world, cell.up()));
			matrices.pop();
		}
	}

	@Override public boolean rendersOutsideBoundingBox(TankBlockEntity be) { return true; }

	@Override public int getRenderDistance() { return 96; }
}
