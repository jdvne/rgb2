package org.devines.briars;

import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.RegistryKey;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.biome.BiomeKeys;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The four briars, one per climate. Each is a bush that grows berries like a sweet berry bush, and each berry is worth
 * nothing to eat (0 hunger) and pricks you (plus its own small curse). The biomes are where its patches generate.
 */
public enum Briar implements net.minecraft.util.StringIdentifiable {
	BRAMBLE("bramble", "brambleberries", 1f, () -> new StatusEffectInstance(StatusEffects.HUNGER, 20 * 15), false, List.of(
		BiomeKeys.PLAINS, BiomeKeys.SUNFLOWER_PLAINS, BiomeKeys.MEADOW, BiomeKeys.FOREST, BiomeKeys.FLOWER_FOREST, BiomeKeys.BIRCH_FOREST,
		BiomeKeys.OLD_GROWTH_BIRCH_FOREST, BiomeKeys.DARK_FOREST, BiomeKeys.WINDSWEPT_FOREST, BiomeKeys.CHERRY_GROVE)),
	GREENBRIER("greenbrier", "greenbrier_berries", 1f, () -> new StatusEffectInstance(StatusEffects.POISON, 20 * 4), false, List.of(
		BiomeKeys.SWAMP, BiomeKeys.MANGROVE_SWAMP, BiomeKeys.JUNGLE, BiomeKeys.SPARSE_JUNGLE, BiomeKeys.BAMBOO_JUNGLE)),
	PRICKLY_PEAR("prickly_pear_cactus", "prickly_pear", 3f, null, true, List.of(
		BiomeKeys.DESERT, BiomeKeys.BADLANDS, BiomeKeys.WOODED_BADLANDS, BiomeKeys.ERODED_BADLANDS, BiomeKeys.SAVANNA,
		BiomeKeys.SAVANNA_PLATEAU, BiomeKeys.WINDSWEPT_SAVANNA)),
	GOOSEBERRY("gooseberry_thorn", "gooseberries", 1f, () -> new StatusEffectInstance(StatusEffects.NAUSEA, 20 * 8), false, List.of(
		BiomeKeys.TAIGA, BiomeKeys.SNOWY_TAIGA, BiomeKeys.OLD_GROWTH_PINE_TAIGA, BiomeKeys.OLD_GROWTH_SPRUCE_TAIGA, BiomeKeys.GROVE,
		BiomeKeys.SNOWY_PLAINS, BiomeKeys.WINDSWEPT_HILLS, BiomeKeys.WINDSWEPT_GRAVELLY_HILLS));

	public static final com.mojang.serialization.Codec<Briar> CODEC = net.minecraft.util.StringIdentifiable.createCodec(Briar::values);

	/** Block id, berry item id. */
	public final String bush, berry;
	/** Damage eating one berry does. */
	public final float eatDamage;
	/** The berry's curse, or null for none (prickly pears just hurt more). */
	@Nullable public final java.util.function.Supplier<StatusEffectInstance> curse;
	/** Also grows on sand, red sand and terracotta. */
	public final boolean desert;
	public final List<RegistryKey<Biome>> biomes;

	Briar(String bush, String berry, float eatDamage, @Nullable java.util.function.Supplier<StatusEffectInstance> curse, boolean desert,
		List<RegistryKey<Biome>> biomes) {
		this.bush = bush; this.berry = berry; this.eatDamage = eatDamage; this.curse = curse; this.desert = desert; this.biomes = biomes;
	}

	@Override
	public String asString() { return bush; }
}
