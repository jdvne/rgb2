package org.devines.syn_rei_rubies;

import io.netty.buffer.Unpooled;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.InputIngredient;
import me.shedaniel.rei.api.common.entry.type.VanillaEntryTypes;
import me.shedaniel.rei.api.common.registry.display.ServerDisplayRegistry;
import me.shedaniel.rei.api.common.transfer.info.stack.SlotAccessor;
import me.shedaniel.rei.impl.common.transfer.NewInputSlotCrafter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.recipe.RecipeEntry;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import org.devines.packcore.PackCore;
import org.devines.rubies.ModBlocks;
import org.devines.rubies.Spu;
import org.devines.rubies.command.RubiesCommand;
import org.devines.rubies.machine.BurrMillBlockEntity;
import org.devines.rubies.machine.MachiningTableBlockEntity;
import org.devines.rubies.recipe.GrindingRecipe;
import org.devines.rubies.recipe.MachiningInput;
import org.devines.rubies.recipe.MachiningRecipe;
import org.devines.rubies.screen.BurrMillScreenHandler;
import org.devines.rubies.screen.MachiningTableScreenHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;

/** Only here for the self test: the pages themselves come from REI's own entrypoints. */
public class SynReiRubies implements ModInitializer {
	@Override
	public void onInitialize() {
		if (PackCore.isEnabled(ReiCommonPlugin.MOD_ID)) RubiesCommand.EXTRA_CHECKS.add(SynReiRubies::selftest);
	}

	/** Looks at the displays REI made on this server and sends to its players, not at ones made for the test. */
	private static void selftest(ServerWorld world, BiConsumer<Boolean, String> check) {
		int grinding = 0, machining = 0;
		BlockPos pos = world.getSpawnPos();
		FakePlayer player = FakePlayer.get(world);
		player.getInventory().clear();
		for (RecipeEntry<?> entry : world.getRecipeManager().values()) {
			String id = entry.id().getValue().toString();
			if (entry.value() instanceof GrindingRecipe recipe) {
				grinding++;
				if (!(page(GrindingDisplay.ID, entry) instanceof GrindingDisplay page)) { check.accept(false, "REI has a burr mill page for " + id); continue; }
				List<ItemStack> in = first(page.getInputEntries());
				check.accept(page.ticks == recipe.grindTime() && in.size() == 1 && recipe.matches(new SingleStackRecipeInput(in.getFirst()), world)
					&& shows(page, recipe.result()), "the page of " + id + " shows its recipe");
				for (Display sent : sent(page, world)) check.accept(sent instanceof GrindingDisplay d && same(page, d) && d.ticks == page.ticks, "the page of " + id + " reaches players whole");

				var mill = new BurrMillBlockEntity(pos, ModBlocks.BURR_MILL.getDefaultState());
				mill.setWorld(world);
				fill(player, new BurrMillScreenHandler(0, player.getInventory(), mill, mill.gui), page, 1);
				check.accept(ItemStack.areEqual(mill.getStack(BurrMillBlockEntity.SLOT_INPUT), in.getFirst()) && player.getInventory().isEmpty(), "REI's + puts the input of " + id + " in the mill");
				player.getInventory().clear();
			} else if (entry.value() instanceof MachiningRecipe recipe) {
				machining++;
				if (!(page(MachiningDisplay.ID, entry) instanceof MachiningDisplay page)) { check.accept(false, "REI has a machining table page for " + id); continue; }
				List<ItemStack> in = first(page.getInputEntries());
				check.accept(in.size() == MachiningTableBlockEntity.GRID && recipe.matches(new MachiningInput(in), world) && shows(page, recipe.result()), "the page of " + id + " shows its recipe");
				for (Display sent : sent(page, world)) check.accept(sent instanceof MachiningDisplay d && same(page, d) && d.anywhere == page.anywhere && d.mirrored == page.mirrored,
					"the page of " + id + " reaches players whole");

				var table = new MachiningTableBlockEntity(pos, ModBlocks.MACHINING_TABLE.getDefaultState());
				table.setWorld(world);
				table.setEnergy(Spu.TABLE_MAX);
				var handler = new MachiningTableScreenHandler(0, player.getInventory(), table, table.gui);
				fill(player, handler, page, MachiningTableBlockEntity.GRID);
				check.accept(player.getInventory().isEmpty() && ItemStack.areEqual(handler.getSlot(MachiningTableBlockEntity.GRID).getStack(), recipe.result()), "REI's + lays out " + id + " on the table");
				handler.onClosed(player);
				player.getInventory().clear();
			}
		}
		check.accept(grinding > 0 && pages(GrindingDisplay.ID).size() == grinding, "REI has one page per burr mill recipe: " + pages(GrindingDisplay.ID).size() + " for " + grinding);
		check.accept(machining > 0 && pages(MachiningDisplay.ID).size() == machining, "REI has one page per machining table recipe: " + pages(MachiningDisplay.ID).size() + " for " + machining);
		for (Display d : pages(MachiningDisplay.ID)) {
			var page = (MachiningDisplay) d;
			String path = page.getDisplayLocation().orElseThrow().getPath();
			if (path.equals("burr")) check.accept(!page.anywhere && page.mirrored, "the burr's page says it works mirrored");
			if (path.equals("lithium_plate")) check.accept(page.anywhere && !page.mirrored, "the lithium plate's page says it works anywhere");
		}
	}

	private static List<? extends Display> pages(CategoryIdentifier<?> category) {
		return ServerDisplayRegistry.getInstance().getAll().getOrDefault(category, List.of());
	}

	private static Display page(CategoryIdentifier<?> category, RecipeEntry<?> recipe) {
		return pages(category).stream().filter(d -> d.getDisplayLocation().filter(recipe.id().getValue()::equals).isPresent()).findFirst().orElse(null);
	}

	private static List<ItemStack> first(List<EntryIngredient> entries) {
		return entries.stream().map(e -> e.isEmpty() ? ItemStack.EMPTY : e.getFirst().<ItemStack>castValue()).toList();
	}

	private static boolean shows(Display page, ItemStack result) {
		return page.getOutputEntries().size() == 1 && ItemStack.areEqual(first(page.getOutputEntries()).getFirst(), result);
	}

	/** The display after a trip through REI's network codec, and through its saved form. */
	private static List<Display> sent(Display page, ServerWorld world) {
		var buf = new RegistryByteBuf(Unpooled.buffer(), world.getRegistryManager());
		try {
			Display.streamCodec().encode(buf, page);
			Display received = Display.streamCodec().decode(buf);
			var ops = world.getRegistryManager().getOps(NbtOps.INSTANCE);
			return List.of(received, Display.codec().parse(ops, Display.codec().encodeStart(ops, page).getOrThrow()).getOrThrow());
		} finally {
			buf.release();
		}
	}

	private static boolean same(Display a, Display b) {
		return a.getDisplayLocation().equals(b.getDisplayLocation()) && same(a.getInputEntries(), b.getInputEntries()) && same(a.getOutputEntries(), b.getOutputEntries());
	}

	private static boolean same(List<EntryIngredient> a, List<EntryIngredient> b) {
		return a.size() == b.size() && IntStream.range(0, a.size()).allMatch(i -> a.get(i).size() == b.get(i).size()
			&& IntStream.range(0, a.get(i).size()).allMatch(j -> ItemStack.areEqual(a.get(i).get(j).castValue(), b.get(i).get(j).castValue())));
	}

	/** What REI's server side does when a player who has just the ingredients clicks the +. */
	private static void fill(FakePlayer player, ScreenHandler handler, Display page, int inputSlots) {
		for (ItemStack s : first(page.getInputEntries())) if (!s.isEmpty()) player.getInventory().insertStack(s.copy());
		List<InputIngredient<ItemStack>> inputs = new ArrayList<>();
		for (var in : page.getInputIngredients(handler, player)) inputs.add(InputIngredient.withType(in, VanillaEntryTypes.ITEM));
		new NewInputSlotCrafter<>(handler, IntStream.range(0, inputSlots).mapToObj(i -> SlotAccessor.fromSlot(handler.getSlot(i))).toList(),
			IntStream.range(0, player.getInventory().main.size()).mapToObj(i -> SlotAccessor.fromPlayerInventory(player, i)).toList(), inputs).fillInputSlots(player, false);
	}
}
