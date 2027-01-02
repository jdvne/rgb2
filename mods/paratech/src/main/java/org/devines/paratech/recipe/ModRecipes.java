package org.devines.paratech.recipe;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.recipe.AbstractCookingRecipe;
import net.minecraft.recipe.BlastingRecipe;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.SmeltingRecipe;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import org.devines.paratech.Paratech;

public final class ModRecipes {
	public static final RecipeType<AlloyRecipe> ALLOYING = type("alloying");
	public static final RecipeSerializer<AlloyRecipe> ALLOYING_SERIALIZER = serializer("alloying", AlloyRecipe.CODEC, AlloyRecipe.PACKET_CODEC);
	public static final RecipeType<ReconstitutionRecipe> RECONSTITUTION = type("reconstitution");
	public static final RecipeSerializer<ReconstitutionRecipe> RECONSTITUTION_SERIALIZER = serializer("reconstitution", ReconstitutionRecipe.CODEC, ReconstitutionRecipe.PACKET_CODEC);
	public static final RecipeType<ConversionRecipe> COMPRESSION = type("compression"), ENCODING = type("encoding");
	public static final RecipeSerializer<ConversionRecipe> COMPRESSION_SERIALIZER = conversion("compression", ConversionRecipe.Kind.COMPRESSION), ENCODING_SERIALIZER = conversion("encoding", ConversionRecipe.Kind.ENCODING);
	public static final RecipeType<DrugRecipe> DRUG = type("drug");
	public static final RecipeSerializer<DrugRecipe> DRUG_SERIALIZER = serializer("drug", DrugRecipe.CODEC, DrugRecipe.PACKET_CODEC);
	public static final RecipeSerializer<SmeltingRecipe> COUNTED_SMELTING = cooking("counted_smelting", CountedCooking.Smelting::new, 200);
	public static final RecipeSerializer<BlastingRecipe> COUNTED_BLASTING = cooking("counted_blasting", CountedCooking.Blasting::new, 100);
	public static final RecipeSerializer<ChargedRecipe> CHARGED = serializer("charged", ChargedRecipe.CODEC, ChargedRecipe.PACKET_CODEC);

	/** Vanilla's packet format already carries the count; only the JSON one needs replacing. */
	private static <T extends AbstractCookingRecipe> RecipeSerializer<T> cooking(String name, AbstractCookingRecipe.RecipeFactory<T> factory, int time) {
		return serializer(name, CountedCooking.codec(factory, time), new AbstractCookingRecipe.Serializer<>(factory, time).packetCodec());
	}

	private static RecipeSerializer<ConversionRecipe> conversion(String name, ConversionRecipe.Kind kind) { return serializer(name, kind.codec(), kind.packetCodec()); }

	private static <T extends Recipe<?>> RecipeType<T> type(String name) {
		return Registry.register(Registries.RECIPE_TYPE, Paratech.id(name), new RecipeType<T>() {
			@Override public String toString() { return Paratech.MOD_ID + ":" + name; }
		});
	}

	private static <T extends Recipe<?>> RecipeSerializer<T> serializer(String name, MapCodec<T> codec, PacketCodec<RegistryByteBuf, T> packet) {
		return Registry.register(Registries.RECIPE_SERIALIZER, Paratech.id(name), new RecipeSerializer<T>() {
			@Override public MapCodec<T> codec() { return codec; }
			@Override public PacketCodec<RegistryByteBuf, T> packetCodec() { return packet; }
		});
	}

	public static void register() {}

	private ModRecipes() {}
}
