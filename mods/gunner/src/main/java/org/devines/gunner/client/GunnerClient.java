package org.devines.gunner.client;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModItems;

public class GunnerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!Gunner.enabled()) return;
		EntityRendererRegistry.register(ModItems.GRENADE, FlyingItemEntityRenderer::new);
		DoglinRenderer.register();
		GunControl.register();
		ShotView.register();
		GunHud.register();
	}
}
