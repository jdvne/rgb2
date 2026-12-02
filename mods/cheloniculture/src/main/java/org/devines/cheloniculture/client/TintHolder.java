package org.devines.cheloniculture.client;

/** Mixed into TurtleEntityRenderState so the renderer can carry a per-turtle tint (ARGB, -1 = none). */
public interface TintHolder {
	int chelo$getTint();

	void chelo$setTint(int argb);
}
