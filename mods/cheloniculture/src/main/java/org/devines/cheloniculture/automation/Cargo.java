package org.devines.cheloniculture.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.devines.cheloniculture.block.IncubatorClutch;

import java.util.Optional;

/** One thing travelling through a tube: a clutch of eggs, or a turtle. Exactly one of the two is present. */
public record Cargo(Optional<StoredTurtle> turtle, Optional<IncubatorClutch> clutch) {
	public static final Codec<Cargo> CODEC = RecordCodecBuilder.create(i -> i.group(
		StoredTurtle.CODEC.optionalFieldOf("turtle").forGetter(Cargo::turtle),
		IncubatorClutch.CODEC.optionalFieldOf("clutch").forGetter(Cargo::clutch)
	).apply(i, Cargo::new));

	public static Cargo of(StoredTurtle t) { return new Cargo(Optional.of(t), Optional.empty()); }

	public static Cargo of(IncubatorClutch c) { return new Cargo(Optional.empty(), Optional.of(c)); }

	/** Eggs and babies use small tubes; adults need large ones. */
	public boolean small() { return turtle.map(StoredTurtle::baby).orElse(true); }
}
