package org.devines.syn_packcore_rei;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import me.shedaniel.rei.api.common.display.basic.BasicDisplay;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.entry.InputIngredient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * A page that flips through every way to lay out the same thing: a recipe's mirror image, or recipes that differ only in
 * what goes in ({@link Merging} puts those together). REI turns each slot over on a clock of its own, so here each {@link Variant} is a
 * whole layout, and {@link Flip} changes all the slots at once.
 *
 * <p>{@link #getInputEntries} is every item each slot ever holds, which is what REI looks things up in.
 */
public abstract class VariantDisplay extends BasicDisplay {
	/** What goes in every slot (empty ones too), and the recipe that says so. */
	public record Variant(Identifier recipe, List<EntryIngredient> slots) {
		private static final Codec<Variant> CODEC = RecordCodecBuilder.create(i -> i.group(
			Identifier.CODEC.fieldOf("recipe").forGetter(Variant::recipe),
			EntryIngredient.codec().listOf().fieldOf("slots").forGetter(Variant::slots)).apply(i, Variant::new));
		private static final PacketCodec<RegistryByteBuf, Variant> PACKET_CODEC = PacketCodec.tuple(
			Identifier.PACKET_CODEC, Variant::recipe,
			EntryIngredient.streamCodec().collect(PacketCodecs.toList()), Variant::slots, Variant::new);
	}

	/** For a subclass's serializer, with {@link #variants}. */
	public static final Codec<List<Variant>> CODEC = Variant.CODEC.listOf();
	public static final PacketCodec<RegistryByteBuf, List<Variant>> PACKET_CODEC = Variant.PACKET_CODEC.collect(PacketCodecs.toList());
	/** How long each variant shows, as long as REI shows an item of a tag. */
	static final int SHOW_MILLIS = 1_000;

	private final List<Variant> variants;

	protected VariantDisplay(List<Variant> variants, List<EntryIngredient> outputs) {
		super(union(variants), outputs, Optional.of(variants.getFirst().recipe));
		this.variants = List.copyOf(variants);
	}

	public final List<Variant> variants() { return variants; }

	/** What else recipes on one page must have in common, besides the result and how many of something each slot takes: time, data. Compared with equals. */
	protected abstract Object terms();

	/** This page with these variants. */
	protected abstract VariantDisplay with(List<Variant> variants);

	private static List<EntryIngredient> union(List<Variant> variants) {
		return IntStream.range(0, variants.getFirst().slots.size())
			.mapToObj(i -> EntryIngredient.of(variants.stream().flatMap(v -> v.slots.get(i).stream()).filter(s -> !s.isEmpty()).distinct().toList())).toList();
	}

	/** Whether more than one slot changes from variant to variant, so that they have to change together. */
	public final boolean flips() {
		return IntStream.range(0, getInputEntries().size()).filter(i -> variants.stream().anyMatch(v -> !v.slots.get(i).equals(variants.getFirst().slots.get(i)))).count() > 1;
	}

	/** What each slot shows {@code millis} after the page opened: always one whole variant. Those that use one of the items in {@code noticed}, if any do, are the only ones shown. */
	public final List<EntryStack<?>> shown(long millis, Collection<? extends EntryStack<?>> noticed) {
		List<Variant> of = variants.stream().filter(v -> v.slots.stream().anyMatch(s -> noticed.stream().anyMatch(s::contains))).toList();
		if (of.isEmpty()) of = variants;
		int turn = (int) (millis / SHOW_MILLIS), round = turn / of.size();
		List<EntryStack<?>> out = new ArrayList<>();
		for (EntryIngredient slot : of.get(turn % of.size()).slots)
			out.add(slot.isEmpty() ? EntryStack.empty() : slot.stream().filter(noticed::contains).findFirst().orElse(slot.get(round % slot.size())));
		return out;
	}

	/** The first variant {@code player} has the parts for, or just the first. REI, too, counts only what is on the player. */
	public final Variant choose(@Nullable PlayerEntity player) {
		if (variants.size() == 1 || player == null) return variants.getFirst();
		return variants.stream().filter(v -> enough(v, player.getInventory().main)).findFirst().orElse(variants.getFirst());
	}

	private static boolean enough(Variant variant, List<ItemStack> there) {
		List<ItemStack> left = there.stream().map(ItemStack::copy).toList();
		for (EntryIngredient slot : variant.slots) {
			if (slot.isEmpty()) continue;
			ItemStack use = left.stream().filter(s -> slot.stream().anyMatch(e -> e.getValue() instanceof ItemStack want && ItemStack.areItemsAndComponentsEqual(want, s) && s.getCount() >= want.getCount())).findFirst().orElse(null);
			if (use == null) return false;
			use.decrement(((ItemStack) slot.getFirst().getValue()).getCount());
		}
		return true;
	}

	/** One variant, never a mix of several: what REI's + moves in. */
	@Override
	public List<InputIngredient<EntryStack<?>>> getInputIngredients(@Nullable ScreenHandler menu, @Nullable PlayerEntity player) {
		List<EntryIngredient> slots = choose(player).slots;
		return IntStream.range(0, slots.size()).mapToObj(i -> InputIngredient.of(i, slots.get(i))).toList();
	}
}
