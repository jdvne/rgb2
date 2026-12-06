package org.devines.rubies.mixin;

import net.minecraft.registry.SimpleRegistry;
import net.minecraft.util.Identifier;
import org.devines.rubies.Rubies;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * This mod was called {@code devinemod} up to 0.11.0, and the ruby and raw ruby were Cheloniculture items. Lookups by
 * id in any registry read {@code devinemod:x}, {@code cheloniculture:ruby} and {@code cheloniculture:raw_ruby} as
 * {@code rubies:...}, so blocks, block entities, items and the energy component saved under the old name load as the new
 * ones (chunk palettes, inventories and item components all decode through these lookups).
 */
@Mixin(SimpleRegistry.class)
public class RenamedNamespaceMixin {
	@ModifyVariable(method = {"getEntry(Lnet/minecraft/util/Identifier;)Ljava/util/Optional;", "get(Lnet/minecraft/util/Identifier;)Ljava/lang/Object;",
		"containsId(Lnet/minecraft/util/Identifier;)Z"}, at = @At("HEAD"), argsOnly = true)
	private Identifier rubies$oldNamespace(Identifier id) {
		if (id == null) return null;
		if (Rubies.OLD_ID.equals(id.getNamespace())) return Identifier.of(Rubies.MOD_ID, id.getPath());
		if ("cheloniculture".equals(id.getNamespace()) && (id.getPath().equals("ruby") || id.getPath().equals("raw_ruby"))) return Identifier.of(Rubies.MOD_ID, id.getPath());
		return id;
	}
}
