package org.devines.devinemod.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;
import org.devines.devinemod.DevineMod;

public final class ModRecipes {
	public static final RecipeType<MachiningRecipe> MACHINING = type("machining");
	public static final RecipeSerializer<MachiningRecipe> MACHINING_SERIALIZER = serializer("machining", MachiningRecipe.CODEC, MachiningRecipe.PACKET_CODEC);
	public static final RecipeType<GrindingRecipe> GRINDING = type("grinding");
	public static final RecipeSerializer<GrindingRecipe> GRINDING_SERIALIZER = serializer("grinding", GrindingRecipe.CODEC, GrindingRecipe.PACKET_CODEC);

	private static <T extends Recipe<?>> RecipeType<T> type(String name) {
		Identifier id = Identifier.of(DevineMod.MOD_ID, name);
		return Registry.register(Registries.RECIPE_TYPE, id, new RecipeType<T>() {
			@Override public String toString() { return id.toString(); }
		});
	}

	private static <T extends Recipe<?>> RecipeSerializer<T> serializer(String name, MapCodec<T> codec, PacketCodec<RegistryByteBuf, T> packet) {
		return Registry.register(Registries.RECIPE_SERIALIZER, Identifier.of(DevineMod.MOD_ID, name), new RecipeSerializer<T>() {
			@Override public MapCodec<T> codec() { return codec; }
			@Override public PacketCodec<RegistryByteBuf, T> packetCodec() { return packet; }
		});
	}

	public static void register() {}

	private ModRecipes() {}
}
