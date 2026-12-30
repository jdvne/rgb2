package org.devines.paratech.command;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.Armor;
import org.devines.paratech.ModItems;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** The mod's armor: a rig that shows it, and the part of {@link Selftest} for it. */
final class ArmorChecks {
	private static final List<Item> IRON = List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
	private static final List<Item> DIAMOND = List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);

	/** Stands in each set, between iron and diamond to compare, and a set of each to try on. */
	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 6, -4, 4, 4);
		List<List<Item>> shown = List.of(IRON, ModItems.CARBON_STEEL_ARMOR, DIAMOND);
		for (int i = 0; i < shown.size(); i++) {
			ArmorStandEntity stand = EntityType.ARMOR_STAND.create(rig.world, SpawnReason.COMMAND);
			Vec3d at = Vec3d.ofBottomCenter(rig.at(4, 2 * i - shown.size() + 1, 0));
			float back = rig.forward.getOpposite().getPositiveHorizontalDegrees();
			stand.refreshPositionAndAngles(at.x, at.y, at.z, back, 0);
			for (EquipmentType type : Armor.PIECES) stand.equipStack(type.getEquipmentSlot(), new ItemStack(Armor.piece(shown.get(i), type)));
			rig.world.spawnEntity(stand);
		}
		List<ItemStack> given = new ArrayList<>();
		ModItems.CARBON_STEEL_ARMOR.forEach(i -> given.add(new ItemStack(i)));
		return given;
	}

	static void run(ServerWorld world, BiConsumer<Boolean, String> check) {
		set(world, ModItems.CARBON_STEEL_ARMOR, ModItems.CARBON_STEEL_INGOT, check);
		for (int i = 0; i < 4; i++) {
			EquipmentSlot slot = Armor.PIECES.get(i).getEquipmentSlot();
			Item steel = ModItems.CARBON_STEEL_ARMOR.get(i);
			int iron = durability(IRON.get(i)), wear = durability(steel), diamond = durability(DIAMOND.get(i));
			check.accept(iron < wear && wear < diamond, steel + " lasts longer than iron and not as long as diamond: " + iron + ", " + wear + ", " + diamond);
			double a = points(IRON.get(i), slot, true), b = points(steel, slot, true), c = points(DIAMOND.get(i), slot, true);
			check.accept(a <= b && b <= c, steel + " protects no less than iron and no more than diamond: " + a + ", " + b + ", " + c);
		}
		check.accept(total(ModItems.CARBON_STEEL_ARMOR, true) == 17 && total(ModItems.CARBON_STEEL_ARMOR, false) == 4, "a carbon steel set has 17 armor (iron 15, diamond 20) and 4 toughness (0 and 8)");
	}

	/** What goes for any set: how it is made and worn, that it can be enchanted, trimmed and mended, and that it has its pictures. */
	private static void set(ServerWorld world, List<Item> set, Item ingot, BiConsumer<Boolean, String> check) {
		String[] shapes = {"iiii.i...", "i.iiiiiii", "iiii.ii.i", "i.ii.i..."};
		var tags = List.of(ItemTags.HEAD_ARMOR, ItemTags.CHEST_ARMOR, ItemTags.LEG_ARMOR, ItemTags.FOOT_ARMOR);
		var protection = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
		for (int i = 0; i < 4; i++) {
			Item item = set.get(i);
			ItemStack stack = new ItemStack(item);
			check.accept(Selftest.craft(world, shapes[i], 'i', ingot).isOf(item), item + " is crafted in vanilla's shape");
			EquippableComponent worn = stack.get(DataComponentTypes.EQUIPPABLE);
			check.accept(worn != null && worn.slot() == Armor.PIECES.get(i).getEquipmentSlot() && worn.assetId().isPresent(), item + " is worn");
			check.accept(stack.isIn(tags.get(i)) && stack.isIn(ItemTags.TRIMMABLE_ARMOR) && protection.value().isAcceptableItem(stack), item + " can be trimmed and enchanted");
			check.accept(stack.canRepairWith(new ItemStack(ingot)) && !stack.canRepairWith(new ItemStack(Items.IRON_INGOT)), item + " is mended with " + ingot + " only");
			Identifier look = worn.assetId().get().getValue();
			for (String file : new String[]{"equipment/" + look.getPath() + ".json", "textures/entity/equipment/humanoid/" + look.getPath() + ".png", "textures/entity/equipment/humanoid_leggings/" + look.getPath() + ".png",
				"textures/item/" + net.minecraft.registry.Registries.ITEM.getId(item).getPath() + ".png"})
				check.accept(ArmorChecks.class.getResource("/assets/" + look.getNamespace() + "/" + file) != null, item + " has " + file);
		}
	}

	private static int durability(Item item) { return new ItemStack(item).getMaxDamage(); }

	/** A piece's armor points, or its toughness. */
	private static double points(Item item, EquipmentSlot slot, boolean armor) {
		return new ItemStack(item).get(DataComponentTypes.ATTRIBUTE_MODIFIERS).modifiers().stream().filter(m -> m.slot().matches(slot) && m.attribute().equals(armor ? EntityAttributes.ARMOR : EntityAttributes.ARMOR_TOUGHNESS))
			.mapToDouble(m -> m.modifier().value()).sum();
	}

	private static double total(List<Item> set, boolean armor) {
		double sum = 0;
		for (EquipmentType type : Armor.PIECES) sum += points(Armor.piece(set, type), type.getEquipmentSlot(), armor);
		return sum;
	}

	private ArmorChecks() {}
}
