package org.devines.paratech.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import org.devines.paratech.Rf;
import org.devines.paratech.screen.AlloyFurnaceScreenHandler;
import org.devines.paratech.screen.CrafterScreenHandler;
import org.devines.paratech.screen.EnergyScreenHandler;
import org.devines.paratech.screen.FilterScreenHandler;
import org.devines.paratech.screen.ParaScreenHandler;
import org.devines.paratech.screen.ReconstitutionTableScreenHandler;
import org.devines.paratech.screen.StorageScreenHandler;

/** One small screen per handler. */
final class Screens {
	static final class AlloyFurnace extends ParaScreen<AlloyFurnaceScreenHandler> {
		AlloyFurnace(AlloyFurnaceScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			Gui.arrow(ctx, x + 96, y + 36, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, Gui.SHADOW);
			Gui.gauge(ctx, x + 72, y + 46, 6, 26, handler.get(3) / (float) Rf.LAVA_TICKS, Gui.HEAT);
			hover(71, 45, 8, 28, Text.translatable("tooltip.paratech.heat", (handler.get(3) + 199) / 200));
		}
	}

	static final class ReconstitutionTable extends ParaScreen<ReconstitutionTableScreenHandler> {
		ReconstitutionTable(ReconstitutionTableScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			int mid = ReconstitutionTableScreenHandler.GRID_Y + 18;
			Gui.arrow(ctx, x + 119, y + mid, 0, Gui.WORK, Gui.SHADOW);
			label(ctx, Text.translatable("gui.paratech.data"), ReconstitutionTableScreenHandler.DATA_X + 8, mid + 20, true);
		}
	}

	static final class Crafter extends ParaScreen<CrafterScreenHandler> {
		Crafter(CrafterScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			boolean powered = handler.get(0) >= Rf.CRAFTER_PER_TICK;
			label(ctx, Text.translatable("gui.paratech.recipe"), 27, 17, false);
			label(ctx, Text.translatable("gui.paratech.stock"), handler.stockX - 1, 17, false);
			Gui.downArrow(ctx, x + handler.outX + 3, y + handler.topY + 20, handler.get(1) / (float) Rf.CRAFT_TICKS, Gui.WORK, powered ? Gui.SHADOW : Gui.blockedPulse());
			energy(ctx, 10, handler.topY, handler.reconstitutes ? 88 : 52, Rf.CRAFTER_MAX);
		}
	}

	static final class Energy extends ParaScreen<EnergyScreenHandler> {
		Energy(EnergyScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			if (handler.bank) {
				Gui.arrow(ctx, x + 66, y + 48, 0, Gui.WORK, Gui.SHADOW);
				Gui.arrow(ctx, x + 91, y + 48, 0, Gui.WORK, Gui.SHADOW);
				label(ctx, Text.translatable("gui.paratech.drain"), 52, 37, true);
				label(ctx, Text.translatable("gui.paratech.charge"), 124, 37, true);
				label(ctx, Text.translatable("tooltip.paratech.rf", handler.get(0), Rf.BANK_MAX), 88, 21, true);
				energy(ctx, 10, 17, 52, Rf.BANK_MAX);
				return;
			}
			int rate = handler.get(1), max = rate == Rf.MOTION_PER_TICK ? Rf.MOTION_MAX : Rf.SPAWNER_MAX;
			energy(ctx, 10, 17, 52, max);
			label(ctx, Text.translatable("gui.paratech.rate", rate), 92, 32, true);
			if (rate == 0) label(ctx, Text.translatable("gui.paratech.no_spawner"), 92, 46, true);
		}
	}

	/** Counts are drawn here, since they can pass a stack; an entry that is set but empty shows a faded item. */
	static final class Storage extends ParaScreen<StorageScreenHandler> {
		Storage(StorageScreenHandler h, PlayerInventory inv, Text title) {
			super(h, inv, title);
			if (h.entries > 1) playerInventoryTitleY = -1000; // the catalog's grid leaves no room for the label
		}

		@Override protected int ghostFill() { return Gui.SHADOW; }

		@Override
		protected void drawMachine(DrawContext ctx) {
			if (handler.entries == 1) label(ctx, Text.translatable("gui.paratech.count", handler.count(0)), 88, 47, true);
		}

		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			if (!(slot instanceof ParaScreenHandler.Ghost)) { super.drawSlot(ctx, slot); return; }
			ItemStack stack = slot.getStack();
			if (stack.isEmpty()) return;
			int n = handler.count(slot.id);
			ctx.drawItem(stack, slot.x, slot.y);
			ctx.drawStackOverlay(textRenderer, stack, slot.x, slot.y, handler.entries == 1 || n == 1 ? "" : String.valueOf(n));
			if (n > 0) return;
			ctx.getMatrices().push();
			ctx.getMatrices().translate(0, 0, 180);
			ctx.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, Gui.GHOST);
			ctx.getMatrices().pop();
		}
	}

	static final class Filter extends ParaScreen<FilterScreenHandler> {
		Filter(FilterScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }
		@Override protected void drawMachine(DrawContext ctx) {}
	}

	private Screens() {}
}
