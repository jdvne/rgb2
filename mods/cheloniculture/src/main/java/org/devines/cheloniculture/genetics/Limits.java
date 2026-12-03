package org.devines.cheloniculture.genetics;

import java.util.HashMap;
import java.util.Map;

import static org.devines.cheloniculture.genetics.Gene.*;

/** Per-type lowest and highest gene values. Anything not listed is 0..{@link Gene#MAX_LEVEL}. Tune here. */
public final class Limits {
	/** A gene's allowed levels for one type. */
	public record Range(float min, float max) {}

	private static final Range FULL = new Range(0, Gene.MAX_LEVEL);
	private static final Map<String, Map<Gene, Range>> BY_TYPE = new HashMap<>();

	static {
		limit("soft", HEALTH, 0, 6); limit("soft", ARMOR, 0, 1);
		limit("brittle", HEALTH, 0, 3); limit("brittle", ARMOR, 0, 2);
		limit("hard", HEALTH, 4, 10); limit("hard", ARMOR, 3, 10); limit("hard", SPEED, 0, 7);
		limit("stone", ARMOR, 2, 10); limit("stone", SPEED, 0, 6);
		limit("iron", ARMOR, 3, 10); limit("iron", SPEED, 0, 6);
		limit("diamond", HEALTH, 4, 10); limit("diamond", ARMOR, 4, 10);
		limit("obsidian", HEALTH, 5, 10); limit("obsidian", ARMOR, 5, 10); limit("obsidian", SPEED, 0, 3);
		limit("ancient_debris", ARMOR, 5, 10); limit("ancient_debris", SPEED, 0, 4);
		limit("small", HEALTH, 0, 5); limit("small", DAMAGE, 0, 4); limit("small", SPEED, 4, 10);
		limit("large", HEALTH, 5, 10); limit("large", SPEED, 0, 7);
		limit("ancient", HEALTH, 6, 10); limit("ancient", SPEED, 0, 5);
		limit("world", HEALTH, 7, 10); limit("world", SPEED, 0, 4);
		limit("barbarian", DAMAGE, 4, 10);
		limit("warrior", DAMAGE, 4, 10); limit("warrior", HEALTH, 3, 10);
		limit("knight", ARMOR, 3, 10); limit("knight", SPEED, 0, 7);
		limit("mount", SPEED, 4, 10);
		limit("pegasus", SPEED, 4, 10);
		limit("missile", SPEED, 6, 10); limit("missile", HEALTH, 0, 5);
	}

	private static void limit(String type, Gene gene, float min, float max) {
		BY_TYPE.computeIfAbsent(type, t -> new HashMap<>()).put(gene, new Range(min, max));
	}

	public static Range of(String type, Gene gene) { return BY_TYPE.getOrDefault(type, Map.of()).getOrDefault(gene, FULL); }

	private Limits() {}
}
