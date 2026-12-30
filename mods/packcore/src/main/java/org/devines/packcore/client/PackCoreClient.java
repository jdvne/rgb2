package org.devines.packcore.client;

import net.fabricmc.api.ClientModInitializer;
import org.devines.packcore.Power;
import org.devines.packcore.PowerSetting;

public class PackCoreClient implements ClientModInitializer {
	@Override public void onInitializeClient() { Power.show(PowerSetting.load(PowerSwitch.file())); }
}
