package org.devines.paratech.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ModelTransformationMode;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.storage.StorageBlockEntity;

/** Shows what a container holds on its four sides. A catalog goes through its items, one a second. */
final class ContainerRenderer implements BlockEntityRenderer<StorageBlockEntity> {
	ContainerRenderer(BlockEntityRendererFactory.Context context) {}

	@Override
	public void render(StorageBlockEntity be, float delta, MatrixStack matrices, VertexConsumerProvider consumers, int light, int overlay) {
		World world = be.getWorld();
		if (world == null || be.shown().isEmpty()) return;
		ItemStack stack = be.shown().get((int) (world.getTime() / 20 % be.shown().size()));
		if (be.shown().size() > 1 && PackCore.hasSignalListeners()) PackCore.signal("paratech:catalog_shown");
		for (Direction side : Direction.Type.HORIZONTAL) {
			BlockPos front = be.getPos().offset(side);
			if (world.getBlockState(front).isOpaqueFullCube()) continue;
			matrices.push();
			matrices.translate(0.5, 0.5, 0.5);
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180 - side.getPositiveHorizontalDegrees()));
			matrices.translate(0, 0, -0.505);
			matrices.scale(0.5f, 0.5f, 0.04f);
			MinecraftClient.getInstance().getItemRenderer().renderItem(stack, ModelTransformationMode.FIXED, WorldRenderer.getLightmapCoordinates(world, front), overlay, matrices, consumers, world, 0);
			matrices.pop();
		}
	}
}
