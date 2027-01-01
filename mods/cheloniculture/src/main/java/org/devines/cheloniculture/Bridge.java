package org.devines.cheloniculture;

import net.minecraft.entity.passive.TurtleEntity;

import java.util.function.Consumer;

/** Lets common code trigger client-only behavior without importing client classes (set by the client entrypoint). */
public final class Bridge {
	public static Consumer<TurtleEntity> openScanner = null;
	/** The Genome Scanner used on nothing it can scan. */
	public static Runnable openCatalog = null;
	public static Consumer<TurtleEntity> openGeneEditor = null;

	private Bridge() {}
}
