package org.devines.cheloniculture.behavior;

/** Mixed into TurtleEntity: set while a goal is steering the turtle through the air. */
public interface Flyer {
	boolean chelo$goalFlying();

	void chelo$setGoalFlying(boolean flying);
}
