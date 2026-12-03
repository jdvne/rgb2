package org.devines.syn_cheloniculture_rei;

import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Automatic layout of the breeding tree (the whole of it, or the path to one type), so new types need no hand placement. A type's column is its generation (parents
 * are always left of their child); it hangs off one "trunk" parent (the deeper one of its first recipe), and every trunk
 * subtree gets its own block of rows, so trunk branches never cross.
 */
final class TreeLayout {
	static final int COL = 60, ROW = 36;

	/** {@code x}/{@code y}: top-left of the 18px portrait, in canvas pixels. */
	record Node(int x, int y, @Nullable TurtleType trunk, @Nullable TurtleTypes.Route route, int recipes) {
		/** The parent that is not the trunk (null for same-type pairs such as green x green). */
		@Nullable
		TurtleType partner() {
			if (route == null || route.b() == null || route.a() == route.b()) return null;
			return route.a() == trunk ? route.b() : route.a();
		}
	}

	final Map<TurtleType, Node> nodes = new LinkedHashMap<>();
	final int width, height;

	private static TreeLayout cached;

	static TreeLayout get() {
		if (cached == null) cached = new TreeLayout();
		return cached;
	}

	private TreeLayout() {
		Map<TurtleType, TurtleTypes.Route> first = new LinkedHashMap<>();
		Map<TurtleType, Integer> recipes = new LinkedHashMap<>();
		for (TurtleTypes.Route r : TurtleTypes.routes()) {
			first.putIfAbsent(r.result(), r);
			recipes.merge(r.result(), 1, Integer::sum);
		}
		Map<TurtleType, TurtleType> trunk = new LinkedHashMap<>();
		Map<TurtleType, List<TurtleType>> children = new LinkedHashMap<>();
		for (TurtleType t : TurtleTypes.all()) {
			TurtleTypes.Route r = first.get(t);
			if (r == null || t == TurtleTypes.GREEN) continue;
			TurtleType p = r.b() != null && TurtleTypes.generation(r.b()) > TurtleTypes.generation(r.a()) ? r.b() : r.a();
			trunk.put(t, p);
			children.computeIfAbsent(p, k -> new ArrayList<>()).add(t);
		}
		double[] nextRow = {0};
		Map<TurtleType, Double> rows = new LinkedHashMap<>();
		for (TurtleType t : TurtleTypes.all()) if (!trunk.containsKey(t)) place(t, children, rows, nextRow);
		int w = 0, h = 0;
		for (TurtleType t : TurtleTypes.all()) {
			Node n = new Node(24 + TurtleTypes.generation(t) * COL, 8 + (int) Math.round(rows.get(t) * ROW), trunk.get(t), first.get(t), recipes.getOrDefault(t, 0));
			nodes.put(t, n);
			w = Math.max(w, n.x() + 42);
			h = Math.max(h, n.y() + 28);
		}
		width = w;
		height = h;
	}

	// ---- the path to one type ----------------------------------------------------------------------------------------

	/** The cross to breed each type with on a path: whichever recipe needs the fewest different turtles overall. */
	private static Map<TurtleType, TurtleTypes.Route> chosen;

	private static Map<TurtleType, TurtleTypes.Route> chosen() {
		if (chosen != null) return chosen;
		Map<TurtleType, TurtleTypes.Route> best = new LinkedHashMap<>();
		Map<TurtleType, Set<TurtleType>> needs = new LinkedHashMap<>();
		needs.put(TurtleTypes.GREEN, Set.of(TurtleTypes.GREEN));
		// parents always have a lower generation than the child, so one pass in generation order settles everything
		for (TurtleType t : TurtleTypes.all().stream().sorted(Comparator.comparingInt(TurtleTypes::generation)).toList()) {
			for (TurtleTypes.Route r : TurtleTypes.routes()) {
				if (r.result() != t || t == TurtleTypes.GREEN || !needs.containsKey(r.a()) || r.b() != null && !needs.containsKey(r.b())) continue;
				Set<TurtleType> all = new LinkedHashSet<>(needs.get(r.a()));
				if (r.b() != null) all.addAll(needs.get(r.b()));
				all.add(t);
				if (!needs.containsKey(t) || all.size() < needs.get(t).size()) {
					needs.put(t, all);
					best.put(t, r);
				}
			}
		}
		return chosen = best;
	}

	private static final Map<TurtleType, TreeLayout> PATHS = new LinkedHashMap<>();

	/** Every type needed to breed {@code goal}, columns by generation, each placed level with its parents where there is room. */
	static TreeLayout path(TurtleType goal) {
		return PATHS.computeIfAbsent(goal, TreeLayout::new);
	}

	private TreeLayout(TurtleType goal) {
		Set<TurtleType> needed = new LinkedHashSet<>();
		Deque<TurtleType> open = new ArrayDeque<>(List.of(goal));
		while (!open.isEmpty()) {
			TurtleType t = open.pop();
			TurtleTypes.Route r = chosen().get(t);
			if (!needed.add(t) || r == null) continue;
			open.push(r.a());
			if (r.b() != null) open.push(r.b());
		}
		Map<Integer, List<TurtleType>> columns = new TreeMap<>();
		for (TurtleType t : needed) columns.computeIfAbsent(TurtleTypes.generation(t), k -> new ArrayList<>()).add(t);

		Map<TurtleType, Double> y = new LinkedHashMap<>();
		columns.forEach((generation, types) -> {
			Map<TurtleType, Double> wanted = new LinkedHashMap<>();
			for (TurtleType t : types) {
				TurtleTypes.Route r = chosen().get(t);
				wanted.put(t, r == null ? 0 : (y.get(r.a()) + y.get(r.b() == null ? r.a() : r.b())) / 2);
			}
			types.sort(Comparator.comparingDouble(wanted::get));
			// push overlapping turtles down, then shift the column so it stays centered on where it wanted to be
			double next = -Double.MAX_VALUE, drift = 0;
			for (TurtleType t : types) {
				double at = Math.max(wanted.get(t), next);
				y.put(t, at);
				next = at + ROW;
				drift += at - wanted.get(t);
			}
			for (TurtleType t : types) y.put(t, y.get(t) - drift / types.size());
		});
		double top = y.values().stream().mapToDouble(Double::doubleValue).min().orElse(0);
		int w = 0, h = 0;
		for (TurtleType t : needed) {
			Node n = new Node(24 + TurtleTypes.generation(t) * COL, 8 + (int) Math.round(y.get(t) - top), null, chosen().get(t), 1);
			nodes.put(t, n);
			w = Math.max(w, n.x() + 42);
			h = Math.max(h, n.y() + 28);
		}
		width = w;
		height = h;
	}

	private static double place(TurtleType t, Map<TurtleType, List<TurtleType>> children, Map<TurtleType, Double> rows, double[] next) {
		List<TurtleType> kids = children.getOrDefault(t, List.of());
		double row;
		if (kids.isEmpty()) row = next[0]++;
		else {
			double lo = Double.MAX_VALUE, hi = 0;
			for (TurtleType k : kids) {
				double r = place(k, children, rows, next);
				lo = Math.min(lo, r);
				hi = Math.max(hi, r);
			}
			row = (lo + hi) / 2;
		}
		rows.put(t, row);
		return row;
	}
}
