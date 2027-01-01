package org.devines.paratech.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.render.item.property.numeric.NumericProperties;
import net.minecraft.client.render.item.property.numeric.NumericProperty;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StringIdentifiable;
import org.devines.paratech.ModComponents;
import org.devines.paratech.Paratech;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.data.DataToolLook;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** {@code paratech:data_tool} in an item model: how many lights are on, or the core's stage ({@link DataToolLook}). */
record DataToolProperty(Show show) implements NumericProperty {
	enum Show implements StringIdentifiable {
		LIGHTS, CORE;

		static final Codec<Show> CODEC = StringIdentifiable.createCodec(Show::values);

		@Override public String asString() { return name().toLowerCase(java.util.Locale.ROOT); }
	}

	private static final MapCodec<DataToolProperty> CODEC = Show.CODEC.fieldOf("show").xmap(DataToolProperty::new, DataToolProperty::show);

	static void register() { NumericProperties.ID_MAPPER.put(Paratech.id("data_tool"), CODEC); }

	@Override
	public float getValue(ItemStack stack, @Nullable ClientWorld world, @Nullable LivingEntity holder, int seed) {
		List<AnomalyData> data = stack.getOrDefault(ModComponents.DATA, List.of());
		return show == Show.LIGHTS ? DataToolLook.lights(data) : DataToolLook.core(data);
	}

	@Override public MapCodec<DataToolProperty> getCodec() { return CODEC; }
}
