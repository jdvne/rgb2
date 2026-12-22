package org.devines.paratech.mixin;

import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.feature.util.PlacedFeatureIndexer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;
import java.util.function.Supplier;

/** The order features generate in, which {@code /paratech find large_drone} needs to predict them. */
@Mixin(ChunkGenerator.class)
public interface ChunkGeneratorAccessor {
	@Accessor("indexedFeaturesListSupplier") Supplier<List<PlacedFeatureIndexer.IndexedFeatures>> paratech$features();
}
