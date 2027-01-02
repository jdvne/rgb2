package org.devines.syn_paratech_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.display.DisplaySerializer;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.util.EntryIngredients;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.text.Text;
import net.minecraft.text.Texts;
import org.devines.paratech.ModItems;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.recipe.ReconstitutionRecipe;
import org.devines.syn_packcore_rei.VariantDisplay;

import java.util.ArrayList;
import java.util.List;

/** One Reconstitution Table recipe: 13 cells (empty ones too), then the data tool (empty if it needs none). 1.21.4 clients don't get recipes, so the server fills these in and REI sends them over. */
public class ReconstitutionDisplay extends VariantDisplay {
	static final CategoryIdentifier<ReconstitutionDisplay> ID = CategoryIdentifier.of(ReiCommonPlugin.MOD_ID, "reconstitution");

	static final DisplaySerializer<ReconstitutionDisplay> SERIALIZER = DisplaySerializer.of(
		RecordCodecBuilder.mapCodec(i -> i.group(
			VariantDisplay.CODEC.fieldOf("variants").forGetter(ReconstitutionDisplay::variants),
			EntryIngredient.codec().listOf().fieldOf("outputs").forGetter(ReconstitutionDisplay::getOutputEntries),
			Codec.INT.listOf().fieldOf("data").forGetter(d -> d.data)
		).apply(i, ReconstitutionDisplay::new)),
		PacketCodec.tuple(
			VariantDisplay.PACKET_CODEC, ReconstitutionDisplay::variants,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), ReconstitutionDisplay::getOutputEntries,
			PacketCodecs.VAR_INT.<net.minecraft.network.RegistryByteBuf>cast().collect(PacketCodecs.toList()), d -> d.data,
			ReconstitutionDisplay::new));

	/** Ordinals of all the {@link AnomalyData} it needs. */
	final List<Integer> data;

	ReconstitutionDisplay(RecipeEntry<ReconstitutionRecipe> recipe) {
		this(List.of(new Variant(recipe.id().getValue(), inputs(recipe.value()))), List.of(EntryIngredients.of(recipe.value().result())),
			recipe.value().data().stream().map(Enum::ordinal).toList());
	}

	private static List<EntryIngredient> inputs(ReconstitutionRecipe recipe) {
		List<EntryIngredient> in = new ArrayList<>();
		for (int i = 0; i < 13; i++) in.add(recipe.cell(i).map(EntryIngredients::ofIngredient).orElse(EntryIngredient.empty()));
		in.add(recipe.data().isEmpty() ? EntryIngredient.empty() : EntryIngredients.of(ModItems.tool(recipe.data().toArray(AnomalyData[]::new))));
		return in;
	}

	private ReconstitutionDisplay(List<Variant> variants, List<EntryIngredient> outputs, List<Integer> data) {
		super(variants, outputs);
		this.data = data;
	}

	/** "Needs T1 Formation data"; several kinds leave no room on the page for more than their names. */
	Text needs() {
		if (data.isEmpty()) return Text.translatable("rei.syn_paratech_rei.needs_none");
		List<Text> kinds = data.stream().<Text>map(d -> AnomalyData.values()[d].text()).toList();
		return kinds.size() == 1 ? Text.translatable("rei.syn_paratech_rei.needs", kinds.getFirst()) : Texts.join(kinds, Text.literal(" + "));
	}

	@Override protected Object terms() { return data; }
	@Override protected VariantDisplay with(List<Variant> variants) { return new ReconstitutionDisplay(variants, getOutputEntries(), data); }
	@Override public CategoryIdentifier<?> getCategoryIdentifier() { return ID; }
	@Override public DisplaySerializer<? extends Display> getSerializer() { return SERIALIZER; }
}
