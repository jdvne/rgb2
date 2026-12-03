package org.devines.cheloniculture.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Two matched turtles (by their place in the tank) and how far along their next clutch is. */
public record TankPair(int a, int b, int progress) {
	public static final Codec<TankPair> CODEC = RecordCodecBuilder.create(i -> i.group(
		Codec.INT.fieldOf("a").forGetter(TankPair::a),
		Codec.INT.fieldOf("b").forGetter(TankPair::b),
		Codec.INT.fieldOf("progress").forGetter(TankPair::progress)
	).apply(i, TankPair::new));

	public boolean has(int turtle) { return a == turtle || b == turtle; }

	public TankPair withProgress(int p) { return new TankPair(a, b, p); }
}
