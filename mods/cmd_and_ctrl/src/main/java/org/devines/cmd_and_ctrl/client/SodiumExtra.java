package org.devines.cmd_and_ctrl.client;

import org.devines.cmd_and_ctrl.CmdAndCtrl;
import org.devines.cmd_and_ctrl.Setting;

import java.util.List;

/**
 * Sodium Extra's fog settings, by reflection: it has no API, and the pack should run without it. Its "Single Fog" is a distance in chunks, 33
 * being "Off", and counts only while "Multi Dimension Fog" is off. It reads both every frame, and its options screen each time it opens.
 */
final class SodiumExtra {
	private static final String OFF = "33";

	static List<Setting> fogOff() {
		try {
			Object options = Class.forName("me.flashyreese.mods.sodiumextra.client.SodiumExtraClientMod").getMethod("options").invoke(null);
			Object render = options.getClass().getField("renderSettings").get(options);
			var write = options.getClass().getMethod("writeChanges");
			var distance = render.getClass().getField("fogDistance");
			var perDimension = render.getClass().getField("multiDimensionFogControl");
			return List.of(
				new DevineSettings.Simple("sodium-extra.single_fog", () -> get(() -> distance.get(render)), () -> OFF, v -> set(() -> { distance.setInt(render, Integer.parseInt(v)); write.invoke(options); })),
				new DevineSettings.Simple("sodium-extra.multi_dimension_fog", () -> get(() -> perDimension.get(render)), () -> "false", v -> set(() -> { perDimension.setBoolean(render, Boolean.parseBoolean(v)); write.invoke(options); })));
		} catch (ReflectiveOperationException | LinkageError e) {
			CmdAndCtrl.LOGGER.warn("This Sodium Extra is laid out differently: its fog is left alone", e);
			return List.of();
		}
	}

	private interface Read { Object run() throws ReflectiveOperationException; }

	private interface Change { void run() throws ReflectiveOperationException; }

	private static String get(Read read) {
		try { return String.valueOf(read.run()); } catch (ReflectiveOperationException e) { return null; }
	}

	private static void set(Change change) {
		try { change.run(); } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
	}

	private SodiumExtra() {}
}
