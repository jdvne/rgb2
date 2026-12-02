package org.devines.cheloniculture.client;

/** Mixed into TurtleEntityRenderState to carry per-turtle data to the renderer. */
public interface TypeHolder {
	/** Turtle type id; "" = vanilla look. */
	String chelo$getType();

	void chelo$setType(String typeId);

	/** 0 = no ear tag, 1 = left flipper, 2 = right flipper. */
	int chelo$getTagSide();

	void chelo$setTagSide(int side);
}
