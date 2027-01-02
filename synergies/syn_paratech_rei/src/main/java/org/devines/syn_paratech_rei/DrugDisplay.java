package org.devines.syn_paratech_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import org.devines.paratech.ModItems;
import org.devines.paratech.recipe.DrugRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.ArrayList;
import java.util.List;

/** One Drug Machine recipe: its three inputs (empty ones too), the fluid, the bottle, and the data tool (empty if it needs none). Filled in by the server, like the others. */
public class DrugDisplay extends VariantDisplay {
	static final CategoryIdentifier<DrugDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "drug");
	static final int FLUID = DrugRecipe.PARTS, BOTTLE = FLUID + 1, DATA = FLUID + 2;

	static final DisplaySerializer<DrugDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(DrugDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(DrugDisplay::getOutputEntries),
			Codec.INT.fieldOf("ticks").forGetter(d -> d.ticks),
			Codec.INT.fieldOf("data").forGetter(d -> d.data)
		).apply(i, DrugDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, DrugDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), DrugDisplay::getOutputEntries,
			PacketCodecs.VAR_INT, d -> d.ticks,
			PacketCodecs.VAR_INT, d -> d.data,
			DrugDisplay::new));

	final int ticks;
	/** Ordinal of the {@link org.devines.paratech.data.AnomalyData} it needs, or -1 for none. */
	final int data;

	DrugDisplay(RecipeEntry<DrugRecipe> recipe) {
		this(List.of(new Variant(recipe.id().getValue(), inputs(recipe.value()))), List.of(EntryIngredients.of(recipe.value().result())), recipe.value().time(), recipe.value().data().map(Enum::ordinal).orElse(-1));
	}

	private static List<EntryIngredient> inputs(DrugRecipe recipe) {
		List<EntryIngredient> in = new ArrayList<>();
		for (DrugRecipe.Part part : recipe.parts()) in.add(EntryIngredients.ofItemStacks(part.ingredient().getMatchingItems().map(i -> new ItemStack(i, part.count())).toList()));
		while (in.size() < DrugRecipe.PARTS) in.add(EntryIngredient.empty());
		in.add(EntryIngredients.of(recipe.fluid(), recipe.droplets()));
		in.add(EntryIngredients.of(Items.GLASS_BOTTLE));
		in.add(recipe.data().map(d -> EntryIngredients.of(ModItems.tool(d))).orElse(EntryIngredient.empty()));
		return in;
	}

	private DrugDisplay(List<Variant> variants, List<EntryIngredient> outputs, int ticks, int data) {
		super(variants, outputs);
		this.ticks = ticks;
		this.data = data;
	}

	@Override protected Object terms() { return List.of(ticks, data); }
	@Override protected VariantDisplay with(List<Variant> variants) { return new DrugDisplay(variants, getOutputEntries(), ticks, data); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
