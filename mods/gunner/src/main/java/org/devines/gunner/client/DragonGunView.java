package org.devines.gunner.client;

import net.minecraft.client.model.ModelData;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.model.ModelPartBuilder;
import net.minecraft.client.model.ModelTransform;
import net.minecraft.client.model.TexturedModelData;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.state.EnderDragonEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Gunner;
import org.devines.gunner.dragon.DragonGuns;
import org.devines.gunner.dragon.DragonGuns.Turret;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The Ender Dragon's miniguns as they are seen: a mount on each shoulder, which turns, a gun on it, which tilts, and its barrels, which spin. {@code tools/gen_gunner_dragon.py} reads the boxes
 * from {@link #build} to paint their texture and draw them on a dragon: run it after a change here.
 */
public final class DragonGunView {
	private static final Identifier TEXTURE = Gunner.id("textures/entity/dragon_gun.png"), DISSOLVING = Identifier.ofVanilla("textures/entity/enderdragon/dragon_exploding.png");

	/** A dragon's render state ({@code mixin/client/DragonStateMixin}), which has one of these. */
	public interface Holder { Shown gunner$guns(); }

	/** The dragon's model, which knows where its back is ({@code mixin/client/DragonBackMixin}). */
	public interface Back { void gunner$toBack(MatrixStack matrices); }

	public static final class Shown {
		boolean armed;
		final float[] yaw = new float[2], pitch = new float[2];
		float spin;
	}

	private static final ModelPart MODEL = build();

	private static ModelPart build() {
		ModelData data = new ModelData();
		var mount = data.getRoot().addChild("mount", ModelPartBuilder.create()
			.uv(0, 0).cuboid(-3.5f, -1, -4, 7, 1, 8)
			.uv(30, 0).cuboid(-1.5f, -4, -1.5f, 3, 3, 3), ModelTransform.NONE);
		var turret = mount.addChild("turret", ModelPartBuilder.create()
			.uv(0, 9).cuboid(-4, -5, -2, 8, 1, 4)
			.uv(44, 0).cuboid(-4, -10, -2, 1, 5, 4)
			.uv(44, 0).cuboid(3, -10, -2, 1, 5, 4), ModelTransform.NONE);
		var gun = turret.addChild("gun", ModelPartBuilder.create()
			.uv(0, 14).cuboid(-2.5f, -2.5f, -6, 5, 5, 14)
			.uv(38, 14).cuboid(-3.5f, -3.5f, 8, 7, 7, 5)
			.uv(44, 26).cuboid(-1.5f, -3.5f, 1, 3, 1, 5), ModelTransform.pivot(0, -8, 0));
		gun.addChild("barrels", ModelPartBuilder.create()
			.uv(44, 33).cuboid(-2.5f, -2.5f, -8, 5, 5, 1)
			.uv(44, 33).cuboid(-2.5f, -2.5f, -17, 5, 5, 1)
			.uv(0, 33).cuboid(-0.5f, -2.3f, -20, 1, 1, 20)
			.uv(0, 33).cuboid(-0.5f, 1.3f, -20, 1, 1, 20)
			.uv(0, 33).cuboid(-2.1f, -1.4f, -20, 1, 1, 20)
			.uv(0, 33).cuboid(-2.1f, 0.4f, -20, 1, 1, 20)
			.uv(0, 33).cuboid(1.1f, -1.4f, -20, 1, 1, 20)
			.uv(0, 33).cuboid(1.1f, 0.4f, -20, 1, 1, 20), ModelTransform.pivot(0, 0, -6));
		return TexturedModelData.of(data, 64, 64).createModel();
	}

	public static void see(EnderDragonEntity dragon, Shown shown, float delta) {
		shown.armed = DragonGuns.armed(dragon);
		if (!shown.armed) return;
		DragonGuns guns = DragonGuns.of(dragon);
		for (int i = 0; i < 2; i++) {
			Turret t = guns.turrets[i];
			shown.yaw[i] = MathHelper.lerp(delta, t.lastYaw, t.yaw);
			shown.pitch[i] = MathHelper.lerp(delta, t.lastPitch, t.pitch);
		}
		shown.spin = MathHelper.lerp(delta, guns.lastSpin, guns.spin);
	}

	/** In the dragon's own space, its model already posed. A dying one's guns dissolve as it does. */
	public static void render(EnderDragonEntityRenderState state, Back dragon, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		Shown shown = ((Holder) state).gunner$guns();
		if (!shown.armed) return;
		if (state.ticksSinceDeath > 0) {
			draw(shown, dragon, matrices, consumers, RenderLayer.getEntityAlpha(DISSOLVING), light, OverlayTexture.DEFAULT_UV, ColorHelper.withAlpha(MathHelper.floor(state.ticksSinceDeath / 200 * 255), -1));
			draw(shown, dragon, matrices, consumers, RenderLayer.getEntityDecal(TEXTURE), light, OverlayTexture.DEFAULT_UV, -1);
		} else draw(shown, dragon, matrices, consumers, RenderLayer.getEntityCutoutNoCull(TEXTURE), light, OverlayTexture.DEFAULT_UV, -1);
	}

	private static void draw(Shown shown, Back dragon, MatrixStack matrices, VertexConsumerProvider consumers, RenderLayer layer, int light, int overlay, int color) {
		ModelPart turret = MODEL.getChild("mount").getChild("turret"), gun = turret.getChild("gun");
		for (int i = 0; i < 2; i++) {
			turret.yaw = shown.yaw[i];
			gun.pitch = shown.pitch[i];
			gun.getChild("barrels").roll = i == 0 ? shown.spin : -shown.spin;
			matrices.push();
			dragon.gunner$toBack(matrices);
			matrices.translate((i == 0 ? 1 : -1) * DragonGuns.SIDE / 16, 1 / 16f, DragonGuns.ALONG / 16);
			matrices.scale(DragonGuns.SCALE, DragonGuns.SCALE, DragonGuns.SCALE);
			MODEL.render(matrices, consumers.getBuffer(layer), light, overlay, color);
			matrices.pop();
		}
	}

	/** Where the barrels of one end, as this client draws them. */
	static Vec3d muzzle(EnderDragonEntity dragon, boolean second, float delta) {
		var frames = dragon.frameTracker;
		Turret t = DragonGuns.of(dragon).turrets[second ? 1 : 0];
		float bend = MathHelper.wrapDegrees(frames.getLerpedFrame(5, delta).yRot() - frames.getLerpedFrame(10, delta).yRot());
		Matrix4f back = DragonGuns.back(frames.getLerpedFrame(7, delta).yRot(), frames.getLerpedFrame(5, delta).y() - frames.getLerpedFrame(10, delta).y(), bend, MathHelper.lerp(delta, dragon.prevWingPosition, dragon.wingPosition));
		Vector3f end = back.transformPosition(t.end());
		return dragon.getLerpedPos(delta).add(new Vec3d(end));
	}

	private DragonGunView() {}
}
