package org.devines.devinemod.recipe;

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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A shaped recipe for the 4x2 machining table, written like a vanilla shaped recipe:
 * <pre>{ "type": "devinemod:machining", "pattern": ["I I ", "IIII"], "key": {"I": "minecraft:iron_ingot"}, "result": {"id": "devinemod:burr"} }</pre>
 * A space is an empty cell. The pattern may sit anywhere in the grid and may be mirrored left-right; every grid slot
 * outside it must be empty.
 */
public record MachiningRecipe(List<String> pattern, Map<String, Ingredient> key, ItemStack result) implements Recipe<MachiningInput> {
	public static final MapCodec<MachiningRecipe> CODEC = RecordCodecBuilder.<MachiningRecipe>mapCodec(i -> i.group(
		Codec.STRING.listOf().fieldOf("pattern").forGetter(MachiningRecipe::pattern),
		Codec.unboundedMap(Codec.STRING, Ingredient.CODEC).fieldOf("key").forGetter(MachiningRecipe::key),
		ItemStack.VALIDATED_CODEC.fieldOf("result").forGetter(MachiningRecipe::result)
	).apply(i, MachiningRecipe::new)).validate(MachiningRecipe::validate);

	public static final PacketCodec<RegistryByteBuf, MachiningRecipe> PACKET_CODEC = PacketCodec.tuple(
		PacketCodecs.STRING.collect(PacketCodecs.toList()), MachiningRecipe::pattern,
		PacketCodecs.map(HashMap::new, PacketCodecs.STRING, Ingredient.PACKET_CODEC), r -> new HashMap<>(r.key()),
		ItemStack.PACKET_CODEC, MachiningRecipe::result,
		MachiningRecipe::new);

	private static DataResult<MachiningRecipe> validate(MachiningRecipe r) {
		if (r.pattern.isEmpty() || r.pattern.size() > MachiningInput.HEIGHT) return DataResult.error(() -> "pattern needs 1-" + MachiningInput.HEIGHT + " rows");
		int w = r.pattern.getFirst().length();
		if (w == 0 || w > MachiningInput.WIDTH) return DataResult.error(() -> "pattern rows need 1-" + MachiningInput.WIDTH + " columns");
		for (String row : r.pattern) {
			if (row.length() != w) return DataResult.error(() -> "pattern rows must be the same width");
			for (char ch : row.toCharArray()) if (ch != ' ' && !r.key.containsKey(String.valueOf(ch))) return DataResult.error(() -> "pattern uses '" + ch + "' but key has no entry for it");
		}
		for (String k : r.key.keySet()) if (k.length() != 1 || k.equals(" ")) return DataResult.error(() -> "key entries must be single non-space characters: '" + k + "'");
		return DataResult.success(r);
	}

	public int width() { return pattern.getFirst().length(); }

	public int height() { return pattern.size(); }

	/** The ingredient at (x, y) of the pattern, empty for a space. */
	public Optional<Ingredient> cell(int x, int y) {
		char ch = pattern.get(y).charAt(x);
		return ch == ' ' ? Optional.empty() : Optional.of(key.get(String.valueOf(ch)));
	}

	@Override
	public boolean matches(MachiningInput input, World world) {
		for (int oy = 0; oy <= MachiningInput.HEIGHT - height(); oy++)
			for (int ox = 0; ox <= MachiningInput.WIDTH - width(); ox++)
				if (matchesAt(input, ox, oy, false) || matchesAt(input, ox, oy, true)) return true;
		return false;
	}

	private boolean matchesAt(MachiningInput input, int ox, int oy, boolean mirrored) {
		for (int y = 0; y < MachiningInput.HEIGHT; y++) {
			for (int x = 0; x < MachiningInput.WIDTH; x++) {
				ItemStack stack = input.get(x, y);
				int rx = x - ox, ry = y - oy;
				if (rx < 0 || ry < 0 || rx >= width() || ry >= height()) {
					if (!stack.isEmpty()) return false;
					continue;
				}
				if (!Ingredient.matches(cell(mirrored ? width() - 1 - rx : rx, ry), stack)) return false;
			}
		}
		return true;
	}

	/** Every grid layout (offset and mirror) the recipe accepts, as slot -> ingredient; for tests and recipe viewers. */
	public List<Map<Integer, Ingredient>> layouts() {
		List<Map<Integer, Ingredient>> out = new ArrayList<>();
		for (int oy = 0; oy <= MachiningInput.HEIGHT - height(); oy++)
			for (int ox = 0; ox <= MachiningInput.WIDTH - width(); ox++)
				for (boolean m : new boolean[]{false, true}) {
					Map<Integer, Ingredient> layout = new HashMap<>();
					for (int y = 0; y < height(); y++) for (int x = 0; x < width(); x++) {
						int slot = (oy + y) * MachiningInput.WIDTH + ox + x;
						cell(m ? width() - 1 - x : x, y).ifPresent(ing -> layout.put(slot, ing));
					}
					if (!out.contains(layout)) out.add(layout);
				}
		return out;
	}

	@Override public ItemStack craft(MachiningInput input, RegistryWrapper.WrapperLookup registries) { return result.copy(); }
	@Override public boolean isIgnoredInRecipeBook() { return true; }
	@Override public RecipeSerializer<MachiningRecipe> getSerializer() { return ModRecipes.MACHINING_SERIALIZER; }
	@Override public RecipeType<MachiningRecipe> getType() { return ModRecipes.MACHINING; }
	@Override public IngredientPlacement getIngredientPlacement() { return IngredientPlacement.NONE; }
	@Override public RecipeBookCategory getRecipeBookCategory() { return RecipeBookCategories.CRAFTING_MISC; }
}
