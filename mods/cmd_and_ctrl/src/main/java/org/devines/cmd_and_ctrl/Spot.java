package org.devines.cmd_and_ctrl;

import java.util.List;

/** A rectangle on a screen, and the search for a free one for a button. */
public record Spot(int x, int y, int width, int height) {
	private static final int GAP = 4;

	private boolean touches(Spot o) { return x < o.x + o.width && o.x < x + width && y < o.y + o.height && o.y < y + height; }

	/** Under whatever is in the middle column; if that leaves the screen or is taken, a corner (bottom left first); if all are, bottom left. */
	public static Spot free(int screenWidth, int screenHeight, int width, int height, List<Spot> taken) {
		int middle = (screenWidth - width) / 2, under = 0, right = screenWidth - width - GAP, bottom = screenHeight - height - GAP;
		for (Spot t : taken) if (t.x < middle + width && middle < t.x + t.width) under = Math.max(under, t.y + t.height + GAP);
		Spot corner = new Spot(GAP, bottom, width, height);
		for (Spot s : List.of(new Spot(middle, under, width, height), corner, new Spot(right, bottom, width, height), new Spot(GAP, GAP, width, height), new Spot(right, GAP, width, height)))
			if (s.y + height <= screenHeight && taken.stream().noneMatch(s::touches)) return s;
		return corner;
	}
}
