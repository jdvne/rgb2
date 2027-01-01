package org.devines.paratech.data;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

/**
 * How much an Anomalous Data Tool shows of what is on it: a light round its display for each kind of data, and a core, shown on the display, that wakes up as the tiers add up.
 * Worked out from whatever kinds and tiers {@link AnomalyData} has, so new ones need nothing here. The pictures are in {@code tools/handhelds.py}.
 */
public final class DataToolLook {
	/** Lights round the display, and the core's last stage (0 is off). Each has a model for every number up to this. */
	public static final int LIGHTS = 8, STAGES = 5;
	/** The share of all tiers from which the core is at stage 2, 3 and 4. Any data at all is stage 1, and only everything is {@link #STAGES}. */
	private static final double[] SHARES = {0.2, 0.4, 0.7};
	private static final int ALL_KINDS = kinds(List.of(AnomalyData.values())), ALL_TIERS = tiers(List.of(AnomalyData.values()));

	private static int kinds(Collection<AnomalyData> data) { return (int) data.stream().map(AnomalyData::kind).distinct().count(); }

	/** The highest tier of each kind, added up. */
	private static int tiers(Collection<AnomalyData> data) { return data.stream().collect(Collectors.toMap(AnomalyData::kind, d -> d.tier, Math::max)).values().stream().mapToInt(t -> t).sum(); }

	/** How many lights are on: one for each kind, as long as there are no more kinds than lights. */
	public static int lights(List<AnomalyData> data) { return data.isEmpty() ? 0 : Math.max(1, LIGHTS * kinds(data) / Math.max(LIGHTS, ALL_KINDS)); }

	/** The core's stage. */
	public static int core(List<AnomalyData> data) {
		if (data.isEmpty()) return 0;
		int tiers = tiers(data);
		return tiers >= ALL_TIERS ? STAGES : 1 + (int) Arrays.stream(SHARES).filter(s -> tiers >= s * ALL_TIERS).count();
	}

	/** Some data that shows this stage of the core. */
	public static List<AnomalyData> example(int stage) {
		List<AnomalyData> all = List.of(AnomalyData.values());
		for (int n = 0; n < all.size(); n++) if (core(all.subList(0, n)) == stage) return all.subList(0, n);
		return all;
	}

	private DataToolLook() {}
}
