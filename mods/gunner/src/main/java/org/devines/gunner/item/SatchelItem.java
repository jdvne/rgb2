package org.devines.gunner.item;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.ContainerComponent;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemUsage;
import net.minecraft.item.equipment.EquipmentAssetKeys;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.world.World;
import org.devines.gunner.Gun;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModItems;
import org.devines.gunner.Tuning;
import org.devines.gunner.screen.SatchelScreenHandler;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A bag for ammunition, carried or worn on the chest, that guns are loaded from ({@code shoot/Trigger}). What is in it is vanilla's container component. It holds nothing but {@link #AMMO},
 * so never itself or anything that could hold it.
 */
public class SatchelItem extends Item {
	/** What fits in: what guns fire. */
	public static final TagKey<Item> AMMO = TagKey.of(RegistryKeys.ITEM, Gunner.id("ammo"));

	public SatchelItem(Settings settings) {
		super(settings.maxCount(1).component(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT).component(DataComponentTypes.EQUIPPABLE, EquippableComponent.builder(EquipmentSlot.CHEST)
			.equipSound(SoundEvents.ITEM_ARMOR_EQUIP_LEATHER).model(RegistryKey.of(EquipmentAssetKeys.REGISTRY_KEY, Gunner.id("ammunition_satchel"))) // drawn by client/SatchelRenderer
			.allowedEntities(EntityType.PLAYER, EntityType.ARMOR_STAND).swappable(false).damageOnHurt(false).build()));
	}

	public static boolean is(ItemStack stack) { return stack.getItem() instanceof SatchelItem; }

	// ---- what is inside ----------------------------------------------------------------------------------------------

	private static ContainerComponent inside(ItemStack satchel) { return satchel.getOrDefault(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT); }

	public static int count(ItemStack satchel, Item ammo) {
		int n = 0;
		for (ItemStack s : inside(satchel).iterateNonEmpty()) if (s.isOf(ammo)) n += s.getCount();
		return n;
	}

	/** A new one with this in it. */
	public static ItemStack with(ItemStack... stacks) {
		ItemStack satchel = new ItemStack(ModItems.AMMUNITION_SATCHEL);
		satchel.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(List.of(stacks)));
		return satchel;
	}

	/** Takes up to this many out; how many there were. */
	public static int take(ItemStack satchel, Item ammo, int want) {
		DefaultedList<ItemStack> stacks = DefaultedList.ofSize(Tuning.SATCHEL_SLOTS, ItemStack.EMPTY);
		inside(satchel).copyTo(stacks);
		int got = 0;
		for (ItemStack s : stacks) {
			if (got == want) break;
			if (!s.isOf(ammo)) continue;
			int n = Math.min(want - got, s.getCount());
			s.decrement(n);
			got += n;
		}
		if (got > 0) satchel.set(DataComponentTypes.CONTAINER, ContainerComponent.fromStacks(stacks));
		return got;
	}

	/** A player's satchels in the order guns empty them: the one worn, then as they lie in the inventory. */
	public static List<ItemStack> of(PlayerEntity player) {
		List<ItemStack> out = new ArrayList<>();
		ItemStack worn = player.getEquippedStack(EquipmentSlot.CHEST);
		if (is(worn)) out.add(worn);
		PlayerInventory inventory = player.getInventory();
		for (int i = 0; i < inventory.size(); i++) if (is(inventory.getStack(i)) && inventory.getStack(i) != worn) out.add(inventory.getStack(i));
		return out;
	}

	// ---- opening it --------------------------------------------------------------------------------------------------

	/** In the other hand it is out of the way of aiming. */
	@Override
	public ActionResult use(World world, PlayerEntity player, Hand hand) {
		if (hand == Hand.OFF_HAND && Gun.of(player.getMainHandStack()) != null) return ActionResult.PASS;
		if (player instanceof ServerPlayerEntity p) open(p, hand == Hand.MAIN_HAND ? p.getInventory().selectedSlot : PlayerInventory.OFF_HAND_SLOT);
		return ActionResult.SUCCESS;
	}

	/** Opens the satchel in this slot of the player's inventory, worn or not. A client may ask for any slot, at any time. */
	public static boolean open(ServerPlayerEntity player, int slot) {
		if (!player.isAlive() || player.isSpectator() || slot < 0 || slot >= player.getInventory().size() || !player.currentScreenHandler.getCursorStack().isEmpty()) return false;
		ItemStack satchel = player.getInventory().getStack(slot);
		if (!is(satchel)) return false;
		player.onHandledScreenClosed(); // gives back what lies in the crafting grid, if it was the inventory that was open
		return player.openHandledScreen(new SatchelScreenHandler.Factory(satchel, slot)).isPresent();
	}

	// ---- the item ----------------------------------------------------------------------------------------------------

	@Override public void onItemEntityDestroyed(ItemEntity entity) {
		ContainerComponent inside = entity.getStack().set(DataComponentTypes.CONTAINER, ContainerComponent.DEFAULT);
		if (inside != null) ItemUsage.spawnItemContents(entity, inside.iterateNonEmptyCopy());
	}

	/** Giving out rounds changes the stack, which must not look like taking another in hand. */
	@Override public boolean allowComponentsUpdateAnimation(PlayerEntity player, Hand hand, ItemStack old, ItemStack now) { return false; }

	@Override
	public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
		Map<Item, Integer> kinds = new LinkedHashMap<>();
		for (ItemStack s : inside(stack).iterateNonEmpty()) kinds.merge(s.getItem(), s.getCount(), Integer::sum);
		kinds.forEach((item, n) -> tooltip.add(Text.translatable("container.shulkerBox.itemCount", item.getName(), n).formatted(Formatting.GRAY)));
	}
}
