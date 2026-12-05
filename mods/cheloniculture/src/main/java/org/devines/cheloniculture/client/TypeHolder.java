package org.devines.cheloniculture.client;

import net.minecraft.item.ItemStack;

/** Mixed into TurtleEntityRenderState to carry per-turtle data to the renderer. */
public interface TypeHolder {
	/** Turtle type id; "" = vanilla look. */
	String chelo$getType();

	void chelo$setType(String typeId);

	/** 0 = no ear tag, 1 = left flipper, 2 = right flipper. */
	int chelo$getTagSide();

	void chelo$setTagSide(int side);

	/** What the gear renderer needs beyond the type. */
	record Look(boolean saddled, boolean flying, boolean tamed, boolean drawing, boolean digging, boolean chested, ItemStack tool) {
		public static final Look NONE = new Look(false, false, false, false, false, false, ItemStack.EMPTY);
	}

	Look chelo$look();

	/** A storage turtle's chest lid: 0 shut .. 1 open. */
	default float chelo$lid() { return 0f; }

	default void chelo$setLid(float lid) {}

	void chelo$setLook(Look look);
}
