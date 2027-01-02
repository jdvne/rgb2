package org.devines.cmd_and_ctrl.client;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.GameOptions;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.SimpleOption;
import net.minecraft.client.util.InputUtil;
import net.minecraft.sound.SoundCategory;
import org.devines.cmd_and_ctrl.Setting;
import org.devines.cmd_and_ctrl.mixin.client.SimpleOptionAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** The devine preferences (issue #101): one line a setting. */
final class DevineSettings {
	private static final String LEFT = "key.mouse.left", RIGHT = "key.mouse.right";

	static List<Setting> all(GameOptions options) {
		List<Setting> all = new ArrayList<>(List.of(
			// Gunner's keys that share a button with attack and use
			follower("key.gunner.fire", options.attackKey, RIGHT),
			follower("key.gunner.scope", options.useKey, LEFT),
			key(options.attackKey, RIGHT),
			key(options.useKey, LEFT),
			option("fov", options.getFov(), Integer::valueOf, 110), // Quake Pro
			option("bobView", options.getBobView(), Boolean::valueOf, false),
			option("guiScale", options.getGuiScale(), Integer::valueOf, 3),
			volume(options, SoundCategory.MASTER, 0.5),
			volume(options, SoundCategory.WEATHER, 0.1),
			volume(options, SoundCategory.MUSIC, 0.0)));
		if (FabricLoader.getInstance().isModLoaded("sodium-extra")) all.addAll(SodiumExtra.fogOff());
		return all;
	}

	record Simple(String id, Supplier<String> getter, Supplier<String> wanted, Consumer<String> setter) implements Setting {
		@Override public @Nullable String get() { return getter.get(); }

		@Override public @Nullable String preferred() { return wanted.get(); }

		@Override public void set(String value) { setter.accept(value); }
	}

	private static <T> Setting option(String id, SimpleOption<T> option, Function<String, T> parse, T preferred) {
		return new Simple(id, () -> String.valueOf(option.getValue()), () -> String.valueOf(preferred), text -> {
			T value = parse.apply(text);
			option.setValue(value);
			if (!option.getValue().equals(value)) ((SimpleOptionAccessor) (Object) option).cmdctrl$setValue(value);
		});
	}

	private static Setting volume(GameOptions options, SoundCategory category, double preferred) {
		return option("soundCategory_" + category.getName(), options.getSoundVolumeOption(category), Double::valueOf, preferred);
	}

	private static Setting key(KeyBinding key, String preferred) {
		return new Simple(key.getTranslationKey(), key::getBoundKeyTranslationKey, () -> preferred, button -> key.setBoundKey(InputUtil.fromTranslationKey(button)));
	}

	/** Another mod's key, that goes along only while it is on the same button as {@code leader}: one put elsewhere stays there. */
	private static Setting follower(String id, KeyBinding leader, String preferred) {
		return new Simple(id, () -> KeyBinding.byId(id) == null ? null : KeyBinding.byId(id).getBoundKeyTranslationKey(),
			() -> KeyBinding.byId(id) != null && KeyBinding.byId(id).getBoundKeyTranslationKey().equals(leader.getBoundKeyTranslationKey()) ? preferred : null,
			button -> KeyBinding.byId(id).setBoundKey(InputUtil.fromTranslationKey(button)));
	}

	/** After a switch or a revert: the keys take effect, and options.txt is written by the game itself. */
	static void done(MinecraftClient client) {
		KeyBinding.updateKeysByCode();
		KeyBinding.unpressAll();
		client.options.write();
		client.onResolutionChanged(); // the GUI scale, and the menu anew with the other label on the button
	}

	private DevineSettings() {}
}
