package org.devines.paratech.screen;

import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.screen.PropertyDelegate;
import org.devines.paratech.ModScreens;
import org.devines.paratech.machine.ConverterBlockEntity;
import org.devines.paratech.recipe.ConversionRecipe;

/** The Hyper-Compression and Material Encoding Machines. Numbers: 0 energy, 1 progress, 2 of how many ticks, 3 the {@link ConverterBlockEntity.Status}, 4 how many of the input one takes. */
public class ConverterScreenHandler extends ParaScreenHandler {
	public final ConversionRecipe.Kind kind;

	public ConverterScreenHandler(int syncId, PlayerInventory player, ConversionRecipe.Kind kind) { this(syncId, player, kind, new SimpleInventory(ConverterBlockEntity.SLOTS), numbers(5)); }

	public ConverterScreenHandler(int syncId, PlayerInventory player, ConversionRecipe.Kind kind, Inventory machine, PropertyDelegate data) {
		super(kind == ConversionRecipe.Kind.COMPRESSION ? ModScreens.HYPER_COMPRESSION_MACHINE : ModScreens.MATERIAL_ENCODING_MACHINE, syncId, player, machine, data, 176, 166);
		this.kind = kind;
		machineSlot(ConverterBlockEntity.SLOT_INPUT, 48, 30);
		outputSlot(ConverterBlockEntity.SLOT_OUTPUT, 120, 30);
		playerSlots(player);
	}
}
