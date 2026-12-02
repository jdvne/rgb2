package org.devines.cheloniculture.client;

/** Mixed into TurtleEntityRenderState so the renderer can carry the turtle's type id ("" = vanilla look). */
public interface TypeHolder {
	String chelo$getType();

	void chelo$setType(String typeId);
}
