package org.devines.paratech.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.Ingredient;
import net.minecraft.recipe.IngredientPlacement;
import net.minecraft.recipe.Recipe;
import net.minecraft.recipe.RecipeSerializer;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.book.RecipeBookCategories;
import net.minecraft.recipe.book.RecipeBookCategory;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.world.World;
import org.devines.paratech.data.AnomalyData;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A shaped 3x3 recipe with four extra corners and the anomaly data it needs, if any:
 * <pre>{"type": "paratech:reconstitution", "pattern": ["kEk", "E E", "kEk"], "corners": "W  W", "key": {...}, "data": "perpetual_motion_1", "result": {...}}</pre>
 * {@code data} can also be a list, and then all of it is needed, on the one data tool there is a slot for: <pre>"data": ["memetics_1", "thaumaturgy_1"]</pre>
 * Corners read top left, top right, bottom left, bottom right; a space is an empty cell.
 */
public record ReconstitutionRecipe(List<String> pattern, String corners, Map<String, Ingredient> key, List<AnomalyData> data, ItemStack result) implements Recipe<GridInput> {
	private static final Codec<List<AnomalyData>> DATA = Codec.withAlternative(AnomalyData.CODEC.listOf(), AnomalyData.CODEC, List::of);
	public static final MapCodec<ReconstitutionRecipe> CODEC = RecordCodecBuilder.<ReconstitutionRecipe>mapCodec(i -> i.group(
		Codec.STRING.listOf(3, 3).fieldOf("pattern").forGetter(ReconstitutionRecipe::pattern),
		Codec.STRING.optionalFieldOf("corners", "    ").forGetter(ReconstitutionRecipe::corners),
		Codec.unboundedMap(Codec.STRING, Ingredient.CODEC).fieldOf("key").forGetter(ReconstitutionRecipe::key),
		DATA.optionalFieldOf("data", List.of()).forGetter(ReconstitutionRecipe::data),
		ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(ReconstitutionRecipe::result)
	).apply(i, ReconstitutionRecipe::new)).validate(ReconstitutionRecipe::validate);
	public static final PacketCodec<RegistryByteBuf, ReconstitutionRecipe> PACKET_CODEC = PacketCodec.tuple(
		PacketCodecs.STRING.collect(PacketCodecs.toList()), ReconstitutionRecipe::pattern, PacketCodecs.STRING, ReconstitutionRecipe::corners,
		PacketCodecs.map(HashMap::new, PacketCodecs.STRING, Ingredient.PACKET_CODEC), r -> new HashMap<>(r.key()),
		AnomalyData.PACKET_CODEC.<RegistryByteBuf>cast().collect(PacketCodecs.toList()), ReconstitutionRecipe::data, ItemStack.PACKET_CODEC, ReconstitutionRecipe::result, ReconstitutionRecipe::new);

	private static DataResult<ReconstitutionRecipe> validate(ReconstitutionRecipe r) {
		String cells = r.cells();
		if (cells.length() != 13 || r.corners.length() != 4) return DataResult.error(() -> "pattern needs three rows of three, and corners four cells");
		for (char c : cells.toCharArray()) if (c != ' ' && !r.key.containsKey(String.valueOf(c))) return DataResult.error(() -> "no key for '" + c + "'");
		return DataResult.success(r);
	}

	/** All 13 cells: the grid row by row, then the corners. */
	private String cells() { return String.join("", pattern) + corners; }

	public Optional<Ingredient> cell(int i) {
		char c = cells().charAt(i);
		return c == ' ' ? Optional.empty() : Optional.of(key.get(String.valueOf(c)));
	}

	@Override
	public boolean matches(GridInput input, World world) {
		if (input.size() != 13 || !AnomalyData.coversAll(input.data(), data)) return false;
		for (int i = 0; i < 13; i++) if (!Ingredient.matches(cell(i), input.getStackInSlot(i))) return false;
		return true;
	}

	@Override public ItemStack craft(GridInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<ReconstitutionRecipe> getSerializer() { return ModRecipes.RECONSTITUTION_SERIALIZER; }
	@Override public RecipeType<ReconstitutionRecipe> getType() { return ModRecipes.RECONSTITUTION; }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
