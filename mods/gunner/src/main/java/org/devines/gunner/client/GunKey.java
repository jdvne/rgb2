package org.devines.gunner.client;

import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * A key that only matters with a gun in hand, so it may share a button with another: firing is on the attack button and the scope on the use button
 * until someone rebinds them. Vanilla knows one key binding a button; {@code mixin/client/KeyBindingMixin} leaves that to the other one and tells
 * these separately.
 */
public final class GunKey extends KeyBinding {
	public static final List<GunKey> ALL = new ArrayList<>();
	private InputUtil.Key bound;

	GunKey(String name, InputUtil.Type type, int code) {
		super("key.gunner." + name, type, code, "key.categories.gunner");
		bound = getDefaultKey();
		ALL.add(this);
		KeyBindingHelper.registerKeyBinding(this);
	}

	@Override
	public void setBoundKey(InputUtil.Key key) {
		super.setBoundKey(key);
		bound = key;
	}

	public boolean isOn(InputUtil.Key key) { return bound.equals(key) && !isUnbound(); }

	public boolean sharesWith(KeyBinding other) { return getBoundKeyTranslationKey().equals(other.getBoundKeyTranslationKey()); }
}
