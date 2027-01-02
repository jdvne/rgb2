package org.devines.syn_packcore_rei;

import me.shedaniel.math.Point;
import me.shedaniel.rei.api.client.gui.screen.DisplayScreen;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.transfer.simple.SimpleTransferHandler;
import me.shedaniel.rei.api.common.transfer.info.stack.SlotAccessor;
import me.shedaniel.rei.api.common.entry.EntryStack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;

/**
 * The input slots of a {@link VariantDisplay}'s page. Where more than one of them changes from variant to variant they hold one item each, all set in the same
 * frame, so REI has nothing to turn, pin or filter slot by slot. Otherwise REI's own slots do. Client only.
 */
public final class Flip {
	private final VariantDisplay display;
	private final Slot[] slots;
	private final boolean flips;
	private final long opened = Util.getMeasuringTimeMs();
	private List<EntryStack<?>> shown;

	public Flip(VariantDisplay display) {
		this.display = display;
		slots = new Slot[display.getInputEntries().size()];
		flips = display.flips();
		shown = display.shown(0, List.of());
	}

	/** The slot of input {@code index}, with its item at {@code at}. */
	public Slot slot(Point at, int index) {
		Slot slot = slots[index] = Widgets.createSlot(at).markInput();
		return flips ? slot.entry(shown.get(index)) : slot.entries(display.getInputEntries().get(index));
	}

	/** Goes on the page too, before the slots. Draws nothing. */
	public Widget clock() { return Widgets.createDrawableWidget((ctx, mouseX, mouseY, delta) -> turn()); }

	private void turn() {
		if (!flips) return;
		List<EntryStack<?>> now = display.shown(Util.getMeasuringTimeMs() - opened, MinecraftClient.getInstance().currentScreen instanceof DisplayScreen s ? s.getIngredientsToNotice() : List.of());
		if (now.equals(shown)) return;
		shown = now;
		for (int i = 0; i < slots.length; i++) if (slots[i] != null) slots[i].clearEntries().entry(now.get(i));
	}

	/** {@code handler}, with the red marks for missing parts on what the page shows right now. REI's own stay where they were for the variant it looked at, up to a second ago. */
	public static SimpleTransferHandler marking(SimpleTransferHandler handler) {
		return new SimpleTransferHandler() {
			@Override public ApplicabilityResult checkApplicable(Context context) { return handler.checkApplicable(context); }
			@Override public Iterable<SlotAccessor> getInputSlots(Context context) { return handler.getInputSlots(context); }
			@Override public Iterable<SlotAccessor> getInventorySlots(Context context) { return handler.getInventorySlots(context); }

			@Override
			public MissingInputRenderer getMissingInputRenderer() {
				return (context, inputs, missing, missingIndices, ctx, mouseX, mouseY, delta, widgets, bounds) -> {
					List<ItemStack> left = new ArrayList<>();
					for (SlotAccessor slot : getInventorySlots(context)) left.add(slot.getItemStack().copy());
					for (Widget widget : widgets) {
						if (!(widget instanceof Slot slot) || slot.getNoticeMark() != Slot.INPUT || !(slot.getCurrentEntry().getValue() instanceof ItemStack want) || want.isEmpty()) continue;
						ItemStack have = left.stream().filter(s -> s.isOf(want.getItem()) && s.getCount() >= want.getCount()).findFirst().orElse(null);
						if (have != null) {
							have.decrement(want.getCount());
							continue;
						}
						var box = slot.getInnerBounds();
						ctx.getMatrices().push();
						ctx.getMatrices().translate(0, 0, 50); // over the item, as REI's
						ctx.fill(box.x, box.y, box.getMaxX(), box.getMaxY(), 0x40FF0000);
						ctx.getMatrices().pop();
					}
				};
			}
		};
	}
}
