package org.devines.paratech.client;

import org.devines.paratech.client.HullMesh.Side;
import org.devines.paratech.machine.ProcessingExperiment2BlockEntity.Result;

/**
 * The light of a working Processing Experiment 2: lamps, arcs, the glow in the middle, and a flash for each thing it can make. All of it follows from the time and the
 * state, so everyone sees the same. Places are in blocks from the middle of the structure; colors are added to what is behind them. Plain math, as {@link HullMesh}.
 */
final class HullSparks {
	interface Out { void vertex(float x, float y, float z, int color); }

	/** How long each flash takes, in ticks. */
	static final int MEKHANITE_TICKS = 32, SCRAP_TICKS = 16, NOTHING_TICKS = 14;
	private static final int LAMP_OFF = 0xFF26332F, LAMP_ON = 0xFF5FE8BC, HOT = 0xFFD8FFF4, GOLD = 0xFFFFC23C, CYAN = 0xFF38F0FF, MAGENTA = 0xFFFF3CD0, PALE = 0xFFB9C6E0;
	/** Where the arcs leave a coil, from its middle and from the blocks, in pixels. */
	private static final float COIL = 15.7f, OVER = 5.2f;

	private final Out to;
	private final float[] eye;
	private final int seed;

	/** {@code eye}: the camera from the middle of the structure. {@code seed}: so that two of them don't spark alike. */
	HullSparks(Out to, float[] eye, int seed) { this.to = to; this.eye = eye; this.seed = seed; }

	static int ticks(Result result) { return switch (result) { case NONE -> 0; case MEKHANITE -> MEKHANITE_TICKS; case SCRAP -> SCRAP_TICKS; case NOTHING -> NOTHING_TICKS; }; }

	/** How much light comes out of the middle, 0 to 1. {@code total}: the ticks the work takes. */
	static float glow(float work, float total, Result result, float after) {
		if (work >= 0) return 0.3f + 0.7f * Math.min(1, work / total);
		float left = result == Result.NONE ? 0 : Math.max(0, 1 - after / ticks(result));
		return result == Result.NOTHING ? left * left * left : result == Result.SCRAP && (int) after / 2 % 2 != 0 ? 0.2f * left : left;
	}

	/** The light before a side ({@link HullMesh#draw}) with that added to its middle. */
	static int[] lit(int[] light, float glow) {
		int middle = light.length / 2;
		if (glow <= 0 || light[middle] == -1) return light;
		int[] out = light.clone();
		out[middle] = light[middle] & 0xFFFF0000 | Math.max(light[middle] & 0xFFFF, Math.round(240 * glow));
		return out;
	}

	/** The color of each lamp round a coil. {@code work}: ticks since it began, negative if it isn't at it; {@code after}: ticks since it was done. */
	static int[] lamps(float time, float fill, float work, Result result, float after) {
		int[] out = new int[HullMesh.LAMPS];
		boolean flash = result != Result.NONE && after < ticks(result);
		float left = flash ? 1 - after / ticks(result) : 0;
		for (int i = 0; i < out.length; i++) {
			if (flash) out[i] = switch (result) {
				case MEKHANITE -> mix(LAMP_OFF, mix(GOLD, 0xFFFFFFFF, left * left), Math.min(1, left * 2));
				case SCRAP -> hash((int) after / 2, i) > 0.45f ? (i + (int) after / 2) % 2 == 0 ? CYAN : MAGENTA : LAMP_OFF;
				default -> mix(LAMP_OFF, PALE, left * left);
			};
			else if (work >= 0) { // a bright patch that runs round, quicker and quicker
				float at = (work * 0.25f + work * work * 0.006f) % 8, far = Math.abs(i % 8 - at);
				out[i] = mix(LAMP_ON, HOT, Math.max(0, 1 - Math.min(far, 8 - far) / 2));
			} else out[i] = i < Math.round(fill * out.length) ? mix(LAMP_OFF, LAMP_ON, fill >= 1 ? 0.88f + 0.12f * (float) Math.sin(time * 0.12f) : 0.8f) : LAMP_OFF;
		}
		return out;
	}

	/** While it works: arcs from coil to coil, more as it goes on, and a glow in every well and in the opening. {@code sides}: all six, each next to the one behind it; {@code total}: the ticks it takes. */
	void working(Side[] sides, Side door, float work, float total) {
		float grown = Math.min(1, work / total);
		for (Side side : sides) if (side != door && side.out()[1] >= 0) disc(side, 13, 0.45f, fade(LAMP_ON, 0.25f + 0.55f * grown));
		opening(door, mix(LAMP_ON, 0xFFFFFFFF, grown), 0.25f + 0.75f * grown);
		for (int lane = 0; lane < 7; lane++) { // each goes its own pace: a few ticks on a pair of coils, then the next
			float clock = work / 4 + lane * 0.29f;
			int n = (int) clock;
			if (hash(n, lane, 1) > 0.3f + 0.7f * grown) continue;
			int first = (int) (hash(n, lane, 2) * 6), other = (int) (hash(n, lane, 3) * 4);
			Side from = sides[first], onto = sides[(first / 2 * 2 + 2 + other) % 6]; // any but itself and the one behind it
			bridge(from, onto, (hash(n, lane, 4) - 0.5f) * 14, n * 8 + lane, (int) (work * 0.7f), fade(mix(LAMP_ON, HOT, hash(n, lane, 6)), 1 - (clock - n) * 0.5f));
		}
		for (int i = 0; i < 2; i++) { // from the walls of the opening to the block
			int n = (int) (work / 3 + i * 0.5f);
			float edge = (hash(n, i, 11) - 0.5f) * 13, end = (hash(n, i, 12) - 0.5f) * 9;
			int wall = (int) (hash(n, i, 13) * 4);
			float[] a = wall == 0 ? new float[]{24 + edge, 16.6f} : wall == 1 ? new float[]{31.4f, 24 + edge} : wall == 2 ? new float[]{24 + edge, 31.4f} : new float[]{16.6f, 24 + edge};
			bolt(door.at(a[0], a[1], -2 - 6 * hash(n, i, 14)), door.at(24 + end, 24 + end * 0.6f, -12), door.at(24 + end, 24 + end * 0.6f, -15.6f), 0.35f, 1.4f, n * 8 + 4 + i, (int) (work * 0.7f), HOT);
		}
	}

	/** What it made: a wave of gold that leaves it on every side; torn rings that jitter in two colors; or a pale ring that falls in on itself. */
	void flash(Side[] sides, Side door, Result result, float after) {
		if (result == Result.NONE || after >= ticks(result)) return;
		float t = after / ticks(result), left = 1 - t;
		switch (result) {
			case MEKHANITE -> {
				float out = 1 - left * left * left;
				for (Side side : sides) {
					ring(side, 12 + 26 * out, 5, 7 + 3 * out, fade(GOLD, left), 0, 24, 0);
					if (t > 0.2f) ring(side, 12 + 26 * (1 - (float) Math.pow(1 - (t - 0.2f) / 0.8f, 3)), 2.5f, 7, fade(0xFFFFF0B0, left * 0.8f), 0, 24, 0);
					if (side != door && side.out()[1] >= 0) disc(side, 13, 0.45f, fade(GOLD, left));
				}
				opening(door, mix(GOLD, 0xFFFFFFFF, left * left), left);
			}
			case SCRAP -> {
				int beat = (int) after / 2;
				for (int s = 0; s < sides.length; s++) for (int i = 0; i < 24; i++) {
					if (hash(beat, s * 32 + i / 3, 21) < 0.35f + 0.5f * t) continue;
					float slip = (hash(beat, s * 32 + i / 3, 22) - 0.5f) * 7;
					ring(sides[s], COIL + 1 + slip, 1.8f, 7 + hash(beat, s * 32 + i / 3, 23) * 2, fade(CYAN, left), i, i + 1, -1.2f);
					ring(sides[s], COIL + 1 + slip, 1.8f, 7.1f + hash(beat, s * 32 + i / 3, 23) * 2, fade(MAGENTA, left), i, i + 1, 1.2f);
				}
				if (beat % 2 == 0) opening(door, beat % 4 == 0 ? CYAN : MAGENTA, 0.8f * left);
			}
			default -> {
				float in = left * left;
				for (Side side : sides) ring(side, 1 + 19 * in, 2 + 4 * in, 7, fade(PALE, 1.2f * (float) Math.sqrt(left)), 0, 24, 0);
				opening(door, PALE, 0.5f * in);
			}
		}
	}

	/** An arc over the edge that two coils share. {@code along}: that edge, in pixels from its middle. */
	private void bridge(Side from, Side onto, float along, int id, int shape, int color) {
		int[] f = from.out(), o = onto.out();
		float[] edge = {f[1] * o[2] - f[2] * o[1], f[2] * o[0] - f[0] * o[2], f[0] * o[1] - f[1] * o[0]};
		float high = 34 + 8 * hash(id, 0, 31), drift = along * 0.5f;
		bolt(mixed(f, 24 + OVER, o, COIL, edge, along * 0.6f), mixed(f, high, o, high, edge, along + drift), mixed(f, COIL, o, 24 + OVER, edge, along * 0.6f), 0.7f, 3.6f, id, shape, color);
	}

	private static float[] mixed(int[] f, float i, int[] o, float j, float[] e, float k) {
		float[] out = new float[3];
		for (int n = 0; n < 3; n++) out[n] = (f[n] * i + o[n] * j + e[n] * k) / 16;
		return out;
	}

	/** A jagged line from a to c, bent toward b: a white core in a wider glow, always turned to the camera. Widths in pixels. */
	private void bolt(float[] a, float[] b, float[] c, float core, float glow, int id, int shape, int color) {
		int parts = 9;
		float[][] at = new float[parts + 1][];
		float len = (float) Math.sqrt(square(a, c));
		for (int i = 0; i <= parts; i++) {
			float t = i / (float) parts, u = 1 - t, loose = i == 0 || i == parts ? 0 : 0.075f * len;
			at[i] = new float[3];
			for (int n = 0; n < 3; n++) at[i][n] = u * u * a[n] + 2 * u * t * b[n] + t * t * c[n] + (hash(id * 131 + shape, i, 40 + n) - 0.5f) * 2 * loose;
		}
		strip(at, glow / 16, color & 0xFFFFFF | (color >>> 24) * 6 / 10 << 24);
		strip(at, core / 16, mix(color, color | 0xFFFFFF, 0.8f));
	}

	/** A band along these points, bright in the middle and nothing at its edges, in two halves without a gap where it bends. */
	private void strip(float[][] at, float width, int color) {
		int none = color & 0xFFFFFF;
		float[][] side = new float[at.length][];
		for (int i = 0; i < at.length; i++) {
			float[] p = at[Math.max(0, i - 1)], q = at[Math.min(at.length - 1, i + 1)];
			float dx = q[0] - p[0], dy = q[1] - p[1], dz = q[2] - p[2], ex = eye[0] - at[i][0], ey = eye[1] - at[i][1], ez = eye[2] - at[i][2];
			float x = dz * ey - dy * ez, y = dx * ez - dz * ex, z = dy * ex - dx * ey, n = Math.max(1e-5f, (float) Math.sqrt(x * x + y * y + z * z)) / width;
			side[i] = new float[]{x / n, y / n, z / n};
		}
		for (int i = 0; i + 1 < at.length; i++) {
			float[] p = at[i], q = at[i + 1], s = side[i], t = side[i + 1];
			both(new float[]{p[0] + s[0], p[1] + s[1], p[2] + s[2]}, none, p, color, q, color, new float[]{q[0] + t[0], q[1] + t[1], q[2] + t[2]}, none);
			both(p, color, new float[]{p[0] - s[0], p[1] - s[1], p[2] - s[2]}, none, new float[]{q[0] - t[0], q[1] - t[1], q[2] - t[2]}, none, q, color);
		}
	}

	/** A soft ring round the middle of a side, or some of its 24 parts, moved sideways by {@code shift}; seen from both sides of it. Everything in pixels. */
	private void ring(Side side, float r, float half, float d, int color, int first, int last, float shift) {
		int none = color & 0xFFFFFF;
		for (int i = first; i < last; i++) for (int k = 0; k < 2; k++) {
			float from = k == 0 ? Math.max(0, r - half) : r, upTo = k == 0 ? r : r + half;
			int inner = k == 0 ? none : color, outer = k == 0 ? color : none;
			float[] a = round(side, i, from, d, shift), b = round(side, i, upTo, d, shift), c = round(side, i + 1, upTo, d, shift), e = round(side, i + 1, from, d, shift);
			both(a, inner, b, outer, c, outer, e, inner);
		}
	}

	private static float[] round(Side side, int i, float r, float d, float shift) {
		double t = i * Math.PI / 12;
		return side.at(24 + shift + r * (float) Math.sin(t), 24 - r * (float) Math.cos(t), d);
	}

	private void both(float[] a, int ca, float[] b, int cb, float[] c, int cc, float[] d, int cd) {
		put(a, ca); put(b, cb); put(c, cc); put(d, cd);
		put(d, cd); put(c, cc); put(b, cb); put(a, ca);
	}

	private void put(float[] p, int color) { to.vertex(p[0], p[1], p[2], color); }

	/** Light from the middle of a side outward, in the well behind its gears. */
	private void disc(Side side, float r, float d, int color) {
		float[] middle = side.at(24, 24, d);
		for (int i = 0; i < 24; i += 2) both(middle, color, round(side, i, r, d, 0), color & 0xFFFFFF, round(side, i + 1, r, d, 0), color & 0xFFFFFF, round(side, i + 2, r, d, 0), color & 0xFFFFFF);
	}

	/** Light that fills the opening: a few sheets behind each other, each brightest in its middle. */
	private void opening(Side door, int color, float strength) {
		float[] depths = {-15.7f, -11, -6, -1, 4};
		for (int i = 0; i < depths.length; i++) {
			float h = 7.5f;
			int mid = fade(color, strength * (i == 0 ? 1 : 0.45f - 0.07f * i)), rim = fade(color, i == 0 ? strength * 0.45f : 0);
			float[] m = door.at(24, 24, depths[i]), a = door.at(24 - h, 24 - h, depths[i]), b = door.at(24 + h, 24 - h, depths[i]), c = door.at(24 + h, 24 + h, depths[i]), d = door.at(24 - h, 24 + h, depths[i]);
			both(a, rim, m, mid, m, mid, b, rim); both(b, rim, m, mid, m, mid, c, rim); both(c, rim, m, mid, m, mid, d, rim); both(d, rim, m, mid, m, mid, a, rim);
		}
	}

	private static float square(float[] a, float[] b) { float x = a[0] - b[0], y = a[1] - b[1], z = a[2] - b[2]; return x * x + y * y + z * z; }

	private static int fade(int color, float strength) { return color & 0xFFFFFF | Math.round(255 * Math.clamp(strength, 0, 1)) << 24; }

	static int mix(int a, int b, float t) {
		int out = 0;
		for (int shift = 0; shift < 32; shift += 8) { int x = a >>> shift & 255, y = b >>> shift & 255; out |= Math.round(x + (y - x) * Math.clamp(t, 0, 1)) << shift; }
		return out;
	}

	/** 0 to 1, always the same for the same numbers. */
	private float hash(int a, int b, int c) { return hash(a + seed, b * 31 + c); }
	private static float hash(int a, int b) {
		long h = (a * 0x9E3779B97F4A7C15L ^ b * 0xC2B2AE3D27D4EB4FL) * 0xBF58476D1CE4E5B9L;
		h = (h ^ h >>> 31) * 0x94D049BB133111EBL;
		return (h >>> 40) / (float) (1 << 24);
	}
}
