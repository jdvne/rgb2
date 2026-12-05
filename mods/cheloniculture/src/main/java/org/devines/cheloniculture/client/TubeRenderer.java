package org.devines.cheloniculture.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.Direction;
import org.joml.Quaternionf;
import org.devines.cheloniculture.automation.Cargo;
import org.devines.cheloniculture.automation.TubeBlock;
import org.devines.cheloniculture.automation.TubeBlockEntity;
import org.devines.packcore.PackCore;

/** The turtle crawling (or eggs sliding) through a tube, and the water in a filled one ({@link TubeWater}). */
public class TubeRenderer implements BlockEntityRenderer<TubeBlockEntity> {
	/** Level: face the way it goes, back up. Climbing or diving: keep facing {@code facing} and just pitch the nose. */
	private static Quaternionf orientation(Direction going, Direction facing) {
		Direction level = going.getAxis().isHorizontal() ? going : facing;
		Quaternionf q = new Quaternionf().rotationY((float) Math.toRadians(-level.getPositiveHorizontalDegrees()));
		if (going.getAxis().isVertical()) q.rotateX((float) (going == Direction.UP ? -Math.PI / 2 : Math.PI / 2));
		return q;
	}

	@Override
	public void render(TubeBlockEntity be, float tickDelta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		if (be.getWorld() != null) TubeWater.render(be.getWorld(), be.getPos(), be.getCachedState(), matrices, consumers, light);
		Cargo cargo = be.cargo();
		if (cargo == null || be.getWorld() == null) return;
		if (PackCore.hasSignalListeners()) PackCore.signal("cheloniculture:tube_cargo");
		// first half: from the face it came in by to the middle; second half: out toward where it goes next
		float at = Math.min(1f, (be.progress() + tickDelta) / TubeBlock.ticksPerBlock(be.getCachedState())) - 0.5f;
		Direction d = at < 0 ? be.heading() : be.exit();
		if (d == null) { d = be.heading(); at = 0; } // waiting: sit in the middle
		matrices.push();
		matrices.translate(0.5 + d.getOffsetX() * at, 0.5 + d.getOffsetY() * at, 0.5 + d.getOffsetZ() * at);
		if (cargo.turtle().isPresent()) {
			float scale = cargo.small() ? 0.9f : 0.5f;
			// turn smoothly (the shortest way) from how it came in to how it will leave, around the middle of the block
			Direction facing = be.facing(), next = be.exit() == null ? be.heading() : be.exit();
			float blend = Math.max(0f, Math.min(1f, (Math.min(1f, (be.progress() + tickDelta) / TubeBlock.ticksPerBlock(be.getCachedState())) - 0.3f) / 0.4f));
			matrices.multiply(orientation(be.heading(), facing).slerp(orientation(next, facing), blend));
			matrices.translate(0, cargo.small() ? -0.06 : -0.1, 0);
			TurtleDummies.crawl(cargo.turtle().get(), be.getWorld());
			TurtleDummies.draw(cargo.turtle().get(), be.getWorld(), 0, scale, TurtleDummies.tubeSize(cargo.turtle().get()), matrices, consumers, light);
		} else {
			matrices.scale(0.5f, 0.5f, 0.5f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(new ItemStack(Items.TURTLE_EGG), ModelTransformationMode.FIXED,
				light, overlay, matrices, consumers, be.getWorld(), 0);
		}
		matrices.pop();
	}
}
