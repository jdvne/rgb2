package org.devines.cheloniculture.automation;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.BlockPos;
import org.devines.cheloniculture.ModAttachments;
import org.devines.cheloniculture.TurtleHooks;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;

import java.util.List;
import java.util.Optional;

/**
 * A turtle as plain data, so machines, tubes and carriers need no live entity.
 *
 * @param age vanilla breeding age: negative = baby (ticks until grown), 0 = adult
 */
public record StoredTurtle(Genome genome, Optional<String> tagSide, Optional<String> name, int age) {
	public static final Codec<StoredTurtle> CODEC = RecordCodecBuilder.create(i -> i.group(
		Genome.CODEC.fieldOf("genome").forGetter(StoredTurtle::genome),
		Codec.STRING.optionalFieldOf("tag_side").forGetter(StoredTurtle::tagSide),
		Codec.STRING.optionalFieldOf("name").forGetter(StoredTurtle::name),
		Codec.INT.fieldOf("age").forGetter(StoredTurtle::age)
	).apply(i, StoredTurtle::new));

	/** A fresh, untagged turtle. */
	public static StoredTurtle of(Genome genome, boolean baby) {
		return new StoredTurtle(genome, Optional.empty(), Optional.empty(), baby ? -growTicks(genome) : 0);
	}

	public static int growTicks(Genome g) { return (int) (24000 / Gene.multiplier(g.level(Gene.GROWTH))); }

	public static StoredTurtle from(TurtleEntity t) {
		return new StoredTurtle(TurtleHooks.ensureGenome(t),
			Optional.ofNullable(t.getAttached(ModAttachments.TAG_SIDE)),
			Optional.ofNullable(t.getCustomName()).map(Text::getString),
			t.isBaby() ? t.getBreedingAge() : 0);
	}

	/** Turn the data back into a live turtle whose home is where it appears. */
	public TurtleEntity spawn(ServerWorld world, double x, double y, double z) {
		TurtleEntity t = EntityType.TURTLE.create(world, SpawnReason.BUCKET);
		if (t == null) return null;
		TurtleHooks.setGenome(t, genome);
		tagSide.ifPresent(s -> t.setAttached(ModAttachments.TAG_SIDE, s));
		name.ifPresent(n -> t.setCustomName(Text.literal(n)));
		t.setBreedingAge(age);
		t.setHomePos(BlockPos.ofFloored(x, y, z));
		t.refreshPositionAndAngles(x, y, z, world.getRandom().nextFloat() * 360f, 0f);
		t.setPersistent();
		world.spawnEntity(t);
		return t;
	}

	public boolean baby() { return age < 0; }

	public boolean tagged() { return tagSide.isPresent() || name.isPresent(); }

	public StoredTurtle withAge(int a) { return new StoredTurtle(genome, tagSide, name, a); }

	public Text title() {
		Text type = Text.translatable(genome.turtleType().langKey());
		return name.<Text>map(n -> Text.literal(n + " (").append(type).append(")")).orElse(type);
	}

	/** The stats shown on a filled carrier. */
	public void describe(List<Text> out) {
		out.add(title().copy().formatted(Formatting.AQUA));
		out.add(Text.translatable("screen.cheloniculture." + (baby() ? "baby" : "adult")).append(", ")
			.append(Text.translatable("screen.cheloniculture." + (genome.bred() ? "bred" : "wild"))).append(", ")
			.append(Text.translatable("screen.cheloniculture." + (tagged() ? "tagged" : "untagged"))).formatted(Formatting.GRAY));
		for (Gene g : Gene.values()) {
			out.add(Text.translatable("gene.cheloniculture." + g.id())
				.append(String.format(": %.1f/%.0f", genome.level(g), genome.turtleType().cap(g))).formatted(Formatting.GRAY));
		}
		for (Trait t : genome.traitList()) out.add(Text.translatable("trait.cheloniculture." + t.id()).formatted(Formatting.GOLD));
	}
}
