package org.devines.cheloniculture.climate;

import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.BiomeTags;
import net.minecraft.util.StringIdentifiable;
import net.minecraft.world.biome.Biome;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

/**
 * What a climate machine looks like inside for a sampled biome: substrate texture (see tools/gen_automation_models.py),
 * water color and ambient particles. Looks only; rules ask about the biome itself (see {@link Climate#allows}).
 */
public enum ClimateFamily implements StringIdentifiable {
	NONE(0x3F76E4, null),
	SAND(0x3F9FE4, null),
	RED_SAND(0x4E7F81, ParticleTypes.WHITE_ASH),
	GRASS(0x3F76E4, ParticleTypes.SPORE_BLOSSOM_AIR),
	PODZOL(0x287082, ParticleTypes.MYCELIUM),
	SNOW(0x3938C9, ParticleTypes.SNOWFLAKE),
	MUD(0x617B64, ParticleTypes.MYCELIUM),
	STONE(0x3F76E4, ParticleTypes.WHITE_ASH),
	MYCELIUM(0x3F76E4, ParticleTypes.MYCELIUM),
	NETHER(0x905957, ParticleTypes.CRIMSON_SPORE),
	END(0x62529E, ParticleTypes.PORTAL);

	public final int water;
	public final @Nullable SimpleParticleType particle;

	ClimateFamily(int water, @Nullable SimpleParticleType particle) {
		this.water = water;
		this.particle = particle;
	}

	public String langKey() { return "climate_family.cheloniculture." + asString(); }

	@Override public String asString() { return name().toLowerCase(Locale.ROOT); }

	/** Tags first, then the name and temperature, so modded biomes land somewhere sensible. */
	public static ClimateFamily of(RegistryEntry<Biome> biome) {
		String name = biome.getKey().map(k -> k.getValue().getPath()).orElse("");
		if (biome.isIn(BiomeTags.IS_NETHER)) return NETHER;
		if (biome.isIn(BiomeTags.IS_END)) return END;
		if (biome.isIn(BiomeTags.IS_BADLANDS)) return RED_SAND;
		if (name.contains("mushroom")) return MYCELIUM;
		if (name.contains("swamp")) return MUD;
		if (biome.value().getTemperature() < 0.15f || name.contains("snowy") || name.contains("frozen")) return SNOW;
		if (name.contains("desert") || biome.isIn(BiomeTags.IS_BEACH) || biome.isIn(BiomeTags.IS_OCEAN)) return SAND;
		if (name.contains("taiga")) return PODZOL;
		if (name.contains("stony") || name.contains("peaks") || name.contains("caves")) return STONE;
		return GRASS;
	}
}
