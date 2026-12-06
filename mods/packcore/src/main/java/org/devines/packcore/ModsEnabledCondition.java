package org.devines.packcore;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceCondition;
import net.fabricmc.fabric.api.resource.conditions.v1.ResourceConditionType;
import net.minecraft.registry.RegistryOps;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Data-pack load condition {@code packcore:mods_enabled}: true when every listed mod is installed and not soft-disabled
 * ({@link PackCore#isEnabled}). Unlike {@code fabric:all_mods_loaded} it respects config/packcore.json. Example, a
 * recipe a synergy replaces: {@code "fabric:load_conditions": [{"condition": "fabric:not", "value":
 * {"condition": "packcore:mods_enabled", "values": ["syn_a_b"]}}]}.
 */
public record ModsEnabledCondition(List<String> modIds) implements ResourceCondition {
	public static final MapCodec<ModsEnabledCondition> CODEC = Codec.STRING.listOf().fieldOf("values").xmap(ModsEnabledCondition::new, ModsEnabledCondition::modIds);
	public static final ResourceConditionType<ModsEnabledCondition> TYPE = ResourceConditionType.create(Identifier.of(PackCore.MOD_ID, "mods_enabled"), CODEC);

	@Override
	public ResourceConditionType<?> getType() { return TYPE; }

	@Override
	public boolean test(@Nullable RegistryOps.RegistryInfoGetter registryInfo) {
		return modIds.stream().allMatch(PackCore::isEnabled);
	}
}
