package org.devines.packcore;

import org.slf4j.Logger;

import java.util.function.BiConsumer;

/** For self-tests: runs one part of a suite, logs how long it took ({@code ./dev smoke} lists the slowest) and goes on with the next if it throws. */
public final class Sections {
	private final Logger logger;
	private final String suite;
	private final BiConsumer<Boolean, String> check;

	public Sections(Logger logger, String suite, BiConsumer<Boolean, String> check) {
		this.logger = logger;
		this.suite = suite;
		this.check = check;
	}

	/** {@code tools/smoke.py} reads the line this logs. */
	public void run(String name, Runnable part) {
		long start = System.nanoTime();
		try { part.run(); }
		catch (RuntimeException | LinkageError | AssertionError e) {
			logger.error("{} / {} threw", suite, name, e);
			check.accept(false, name + " threw " + e);
		}
		logger.info("SECTION {} / {}: {} ms", suite, name, (System.nanoTime() - start) / 1_000_000);
	}
}
