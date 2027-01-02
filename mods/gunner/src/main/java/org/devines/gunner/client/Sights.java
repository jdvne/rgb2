package org.devines.gunner.client;

import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import org.devines.gunner.Gun;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;

/** Where each gun goes to be looked along. {@code tools/gen_gunner_models.py} works that out from the sights it models, so the top of the front one covers what is hit. */
final class Sights {
	/** @param turn degrees about the upright axis, before the move */
	private record Aim(float turn, float x, float y, float z) {}
	private static final Map<Gun, Aim> AIMS = new EnumMap<>(Gun.class);

	static {
		try (var in = new InputStreamReader(Sights.class.getResourceAsStream("/assets/gunner/aim.json"), StandardCharsets.UTF_8)) {
			var all = JsonParser.parseReader(in).getAsJsonObject();
			for (Gun g : Gun.values()) if (all.has(g.id)) {
				var a = all.getAsJsonArray(g.id);
				AIMS.put(g, new Aim(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat(), a.get(3).getAsFloat()));
			}
		} catch (IOException e) { throw new UncheckedIOException(e); }
	}

	/** Raises the gun this far, and keeps it steady: it no longer trails the view or sways with each step, or its sights would point beside what is hit. */
	static void raise(MatrixStack matrices, Gun gun, boolean left, float share, float delta) {
		Aim a = AIMS.get(gun);
		if (a == null || share == 0) return;
		MinecraftClient client = MinecraftClient.getInstance();
		ClientPlayerEntity p = client.player;
		// HeldItemRenderer.renderItem and GameRenderer.bobView, backward
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-share * 0.1f * (p.getYaw(delta) - MathHelper.lerp(delta, p.lastRenderYaw, p.renderYaw))));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-share * 0.1f * (p.getPitch(delta) - MathHelper.lerp(delta, p.lastRenderPitch, p.renderPitch))));
		if (client.options.getBobView().getValue()) {
			float step = -(p.distanceMoved + (p.distanceMoved - p.lastDistanceMoved) * delta) * (float) Math.PI, by = share * MathHelper.lerp(delta, p.prevStrideDistance, p.strideDistance);
			matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-5 * Math.abs(MathHelper.cos(step - 0.2f) * by)));
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-3 * MathHelper.sin(step) * by));
			matrices.translate(-0.5f * MathHelper.sin(step) * by, Math.abs(MathHelper.cos(step) * by), 0);
		}
		int side = left ? -1 : 1;
		matrices.translate(share * a.x * side, share * a.y, share * a.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(share * a.turn * side));
	}

	private Sights() {}
}
