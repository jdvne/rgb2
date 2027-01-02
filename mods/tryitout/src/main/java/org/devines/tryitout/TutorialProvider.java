package org.devines.tryitout;

/**
 * A mod's tutorials. Declare the class in your {@code fabric.mod.json} as
 * <pre>
 * "entrypoints": { "tryitout": ["org.devines.mymod.tutorial.MyModTutorials"] },
 * "suggests": { "tryitout": "*" }
 * </pre>
 * and depend on Try It Out with {@code compileOnly project(path: ':tryitout', configuration: 'namedElements')}. Try It Out
 * loads the class, nothing else does. Keep every Try It Out reference inside this class (a {@code tutorial/} package).
 */
public interface TutorialProvider {
	/** Call {@link Tutorial.Builder#register()} for each tutorial. Runs once, on both sides, after every mod has initialized. */
	void registerTutorials();
}
