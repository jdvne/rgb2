package org.devines.cheloniculture.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.ColorHelper;
import org.devines.cheloniculture.Cheloniculture;

import java.util.HashMap;
import java.util.Map;

/** Gray copies of textures, made when first needed: turtles the player hasn't scanned are drawn in them. */
public final class Grayscale {
	private static final Map<Identifier, Identifier> MADE = new HashMap<>();
	/** True while a gray turtle is drawn; everything a turtle wears asks {@link #texture}. */
	static boolean on;

	/** The texture to draw with: this one, or its gray copy. */
	public static Identifier texture(Identifier id) { return on ? MADE.computeIfAbsent(id, Grayscale::make) : id; }

	public static boolean isOn() { return on; }

	/** Draws what has been added so far, and what comes next darkened (or as it is again). */
	static void dim(VertexConsumerProvider vertices, boolean dark) {
		if (vertices instanceof VertexConsumerProvider.Immediate now) now.draw();
		float c = dark ? 0.35f : 1;
		RenderSystem.setShaderColor(c, c, c, 1);
	}

	private static Identifier make(Identifier id) {
		MinecraftClient client = MinecraftClient.getInstance();
		try (var in = client.getResourceManager().open(id)) {
			NativeImage image = NativeImage.read(in);
			for (int y = 0; y < image.getHeight(); y++) for (int x = 0; x < image.getWidth(); x++) {
				int c = image.getColorArgb(x, y);
				int light = (ColorHelper.getRed(c) * 30 + ColorHelper.getGreen(c) * 59 + ColorHelper.getBlue(c) * 11) / 100, gray = 24 + light * 45 / 100;
				image.setColorArgb(x, y, ColorHelper.getArgb(ColorHelper.getAlpha(c), gray, gray, gray));
			}
			Identifier out = Identifier.of(Cheloniculture.MOD_ID, "gray/" + id.getNamespace() + "/" + id.getPath());
			client.getTextureManager().registerTexture(out, new NativeImageBackedTexture(image));
			return out;
		} catch (java.io.IOException e) {
			return id;
		}
	}

	private Grayscale() {}
}
