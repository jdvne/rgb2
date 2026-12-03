package org.devines.tryitout.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.devines.packcore.PackCore;
import org.devines.tryitout.Sandbox;
import org.devines.tryitout.TryItOut;
import org.devines.tryitout.Tutorial;
import org.lwjgl.glfw.GLFW;

/** H opens the tutorial menu; J moves to the next step. The guide panel shows the current step while you are in the sandbox. */
public class TryItOutClient implements ClientModInitializer {
	/** Last step the server confirmed, for the guide panel and to preselect it in the menu. */
	static Identifier activeTutorial;
	static int activeStep = -1;
	static boolean guideVisible = true;

	@Override
	public void onInitializeClient() {
		if (!PackCore.isEnabled(TryItOut.MOD_ID)) return;
		KeyBinding open = KeyBindingHelper.registerKeyBinding(new KeyBinding("tryitout.key.open", GLFW.GLFW_KEY_H, "tryitout.key.category"));
		KeyBinding next = KeyBindingHelper.registerKeyBinding(new KeyBinding("tryitout.key.next", GLFW.GLFW_KEY_J, "tryitout.key.category"));

		ClientPlayNetworking.registerGlobalReceiver(TryItOut.ProgressPayload.ID, (payload, ctx) -> {
			if (payload.step() < 0) { activeTutorial = null; activeStep = -1; PackCore.signal("tryitout:left"); return; }
			activeTutorial = payload.tutorial();
			activeStep = payload.step();
			guideVisible = true;
			Tutorial t = TryItOut.get(payload.tutorial());
			if (t == null || payload.step() >= t.steps().size()) return;
			if (t.steps().get(payload.step()).kind() == Tutorial.Kind.SCENE) PackCore.signal("tryitout:scene");
			else PackCore.signal("tryitout:action");
		});
		ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> { activeTutorial = null; activeStep = -1; });
		HudRenderCallback.EVENT.register((ctx, tick) -> GuideHud.render(ctx));

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			while (open.wasPressed()) openMenu(mc);
			while (next.wasPressed()) next(mc);
		});
	}

	static boolean inSandbox(MinecraftClient mc) { return mc.world != null && mc.world.getRegistryKey() == Sandbox.WORLD; }

	static Tutorial active() { return activeTutorial == null ? null : TryItOut.get(activeTutorial); }

	/** The next step: a text step only changes what the guide shows; a scene or action asks the server to run it. */
	static void next(MinecraftClient mc) {
		Tutorial t = active();
		if (mc.player == null || t == null || !inSandbox(mc)) return;
		int n = activeStep + 1;
		if (activeStep >= 0 && activeStep < t.steps().size()) Progress.set(t, activeStep, true); // moving past it = done
		if (n >= t.steps().size()) {
			mc.player.sendMessage(Text.translatable("tryitout.msg.finished", Text.keybind("tryitout.key.open")).formatted(Formatting.GRAY), true);
			return;
		}
		if (t.steps().get(n).kind() == Tutorial.Kind.TEXT) {
			activeStep = n;
			guideVisible = true;
			PackCore.signal("tryitout:next");
		} else {
			ClientPlayNetworking.send(new TryItOut.RunPayload(t.id(), n));
		}
	}

	public static void openMenu(MinecraftClient mc) {
		if (mc.player == null || mc.interactionManager == null) return;
		if (!ClientPlayNetworking.canSend(TryItOut.RunPayload.ID)) {
			mc.player.sendMessage(Text.translatable("tryitout.msg.no_server").formatted(Formatting.GRAY), true);
			return;
		}
		mc.setScreen(new TutorialScreen());
	}
}
