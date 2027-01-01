package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.EquippableComponent;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.equipment.EquipmentType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.Armor;
import org.devines.paratech.ModItems;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.mob.ModMobs;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The mod's armor: a rig that shows it, and the part of {@link Selftest} for it. */
final class ArmorChecks {
	private static final List<Item> IRON = List.of(Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS);
	private static final List<Item> DIAMOND = List.of(Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS);

	/** Stands in each set, between iron and diamond to compare, and a set of each to try on. */
	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 6, -4, 4, 4);
		for (ArmorStandEntity old : rig.world.getEntitiesByClass(ArmorStandEntity.class, new Box(rig.at(4, 0, 0)).expand(0.5, 1, 4), e -> true)) old.discard();   // from the last time
		List<List<Item>> shown = List.of(IRON, ModItems.CARBON_STEEL_ARMOR, DIAMOND, ModItems.SCRANTONUM_ARMOR);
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
		ModItems.SCRANTONUM_ARMOR.forEach(i -> given.add(new ItemStack(i)));
		for (Item egg : new Item[]{Items.WARDEN_SPAWN_EGG, Items.WITCH_SPAWN_EGG, Items.EVOKER_SPAWN_EGG, ModMobs.TYPE_BLUE_BEING_SPAWN_EGG}) given.add(new ItemStack(egg));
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

		set(world, ModItems.SCRANTONUM_ARMOR, ModItems.SCRANTONUM_INGOT, check);
		for (int i = 0; i < 4; i++) {
			Item piece = ModItems.SCRANTONUM_ARMOR.get(i);
			EquipmentSlot slot = Armor.PIECES.get(i).getEquipmentSlot();
			check.accept(durability(piece) == 2 * durability(DIAMOND.get(i)), piece + " lasts twice as long as diamond, " + durability(piece));
			check.accept(points(piece, slot, true) == points(DIAMOND.get(i), slot, true) && points(piece, slot, false) == points(DIAMOND.get(i), slot, false), piece + " protects as diamond does");
		}
		ward(world, new MemeticSelftest.Patient(world), check);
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

	/** What magic does to a player with none, some and all of it on, to one in diamond, and with Protection IV besides. */
	private static void ward(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		var health = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
		boolean invulnerable = player.getAbilities().invulnerable;
		player.getAbilities().invulnerable = false;
		health.setBaseValue(1_000);
		try {
			var witch = EntityType.WITCH.create(world, SpawnReason.COMMAND);
			var fangs = EntityType.EVOKER_FANGS.create(world, SpawnReason.COMMAND);
			var being = ModMobs.TYPE_BLUE_BEING.create(world, SpawnReason.COMMAND);
			Map<String, DamageSource> magic = new LinkedHashMap<>();
			magic.put("a potion drunk", world.getDamageSources().magic());
			magic.put("a witch's potion", world.getDamageSources().indirectMagic(witch, witch));
			magic.put("evoker fangs", world.getDamageSources().indirectMagic(fangs, EntityType.EVOKER.create(world, SpawnReason.COMMAND)));
			var warden = EntityType.WARDEN.create(world, SpawnReason.COMMAND);
			magic.put("a warden's sonic boom", world.getDamageSources().sonicBoom(warden));
			magic.put("a Type Blue Being", ours(world, "sapped", being));
			magic.put("a thaumic blast", ours(world, "thaumic_blast", null));
			magic.put("glitched residue", ours(world, "glitched", null));
			List<Item> ours = ModItems.SCRANTONUM_ARMOR;
			magic.forEach((what, source) -> {
				float bare = hurt(world, player, source, 100, List.of(), 0), inDiamond = hurt(world, player, source, 100, DIAMOND, 0), set = hurt(world, player, source, 100, ours, 0);
				check.accept(bare > 0 && inDiamond == bare, what + " passes diamond armor: " + bare + ", " + inDiamond);
				check.accept(near(set, bare / 2), "a Scrantonum set halves what " + what + " does, " + bare + " to " + set);
				for (Item piece : ours) check.accept(near(hurt(world, player, source, 100, List.of(piece), 0), bare * 7 / 8), piece + " alone keeps off an eighth of " + what);
				float before = hurt(world, player, source, 100, DIAMOND, 4), both = hurt(world, player, source, 100, ours, 4);
				check.accept(near(both, before / 2) && (source.isIn(DamageTypeTags.BYPASSES_ENCHANTMENTS) || source.isIn(DamageTypeTags.BYPASSES_EFFECTS) ? before == bare : near(before, bare * 9 / 25)), "Protection IV works as in diamond, and the set halves the rest of " + what + ": " + before + ", " + both);
			});
			for (DamageSource source : new DamageSource[]{world.getDamageSources().mobAttack(witch), world.getDamageSources().onFire(), world.getDamageSources().mobAttack(warden), world.getDamageSources().fall()})
				check.accept(hurt(world, player, source, 100, ours, 0) == hurt(world, player, source, 100, DIAMOND, 0), "against " + source.getName() + " it is as good as diamond");

			float blast = hurt(world, player, ours(world, "thaumic_blast", null), Tuning.BLAST_DAMAGE, ours, 4);
			check.accept(blast == 100, "a Thaumaturgy Experiment 2 still does 50 hearts through a set with Protection IV, got " + blast + " half hearts");
			var husk = EntityType.HUSK.create(world, SpawnReason.COMMAND); // with a player's health; it can die without leaving anything
			wear(world, husk, ours, 4);
			check.accept(husk.getHealth() == 20 && husk.damage(world, ours(world, "thaumic_blast", null), Tuning.BLAST_DAMAGE) && husk.isDead(), "which kills whoever has 20 health, left " + husk.getHealth());
		} finally {
			player.getInventory().clear();
			health.setBaseValue(20);
			player.setHealth(20);
			player.timeUntilRegen = 0;
			player.getAbilities().invulnerable = invulnerable;
		}
	}

	private static boolean near(float a, float b) { return Math.abs(a - b) < 0.01f; }
	private static DamageSource ours(ServerWorld world, String type, Entity by) { return world.getDamageSources().create(RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id(type)), by); }

	private static void wear(ServerWorld world, LivingEntity who, List<Item> armor, int protection) {
		var enchantment = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(Enchantments.PROTECTION);
		for (EquipmentType type : Armor.PIECES) who.equipStack(type.getEquipmentSlot(), ItemStack.EMPTY);
		for (Item item : armor) {
			ItemStack stack = new ItemStack(item);
			if (protection > 0) stack.addEnchantment(enchantment, protection);
			who.equipStack(stack.get(DataComponentTypes.EQUIPPABLE).slot(), stack);
		}
	}

	/** How much health it costs. */
	private static float hurt(ServerWorld world, LivingEntity who, DamageSource source, float amount, List<Item> armor, int protection) {
		wear(world, who, armor, protection);
		who.setHealth(who.getMaxHealth());
		who.timeUntilRegen = 0;
		who.damage(world, source, amount);
		return who.getMaxHealth() - who.getHealth();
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
