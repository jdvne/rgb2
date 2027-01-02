package org.devines.paratech.client;

import net.fabricmc.fabric.api.transfer.v1.client.fluid.FluidVariantRendering;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariantAttributes;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.Slot;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import org.devines.packcore.Power;
import org.devines.paratech.ModItems;
import org.devines.paratech.Rf;
import org.devines.paratech.bridge.BridgeBlockEntity;
import org.devines.paratech.bridge.BridgeKind;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.machine.BreakingMachineBlockEntity;
import org.devines.paratech.machine.HandiworkMachineBlockEntity;
import org.devines.paratech.machine.ConverterBlockEntity;
import org.devines.paratech.machine.DamageMachineBlockEntity;
import org.devines.paratech.machine.DrugMachineBlockEntity;
import org.devines.paratech.machine.Processed;
import org.devines.paratech.machine.ProcessingExperimentBlock;
import org.devines.paratech.machine.ProcessingExperimentBlockEntity;
import org.devines.paratech.machine.PlacingMachineBlockEntity;
import org.devines.paratech.machine.WorkBlockEntity;
import org.devines.paratech.screen.AlloyScreenHandler;
import org.devines.paratech.screen.BreakingMachineScreenHandler;
import org.devines.paratech.screen.BridgeScreenHandler;
import org.devines.paratech.screen.ConverterScreenHandler;
import org.devines.paratech.screen.CrafterScreenHandler;
import org.devines.paratech.screen.DamageMachineScreenHandler;
import org.devines.paratech.screen.DrugMachineScreenHandler;
import org.devines.paratech.screen.EnergyScreenHandler;
import org.devines.paratech.screen.FilterScreenHandler;
import org.devines.paratech.screen.HandiworkScreenHandler;
import org.devines.paratech.screen.ParaScreenHandler;
import org.devines.paratech.screen.ProcessingExperimentScreenHandler;
import org.devines.paratech.screen.PlacingMachineScreenHandler;
import org.devines.paratech.screen.ReconstitutionTableScreenHandler;
import org.devines.paratech.screen.StorageScreenHandler;
import org.devines.paratech.screen.WorkScreenHandler;

/** One small screen per handler. */
final class Screens {
	static final class Alloy extends ParaScreen<AlloyScreenHandler> {
		Alloy(AlloyScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override protected boolean powered() { return handler.powered; }

		@Override
		protected void drawMachine(DrawContext ctx) {
			boolean starved = handler.powered && handler.get(0) < Rf.ALLOY_PER_TICK;
			Gui.arrow(ctx, x + 96, y + 36, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, starved ? Gui.blockedPulse() : Gui.SHADOW);
			if (handler.powered) { energy(ctx, 10, 17, 52, Rf.ALLOY_MAX); return; }
			Gui.gauge(ctx, x + 72, y + 46, 6, 26, handler.get(3) / (float) Rf.LAVA_TICKS, Gui.HEAT);
			hover(71, 45, 8, 28, Text.translatable("tooltip.paratech.heat", (handler.get(3) + 199) / 200));
		}
	}

	static final class Breaking extends ParaScreen<BreakingMachineScreenHandler> {
		private ModeButton list;

		Breaking(BreakingMachineScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void init() {
			super.init();
			list = addDrawableChild(new ModeButton(x + 28, y + 56, 66, () -> client.interactionManager.clickButton(handler.syncId, BreakingMachineScreenHandler.SWITCH_LIST)));
		}

		@Override
		protected void drawMachine(DrawContext ctx) {
			var status = BreakingMachineBlockEntity.Status.values()[Math.floorMod(handler.get(3), BreakingMachineBlockEntity.Status.values().length)];
			boolean blocked = status == BreakingMachineBlockEntity.Status.POWER || status == BreakingMachineBlockEntity.Status.FULL;
			Gui.arrow(ctx, x + 60, y + 36, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			list.visible = handler.filtered();
			list.setMessage(Text.translatable(handler.blacklist() ? "gui.paratech.breaking.blacklist" : "gui.paratech.breaking.whitelist"));
			trouble(ctx, "breaking", status, 88, 75);
			energy(ctx, 10, 17, 52, Rf.BREAKER_MAX);
		}

		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			super.drawSlot(ctx, slot);
			if (slot.id == BreakingMachineBlockEntity.SLOT_FILTER && !slot.hasStack()) Gui.faded(ctx, new ItemStack(ModItems.TUBE_FILTER), slot.x, slot.y);
		}
	}

	static final class Damage extends ParaScreen<DamageMachineScreenHandler> {
		private ExperienceButton take;

		Damage(DamageMachineScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void init() {
			super.init();
			take = addDrawableChild(new ExperienceButton(x + 28, y + 56, 66, () -> client.interactionManager.clickButton(handler.syncId, DamageMachineScreenHandler.TAKE_EXPERIENCE)));
		}

		@Override
		protected void drawMachine(DrawContext ctx) {
			var status = DamageMachineBlockEntity.Status.values()[Math.floorMod(handler.get(3), DamageMachineBlockEntity.Status.values().length)];
			boolean blocked = status == DamageMachineBlockEntity.Status.POWER || status == DamageMachineBlockEntity.Status.FULL;
			take.show(handler.get(4));
			Gui.arrow(ctx, x + 50, y + 28, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			trouble(ctx, "damage", status, 88, 75);
			energy(ctx, 10, 17, 52, Rf.DAMAGE_MAX);
		}
	}

	static final class Converter extends ParaScreen<ConverterScreenHandler> {
		Converter(ConverterScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			var status = ConverterBlockEntity.Status.values()[Math.floorMod(handler.get(3), ConverterBlockEntity.Status.values().length)];
			boolean blocked = status == ConverterBlockEntity.Status.FULL || status == ConverterBlockEntity.Status.WATER || status == ConverterBlockEntity.Status.POWER;
			Gui.arrow(ctx, x + 82, y + 30, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			if (status != ConverterBlockEntity.Status.NOTHING) trouble(ctx, "converter", status, 93, 56, handler.get(4));
			energy(ctx, 10, 17, 52, handler.kind.maxEnergy);
		}
	}

	static final class Processing extends ParaScreen<ProcessingExperimentScreenHandler> {
		Processing(ProcessingExperimentScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			Processed done = handler.processed();
			for (int k = 0; k < ProcessingExperimentBlockEntity.KINDS; k++)
				label(ctx, Text.literal(done.of(k) + "/" + ProcessingExperimentBlockEntity.quota(k)), ProcessingExperimentScreenHandler.KIND_X[k], ProcessingExperimentScreenHandler.SLOT_Y + 21, true);
			Gui.bar(ctx, x + 32, y + 55, 130, 7, done.ticksDone() / (float) Processed.TOTAL_TICKS, done.complete() ? Gui.DATA : Gui.WORK);
			label(ctx, status(done), 97, 68, true);
			energy(ctx, 10, 17, 58, Rf.EXPERIMENT_MAX);
		}

		private Text status(Processed done) {
			int left = (Processed.TOTAL_TICKS - done.ticksDone() + 19) / 20;
			return switch (ProcessingExperimentBlock.Stage.values()[Math.floorMod(handler.get(5), ProcessingExperimentBlock.Stage.values().length)]) {
				case SOURCE -> Text.translatable("gui.paratech.processing.source", AnomalyData.PROCESSING_1.text());
				case DORMANT -> Text.translatable("gui.paratech.processing.dormant");
				case WORKING -> Text.translatable("gui.paratech.processing.working", left / 60, String.format("%02d", left % 60));
				case IDLE -> Text.translatable(done.allCogs() || handler.holdsCogs() ? "gui.paratech.processing.power" : "gui.paratech.processing.idle");
			};
		}

		/** Empty slots show the cog that goes there, while it still needs any. */
		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			super.drawSlot(ctx, slot);
			int kind = ProcessingExperimentBlockEntity.kind(slot.id);
			if (slot.id < ProcessingExperimentBlockEntity.SLOTS && !slot.hasStack() && handler.room(kind) > 0) Gui.faded(ctx, new ItemStack(ProcessingExperimentBlockEntity.cog(kind)), slot.x, slot.y);
		}
	}

	static final class Drug extends ParaScreen<DrugMachineScreenHandler> {
		Drug(DrugMachineScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			var all = DrugMachineBlockEntity.Status.values();
			var status = all[Math.floorMod(handler.get(3), all.length)];
			boolean blocked = status != DrugMachineBlockEntity.Status.NOTHING && status != DrugMachineBlockEntity.Status.WORKING;
			Gui.arrow(ctx, x + 102, y + 33, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			trouble(ctx, "drug", status, 88, 76);
			energy(ctx, 10, 17, 52, Rf.DRUG_MAX);
			FluidVariant fluid = FluidVariant.of(Registries.FLUID.get(handler.get(5)));
			Gui.gauge(ctx, x + 28, y + 17, 12, 52, handler.get(4) / (float) Rf.DRUG_TANK, fluid.isBlank() ? 0 : 0xFF000000 | FluidVariantRendering.getColor(fluid));
			hover(27, 16, 14, 54, handler.get(4) == 0 ? Text.translatable("tooltip.paratech.tank_empty") : Text.translatable("tooltip.paratech.tank", FluidVariantAttributes.getName(fluid), handler.get(4) / 81, Rf.DRUG_TANK / 81));
		}

		/** Empty slots show what goes there. */
		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			super.drawSlot(ctx, slot);
			if (slot.id >= HINTS.length || slot.hasStack()) return;
			Gui.faded(ctx, new ItemStack(HINTS[slot.id]), slot.x, slot.y);
		}

		private static final Item[] HINTS = {Items.WATER_BUCKET, Items.GLASS_BOTTLE, ModItems.ANOMALOUS_DATA_TOOL};
	}

	static final class ReconstitutionTable extends ParaScreen<ReconstitutionTableScreenHandler> {
		ReconstitutionTable(ReconstitutionTableScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override protected boolean powered() { return false; }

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
			label(ctx, Text.translatable("gui.paratech.recipe"), handler.gridX - 1, 17, false);
			label(ctx, Text.translatable("gui.paratech.stock"), handler.stockX - 1, 17, false);
			Gui.downArrow(ctx, x + handler.outX + 3, y + handler.topY + 20, handler.get(1) / (float) Rf.CRAFT_TICKS, Gui.WORK, powered ? Gui.SHADOW : Gui.blockedPulse());
			energy(ctx, 10, handler.topY, handler.reconstitutes ? 88 : 70, Rf.CRAFTER_MAX);
			if (handler.reconstitutes) label(ctx, Text.translatable("gui.paratech.data"), CrafterScreenHandler.DATA_X + 8, handler.topY + 56, true);
		}

		/** Stock slots whose cell is empty can't be used: they are flat gray. */
		@Override protected int fill(Slot slot) { return handler.isStock(slot) && handler.wanted(slot).isEmpty() ? 0xFFB9B9B9 : super.fill(slot); }

		/** Stock slots that are out show what goes in them. */
		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			super.drawSlot(ctx, slot);
			if (handler.isStock(slot) && !slot.hasStack() && !handler.wanted(slot).isEmpty()) Gui.faded(ctx, handler.wanted(slot), slot.x, slot.y);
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
				label(ctx, Text.translatable("tooltip.paratech.rf", Power.number(handler.get(0)), Power.text(handler.get(1))), 88, 21, true);
				energy(ctx, 10, 17, 52, Math.max(1, handler.get(1)));
				return;
			}
			int rate = handler.get(1);
			if (rate == Rf.CREATIVE_PER_TICK) {
				Gui.gauge(ctx, x + 10, y + 17, 10, 52, 1, Gui.RF);
				label(ctx, Text.translatable("gui.paratech.unlimited"), 92, 32, true);
				return;
			}
			energy(ctx, 10, 17, 52, Math.max(1, handler.get(2)));
			label(ctx, Text.translatable("gui.paratech.rate", Power.text(rate)), 92, 32, true);
			if (rate == 0) label(ctx, Text.translatable("gui.paratech.no_spawner"), 92, 46, true);
		}
	}

	/** Counts are drawn here, since they can pass a stack; an entry that is set but empty shows a faded item. */
	static final class Storage extends ParaScreen<StorageScreenHandler> {
		Storage(StorageScreenHandler h, PlayerInventory inv, Text title) {
			super(h, inv, title);
			if (h.entries > 1) playerInventoryTitleY = -1000; // the catalog's grid leaves no room for the label
		}

		@Override protected boolean powered() { return false; }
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
			if (n == 0) { Gui.faded(ctx, stack, slot.x, slot.y); return; }
			ctx.drawItem(stack, slot.x, slot.y);
			ctx.drawStackOverlay(textRenderer, stack, slot.x, slot.y, handler.entries == 1 || n == 1 ? "" : String.valueOf(n));
		}
	}

	/** The handiwork and furnace machines. */
	static final class Work extends ParaScreen<WorkScreenHandler> {
		Work(WorkScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			var status = WorkBlockEntity.Status.values()[Math.floorMod(handler.get(3), WorkBlockEntity.Status.values().length)];
			boolean blocked = status == WorkBlockEntity.Status.POWER || status == WorkBlockEntity.Status.FULL;
			Gui.arrow(ctx, x + 79, y + 30, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			if (status != WorkBlockEntity.Status.NOTHING) trouble(ctx, "smelting", status, 92, 57);
			energy(ctx, 10, 17, 52, Rf.FURNACE_MAX);
		}
	}

	static final class Handiwork extends ParaScreen<HandiworkScreenHandler> {
		private ModeButton mode, signal;

		Handiwork(HandiworkScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void init() {
			super.init();
			mode = addDrawableChild(new ModeButton(x + 25, y + 17, 66, () -> client.interactionManager.clickButton(handler.syncId, HandiworkScreenHandler.SWITCH_MODE)));
			signal = addDrawableChild(new ModeButton(x + 25, y + 58, 66, () -> client.interactionManager.clickButton(handler.syncId, HandiworkScreenHandler.SWITCH_SIGNAL)));
		}

		@Override
		protected void drawMachine(DrawContext ctx) {
			mode.setMessage(Text.translatable(handler.external() ? "gui.paratech.handiwork.external" : "gui.paratech.handiwork.internal"));
			signal.visible = handler.external();
			signal.setMessage(Text.translatable(handler.onSignal() ? "gui.paratech.handiwork.on_signal" : "gui.paratech.handiwork.repeat"));
			Enum<?>[] all = handler.external() ? HandiworkMachineBlockEntity.Click.values() : WorkBlockEntity.Status.values();
			Enum<?> status = all[Math.floorMod(handler.get(3), all.length)];
			boolean blocked = status.name().equals("POWER") || status.name().equals("FULL");
			Gui.arrow(ctx, x + 70, y + 36, handler.get(1) / (float) Math.max(1, handler.get(2)), Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			if (status != WorkBlockEntity.Status.NOTHING) trouble(ctx, "handiwork", status, 88, 75);
			energy(ctx, 10, 17, 52, Rf.HANDIWORK_MAX);
		}

		/** What it is waiting for when internal. */
		@Override
		protected void drawSlot(DrawContext ctx, Slot slot) {
			super.drawSlot(ctx, slot);
			if (!handler.external() && slot.id == WorkBlockEntity.SLOT_INPUT && !slot.hasStack()) Gui.faded(ctx, new ItemStack(ModItems.GUIDE_TO_HIDE_TANNING), slot.x, slot.y);
		}
	}


	static final class Placing extends ParaScreen<PlacingMachineScreenHandler> {
		Placing(PlacingMachineScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			var status = PlacingMachineBlockEntity.Status.values()[Math.floorMod(handler.get(2), PlacingMachineBlockEntity.Status.values().length)];
			boolean blocked = status == PlacingMachineBlockEntity.Status.POWER || status == PlacingMachineBlockEntity.Status.REFUSED || status == PlacingMachineBlockEntity.Status.BUCKETS;
			Gui.arrow(ctx, x + 114, y + 36, handler.get(1) / (float) Rf.PLACE_TICKS, Gui.WORK, blocked ? Gui.blockedPulse() : Gui.SHADOW);
			if (status != PlacingMachineBlockEntity.Status.NOTHING) trouble(ctx, "placing", status, 88, 75);
			energy(ctx, 10, 17, 52, Rf.PLACER_MAX);
		}
	}

	/** Either bridge: where it is linked to, what that costs, and what keeps it from working. */
	static final class Bridge extends ParaScreen<BridgeScreenHandler> {
		Bridge(BridgeScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }

		@Override
		protected void drawMachine(DrawContext ctx) {
			boolean item = handler.kind == BridgeKind.ITEM;
			int y = item ? 89 : 28;
			if (item) {
				label(ctx, Text.translatable("gui.paratech.bridge.sends"), BridgeScreenHandler.IN_X + 26, 18, true);
				label(ctx, Text.translatable("gui.paratech.bridge.arrived"), BridgeScreenHandler.OUT_X + 26, 18, true);
				energy(ctx, 10, 29, 52, Rf.ITEM_BRIDGE_MAX);
			}
			var status = handler.status();
			if (status == BridgeBlockEntity.Status.UNLINKED) { trouble(ctx, "bridge", status, 88, y); return; }
			BlockPos to = handler.linkedTo();
			int distance = handler.distance(), loss = BridgeKind.loss(distance);
			label(ctx, Text.translatable("gui.paratech.bridge.to", to.getX(), to.getY(), to.getZ()), 88, y, true);
			label(ctx, item ? Text.translatable("gui.paratech.bridge.item_cost", distance, Power.text(BridgeKind.itemCost(distance))) : Text.translatable("gui.paratech.bridge.power_cost", distance, loss / 10 + "." + loss % 10), 88, y + 12, true);
			if (status != BridgeBlockEntity.Status.READY) trouble(ctx, "bridge", status, 88, y + 24);
		}
	}

	static final class Filter extends ParaScreen<FilterScreenHandler> {
		Filter(FilterScreenHandler h, PlayerInventory inv, Text title) { super(h, inv, title); }
		@Override protected boolean powered() { return false; }
		@Override protected void drawMachine(DrawContext ctx) {}
	}

	private Screens() {}
}
