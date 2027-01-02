package org.devines.gunner.client;

import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screen.ingame.HandledScreens;
import net.minecraft.client.render.entity.EmptyEntityRenderer;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModItems;
import org.devines.gunner.screen.SatchelScreenHandler;

public class GunnerClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		if (!Gunner.enabled()) return;
		EntityRendererRegistry.register(ModItems.GRENADE, FlyingItemEntityRenderer::new);
		EntityRendererRegistry.register(ModItems.BULLET, EmptyEntityRenderer::new);
		DoglinRenderer.register();
		Holders.register();
		BombSuitRenderer.register();
		SatchelRenderer.register();
		HandledScreens.register(SatchelScreenHandler.TYPE, SatchelScreen::new);
		GunControl.register();
		MoveControl.register();
		ShotView.register();
		GunHud.register();
	}
}
