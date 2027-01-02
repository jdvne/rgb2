package org.devines.paratech.client;

import java.util.List;

/**
 * The fixed shape of one side of a finished structure, three blocks square (Processing Experiment 2) or five (the Iron Heart), made once from its model (tools/gen_paratech_models.py) and then drawn on
 * any side. In the pixels of that side: a to the right, b down, d out of it. Plain math: {@link HullRenderer} has all that needs the game.
 */
final class HullMesh {
	/** A quad of the model, which is half size: x, y and z of its corners in blocks, u and v of each, and whether it is a lamp. */
	record Quad(float[] at, float[] uv, boolean lamp) {}

	interface Out { void vertex(float x, float y, float z, int color, float u, float v, int light, float nx, float ny, float nz); }

	/** A side by its three directions, seen from in front of it: to the right, up, and out. */
	record Side(int[] right, int[] up, int[] out) {
		/** A place on this side, in blocks from the middle of the structure. */
		float[] at(float a, float b, float d) { return at(24, a, b, d); }

		/** The same on a side this many pixels from its middle to its edge. */
		float[] at(float half, float a, float b, float d) {
			float x = (a - half) / 16, y = (half - b) / 16, z = (half + d) / 16;
			return new float[]{right[0] * x + up[0] * y + out[0] * z, right[1] * x + up[1] * y + out[1] * z, right[2] * x + up[2] * y + out[2] * z};
		}
	}

	/** How many places in a row in front of a side of three blocks matter for its light: its own, and the ring around them, as its edges stand out. */
	static final int TILES = 5;
	/** Lamps round a coil, lit one after another as the power fills up. */
	static final int LAMPS = 16;

	private final int size, tilesAcross;
	/** Pixels from the middle of a side to its edge. */
	private final float half;
	/** For each corner a, b, d, u, v; for each quad its normal; which lamp it is or -1; the places it lies in, a bit for each. */
	private final float[] corners, normals;
	private final int[] lamps;
	private final long[] tiles;
	/** What lies round an edge, over the next side, which has the same: 0 none of it, then left, right, top, bottom. */
	private final byte[] edges;

	HullMesh(List<Quad> quads) { this(quads, 3); }

	HullMesh(List<Quad> quads, int blocks) {
		half = 8 * blocks;
		tilesAcross = blocks + 2;
		size = quads.size();
		corners = new float[size * 20];
		normals = new float[size * 3];
		lamps = new int[size];
		tiles = new long[size];
		edges = new byte[size];
		for (int q = 0; q < size; q++) {
			Quad quad = quads.get(q);
			float a1 = 99, a2 = -99, b1 = 99, b2 = -99;
			for (int i = 0; i < 4; i++) {
				float a = half + 16 - 32 * quad.at[3 * i], b = half + 16 - 32 * quad.at[3 * i + 1], d = 16 - 32 * quad.at[3 * i + 2];
				float[] c = {a, b, d, quad.uv[2 * i], quad.uv[2 * i + 1]};
				System.arraycopy(c, 0, corners, 20 * q + 5 * i, 5);
				a1 = Math.min(a1, a); a2 = Math.max(a2, a); b1 = Math.min(b1, b); b2 = Math.max(b2, b);
			}
			int k = 20 * q;
			float ua = corners[k + 5] - corners[k], ub = corners[k + 6] - corners[k + 1], ud = corners[k + 7] - corners[k + 2], va = corners[k + 15] - corners[k], vb = corners[k + 16] - corners[k + 1], vd = corners[k + 17] - corners[k + 2];
			float na = -(ub * vd - ud * vb), nb = -(ud * va - ua * vd), nd = -(ua * vb - ub * va), n = (float) Math.sqrt(na * na + nb * nb + nd * nd); // b runs down, so the other way round
			normals[3 * q] = na / n; normals[3 * q + 1] = nb / n; normals[3 * q + 2] = nd / n;
			for (int row = tile(b1 + 0.01f); row <= tile(b2 - 0.01f); row++) for (int col = tile(a1 + 0.01f); col <= tile(a2 - 0.01f); col++) tiles[q] |= 1L << row * tilesAcross + col;
			edges[q] = (byte) (a2 < 0.01f ? 1 : a1 > 2 * half - 0.01f ? 2 : b2 < 0.01f ? 3 : b1 > 2 * half - 0.01f ? 4 : 0);
			double turn = Math.atan2((a1 + a2) / 2 - half, half - (b1 + b2) / 2) / (2 * Math.PI); // clockwise from the top
			lamps[q] = quad.lamp ? Math.floorMod((int) Math.round(turn * LAMPS), LAMPS) : -1;
		}
	}

	int size() { return size; }

	private int tile(float at) { return Math.clamp((int) Math.floor(at / 16) + 1, 0, tilesAcross - 1); }

	/**
	 * Draws it on a side. {@code eye}: the camera from the middle of the structure, in blocks. {@code turn}: round its middle, in radians. {@code light}: of the {@link #TILES}
	 * by {@link #TILES} places in front of it, row by row from the top left, -1 for one that hides what is behind it. {@code far}: only what faces outward.
	 */
	void draw(Side side, float[] eye, float turn, int[] light, int[] lampColors, int fullLight, boolean far, Out to) { draw(side, eye, turn, 0, 0, light, null, lampColors, fullLight, far, to); }

	/** The same, moved {@code da} and {@code db} from the middle, where it turns; then it isn't looked at what hides it. {@code tints}: a color for each place, by the middle of each quad. */
	void draw(Side side, float[] eye, float turn, float da, float db, int[] light, int[] tints, int[] lampColors, int fullLight, boolean far, Out to) {
		float ea = half + 16 * dot(side.right, eye), eb = half - 16 * dot(side.up, eye), ed = 16 * dot(side.out, eye) - half;
		float sin = (float) Math.sin(turn), cos = (float) Math.cos(turn);
		long hidden = 0;
		if (da == 0 && db == 0) for (int i = 0; i < light.length; i++) if (light[i] == -1) hidden |= 1L << i;
		boolean[] theirs = {false, rank(side.right, -1) < rank(side.out, 1), rank(side.right, 1) < rank(side.out, 1), rank(side.up, 1) < rank(side.out, 1), rank(side.up, -1) < rank(side.out, 1)};
		float[] a = new float[4], b = new float[4];
		for (int q = 0; q < size; q++) {
			if ((tiles[q] & ~hidden) == 0 || theirs[edges[q]]) continue;
			float na = normals[3 * q] * cos - normals[3 * q + 1] * sin, nb = normals[3 * q] * sin + normals[3 * q + 1] * cos, nd = normals[3 * q + 2];
			if (far && nd < 0.5f) continue;
			for (int i = 0; i < 4; i++) {
				float x = corners[20 * q + 5 * i] - half, y = corners[20 * q + 5 * i + 1] - half;
				a[i] = half + da + x * cos - y * sin;
				b[i] = half + db + x * sin + y * cos;
			}
			if ((ea - a[0]) * na + (eb - b[0]) * nb + (ed - corners[20 * q + 2]) * nd <= 0) continue; // seen from behind
			float nx = side.right[0] * na - side.up[0] * nb + side.out[0] * nd, ny = side.right[1] * na - side.up[1] * nb + side.out[1] * nd, nz = side.right[2] * na - side.up[2] * nb + side.out[2] * nd;
			int tint = tints == null ? -1 : tints[tile((b[0] + b[2]) / 2) * tilesAcross + tile((a[0] + a[2]) / 2)];
			for (int i = 0; i < 4; i++) {
				int k = 20 * q + 5 * i;
				float[] p = side.at(half, a[i], b[i], corners[k + 2]);
				boolean lamp = lamps[q] >= 0;
				to.vertex(p[0], p[1], p[2], lamp ? lampColors[lamps[q]] : tint, corners[k + 3], corners[k + 4], lamp ? fullLight : light(light, a[i], b[i]), lamp ? 0 : nx, lamp ? 1 : ny, lamp ? 0 : nz); // a lamp is as bright from every side
			}
		}
	}

	/** Of two sides that meet, the one with the lower rank draws what is on their edge. */
	private static int rank(int[] d, int sign) { return sign * (d[0] + 2 * d[1] + 4 * d[2]); }
	private static float dot(int[] d, float[] v) { return d[0] * v[0] + d[1] * v[1] + d[2] * v[2]; }

	/** The light at a place on a side: between the middles of the four blocks in front that are nearest, without those that let no light out. */
	static int light(int[] tiles, float a, float b) {
		int n = (int) Math.sqrt(tiles.length);
		float x = Math.clamp(a / 16 + 0.5f, 0, n - 1.001f), y = Math.clamp(b / 16 + 0.5f, 0, n - 1.001f);
		int col = (int) x, row = (int) y;
		float block = 0, sky = 0, sum = 0;
		for (int i = 0; i < 4; i++) {
			int l = tiles[(row + i / 2) * n + col + i % 2];
			float weight = (i / 2 == 0 ? 1 - (y - row) : y - row) * (i % 2 == 0 ? 1 - (x - col) : x - col) + 1e-4f;
			if (l == -1) continue;
			block += weight * (l & 0xFFFF);
			sky += weight * (l >> 16 & 0xFFFF);
			sum += weight;
		}
		if (sum > 0) return Math.round(block / sum) | Math.round(sky / sum) << 16;
		int most = 0;
		for (int l : tiles) if (l != -1) most = Math.max(most & 0xFFFF, l & 0xFFFF) | Math.max(most >> 16, l >> 16) << 16;
		return most;
	}
}
