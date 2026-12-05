package org.devines.cheloniculture.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.behavior.TurtleBrain;

/**
 * A guardian turtle's laser, drawn exactly like a vanilla guardian's (same texture, the same purple-to-yellow ramp as it
 * charges, the same spin), from the turtle's eyes to the middle of its target. The server says who it is aiming at and
 * since when through {@link ModAttachments#BEAM}.
 */
public final class GuardianBeam {
	private static final RenderLayer LAYER = RenderLayer.getEntityCutoutNoCull(Identifier.ofVanilla("textures/entity/guardian_beam.png"));

	public static void register() {
		WorldRenderEvents.AFTER_ENTITIES.register(GuardianBeam::renderAll);
	}

	private static void renderAll(WorldRenderContext context) {
		ClientWorld world = context.world();
		VertexConsumerProvider consumers = context.consumers();
		MatrixStack matrices = context.matrixStack();
		if (world == null || consumers == null || matrices == null) return;
		float delta = context.tickCounter().getTickDelta(false);
		Vec3d camera = context.camera().getPos();
		for (Entity e : world.getEntities()) {
			if (!(e instanceof TurtleEntity t)) continue;
			Long beam = t.getAttached(ModAttachments.BEAM);
			if (beam == null) continue;
			Entity target = world.getEntityById((int) (beam >>> 32));
			if (target == null) continue;
			long started = beam & 0xFFFFFFFFL;
			float ticks = Math.max(0, (world.getTime() & 0xFFFFFFFFL) - started) + delta;
			float progress = Math.min(1f, ticks / TurtleBrain.BEAM_TICKS);
			Vec3d from = lerped(t, delta).add(0, t.getStandingEyeHeight(), 0);
			Vec3d to = lerped(target, delta).add(0, target.getHeight() * 0.5, 0);
			matrices.push();
			matrices.translate(from.x - camera.x, from.y - camera.y, from.z - camera.z);
			Vec3d d = to.subtract(from);
			// vanilla draws a block past the target; this stops at the near side of its body, so seen through the target's eyes it lands on them
			float length = (float) Math.max(0.1, d.length() - target.getWidth() * 0.5);
			render(matrices, consumers.getBuffer(LAYER), d, length, ticks, progress, ticks * 0.5f % 1f);
			matrices.pop();
		}
	}

	private static Vec3d lerped(Entity e, float delta) {
		return new Vec3d(MathHelper.lerp(delta, e.lastRenderX, e.getX()), MathHelper.lerp(delta, e.lastRenderY, e.getY()), MathHelper.lerp(delta, e.lastRenderZ, e.getZ()));
	}

	/** Vanilla's {@code GuardianEntityRenderer.renderBeam} (private there), drawn {@code h} blocks long. */
	private static void render(MatrixStack matrices, VertexConsumer vc, Vec3d vec, float h, float beamTicks, float progress, float scroll) {
		vec = vec.normalize();
		float i = (float) Math.acos(vec.y);
		float j = (float) (Math.PI / 2) - (float) Math.atan2(vec.z, vec.x);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(j * (180f / (float) Math.PI)));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(i * (180f / (float) Math.PI)));
		float k = beamTicks * 0.05f * -1.5f;
		float l = progress * progress;
		int r = 64 + (int) (l * 191f), g = 32 + (int) (l * 191f), b = 128 - (int) (l * 64f);
		float r1 = MathHelper.cos(k + (float) (Math.PI * 3.0 / 4.0)) * 0.282f, s1 = MathHelper.sin(k + (float) (Math.PI * 3.0 / 4.0)) * 0.282f;
		float r2 = MathHelper.cos(k + (float) (Math.PI / 4)) * 0.282f, s2 = MathHelper.sin(k + (float) (Math.PI / 4)) * 0.282f;
		float r3 = MathHelper.cos(k + (float) Math.PI * 5f / 4f) * 0.282f, s3 = MathHelper.sin(k + (float) Math.PI * 5f / 4f) * 0.282f;
		float r4 = MathHelper.cos(k + (float) Math.PI * 7f / 4f) * 0.282f, s4 = MathHelper.sin(k + (float) Math.PI * 7f / 4f) * 0.282f;
		float a1 = MathHelper.cos(k + (float) Math.PI) * 0.2f, b1 = MathHelper.sin(k + (float) Math.PI) * 0.2f;
		float a2 = MathHelper.cos(k) * 0.2f, b2 = MathHelper.sin(k) * 0.2f;
		float a3 = MathHelper.cos(k + (float) (Math.PI / 2)) * 0.2f, b3 = MathHelper.sin(k + (float) (Math.PI / 2)) * 0.2f;
		float a4 = MathHelper.cos(k + (float) (Math.PI * 3.0 / 2.0)) * 0.2f, b4 = MathHelper.sin(k + (float) (Math.PI * 3.0 / 2.0)) * 0.2f;
		float v0 = -1f + scroll, v1 = v0 + h * 2.5f;
		MatrixStack.Entry m = matrices.peek();
		vertex(vc, m, a1, h, b1, r, g, b, 0.4999f, v1);
		vertex(vc, m, a1, 0, b1, r, g, b, 0.4999f, v0);
		vertex(vc, m, a2, 0, b2, r, g, b, 0f, v0);
		vertex(vc, m, a2, h, b2, r, g, b, 0f, v1);
		vertex(vc, m, a3, h, b3, r, g, b, 0.4999f, v1);
		vertex(vc, m, a3, 0, b3, r, g, b, 0.4999f, v0);
		vertex(vc, m, a4, 0, b4, r, g, b, 0f, v0);
		vertex(vc, m, a4, h, b4, r, g, b, 0f, v1);
		float am = MathHelper.floor(beamTicks) % 2 == 0 ? 0.5f : 0f;
		vertex(vc, m, r1, h, s1, r, g, b, 0.5f, am + 0.5f);
		vertex(vc, m, r2, h, s2, r, g, b, 1f, am + 0.5f);
		vertex(vc, m, r4, h, s4, r, g, b, 1f, am);
		vertex(vc, m, r3, h, s3, r, g, b, 0.5f, am);
	}

	private static void vertex(VertexConsumer vc, MatrixStack.Entry m, float x, float y, float z, int r, int g, int b, float u, float v) {
		vc.vertex(m, x, y, z).color(r, g, b, 255).texture(u, v).overlay(OverlayTexture.DEFAULT_UV)
			.light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(m, 0f, 1f, 0f);
	}

	private GuardianBeam() {}
}
