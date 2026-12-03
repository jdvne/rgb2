package org.devines.cheloniculture.automation;

/** A machine that tubes can deliver into. */
public interface TubePort {
	/** 0 = cannot take this now; otherwise higher wins over lower, then nearest. */
	int priority(Cargo cargo);

	/** Is this the kind of machine the cargo is bound for, whether or not it has room right now? */
	boolean suits(Cargo cargo);

	/** Only called after {@link #priority} returned above 0. */
	void receive(Cargo cargo);
}
