package org.devines.gunner.command;

import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.damage.DamageTypes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import org.devines.gunner.Armor;
import org.devines.gunner.Gunner;
import org.devines.gunner.ModData;
import org.devines.gunner.ModItems;
import org.devines.gunner.Tuning;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The armor's part of {@link Selftest}. Logs what each set leaves of some blows: the table in docs/gunner.md. */
final class ArmorChecks {
	private final ServerWorld world;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	ArmorChecks(ServerWorld world, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.here = here;
		this.check = check;
	}

	static final Armor[] SWAT = {Armor.SWAT_HELMET, Armor.SWAT_VEST, Armor.SWAT_LEGGINGS, Armor.SWAT_BOOTS}, BOMB_SUIT = {Armor.BOMB_SUIT_HELMET, Armor.BOMB_SUIT_JACKET, Armor.BOMB_SUIT_TROUSERS, Armor.BOMB_SUIT_BOOTS};

	private ItemStack[] set(RegistryKey<Enchantment> enchantment, Item... items) {
		ItemStack[] out = new ItemStack[items.length];
		for (int i = 0; i < items.length; i++) out[i] = enchantment == null ? new ItemStack(items[i]) : Rigs.enchanted(world, new ItemStack(items[i]), enchantment, 4);
		return out;
	}

	static Item[] items(Armor... armor) {
		Item[] out = new Item[armor.length];
		for (int i = 0; i < armor.length; i++) out[i] = armor[i].item();
		return out;
	}

	/** What one blow does to somebody in this. */
	private float blow(ItemStack[] worn, RegistryKey<DamageType> type, float amount) {
		HuskEntity husk = Rigs.target(world, here.add(6, 0, 0), Direction.WEST, 1000);
		for (ItemStack s : worn) husk.equipStack(husk.getPreferredEquipmentSlot(s), s.copy());
		for (EquipmentSlot slot : EquipmentSlot.values()) if (slot.isArmorSlot()) husk.setEquipmentDropChance(slot, 0);
		husk.tick(); // takes on what it wears
		husk.damage(world, new DamageSource(world.getRegistryManager().getOrThrow(RegistryKeys.DAMAGE_TYPE).getOrThrow(type)), amount);
		float lost = husk.getMaxHealth() - husk.getHealth();
		husk.discard();
		return lost;
	}

	void run() {
		try { blows(); pieces(); mobs(); }
		finally { for (Entity e : world.getOtherEntities(null, new Box(here).expand(40, 12, 12), e -> !e.isPlayer())) e.discard(); }
	}

	private void blows() {
		Item[] iron = {Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS}, diamond = {Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE, Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS};
		Map<String, ItemStack[]> sets = new LinkedHashMap<>();
		sets.put("nothing", new ItemStack[0]);
		sets.put("vest", set(null, Armor.BULLETPROOF_VEST.item()));
		sets.put("swat", set(null, items(SWAT)));
		sets.put("swat with the vest", set(null, items(Armor.SWAT_HELMET, Armor.BULLETPROOF_VEST, Armor.SWAT_LEGGINGS, Armor.SWAT_BOOTS)));
		sets.put("bomb suit", set(null, items(BOMB_SUIT)));
		sets.put("iron", set(null, iron));
		sets.put("diamond", set(null, diamond));
		sets.put("netherite", set(null, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS));
		sets.put("carbon steel", set(null, org.devines.paratech.ModItems.CARBON_STEEL_ARMOR.toArray(Item[]::new)));
		sets.put("diamond, projectile 4", set(Enchantments.PROJECTILE_PROTECTION, diamond));
		sets.put("diamond, blast 4", set(Enchantments.BLAST_PROTECTION, diamond));
		sets.put("swat, protection 4", set(Enchantments.PROTECTION, items(SWAT)));
		sets.put("swat, projectile 4", set(Enchantments.PROJECTILE_PROTECTION, items(SWAT)));
		sets.put("bomb suit, blast 4", set(Enchantments.BLAST_PROTECTION, items(BOMB_SUIT)));
		Map<String, float[]> got = new LinkedHashMap<>();
		sets.forEach((name, worn) -> {
			float[] f = {blow(worn, ModData.BULLET, 5), blow(worn, ModData.BULLET, 13), blow(worn, ModData.BULLET, 22.5f), blow(worn, ModData.BULLET, 72), blow(worn, ModData.GRENADE, 22), blow(worn, DamageTypes.EXPLOSION, 43), blow(worn, DamageTypes.MOB_ATTACK, 7)};
			got.put(name, f);
			Gunner.LOGGER.info("armor: {} | {}", name, java.util.Arrays.toString(f));
		});
		for (int i = 0; i < 7; i++) {
			float bare = new float[]{5, 13, 22.5f, 72, 22, 43, 7}[i];
			check.accept(Math.abs(got.get("nothing")[i] - bare) < 0.01, "a blow of " + bare + " does that to nobody's armor, got " + got.get("nothing")[i]);
			for (var e : got.entrySet()) check.accept(e.getValue()[i] >= bare * 0.2 * 0.2 - 0.01, e.getKey() + " leaves at least vanilla's least of " + bare + ", got " + e.getValue()[i]);
		}
		for (int i = 0; i < 4; i++) {
			check.accept(got.get("vest")[i] < got.get("iron")[i] * (i == 0 ? 1.3 : 1), "a vest alone does against bullets about what iron does in full, got " + got.get("vest")[i] + " and " + got.get("iron")[i]);
			check.accept(got.get("swat")[i] < got.get("diamond")[i] && got.get("swat with the vest")[i] < got.get("swat")[i], "SWAT Gear is better than plain diamond against bullets, and with the vest better still");
			check.accept(got.get("diamond, projectile 4")[i] < got.get("swat")[i], "and diamond with Projectile Protection IV better than either plain");
			check.accept(got.get("bomb suit")[i] > got.get("swat")[i], "a Bomb Suit is no SWAT Gear against bullets");
		}
		for (int i = 4; i < 6; i++) check.accept(got.get("bomb suit")[i] < got.get("swat")[i] * 0.6 && got.get("swat")[i] < got.get("diamond")[i] * 1.05 && got.get("vest")[i] > got.get("iron")[i], "blasts: the Bomb Suit is far best, SWAT Gear like diamond, the vest little");
		for (int i = 4; i < 6; i++) check.accept(got.get("bomb suit")[i] < got.get("diamond, blast 4")[i], "and a plain Bomb Suit keeps off more of a blast than diamond with Blast Protection IV");
		check.accept(Math.abs(got.get("bomb suit, blast 4")[5] - got.get("bomb suit")[5]) < 0.01, "Blast Protection adds nothing to a whole Bomb Suit, which is at vanilla's most already");
		check.accept(got.get("vest")[6] > 7 * 0.8 && got.get("swat")[6] > got.get("diamond")[6], "against a fist the vest does little, and SWAT Gear less than diamond");
	}

	private void pieces() {
		var enchantments = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		for (Armor a : Armor.values()) {
			ItemStack stack = new ItemStack(a.item());
			for (var key : List.of(Enchantments.PROTECTION, Enchantments.PROJECTILE_PROTECTION, Enchantments.BLAST_PROTECTION, Enchantments.UNBREAKING, Enchantments.MENDING, Enchantments.THORNS, Enchantments.BINDING_CURSE, Enchantments.VANISHING_CURSE))
				check.accept(stack.canBeEnchantedWith(enchantments.getOrThrow(key), EnchantingContext.ACCEPTABLE), a.id + " takes " + key.getValue());
			check.accept(!stack.isIn(ItemTags.TRIMMABLE_ARMOR), a.id + " can't be trimmed");
			check.accept(stack.canRepairWith(new ItemStack(ModItems.BALLISTIC_FABRIC)), a.id + " is mended with ballistic fabric");
		}
		check.accept(new ItemStack(Armor.SWAT_BOOTS.item()).canBeEnchantedWith(enchantments.getOrThrow(Enchantments.FEATHER_FALLING), EnchantingContext.ACCEPTABLE) && new ItemStack(Armor.SWAT_HELMET.item()).canBeEnchantedWith(enchantments.getOrThrow(Enchantments.RESPIRATION), EnchantingContext.ACCEPTABLE), "boots and helmets take what only those do");
	}

	/** Somebody in it: slower, and no longer thrown about; and a mob that finds a piece puts it on. */
	private void mobs() {
		var zombie = Rigs.still(world, EntityType.ZOMBIE, here.add(8, 0, 0), Direction.WEST);
		double speed = zombie.getAttributeValue(EntityAttributes.MOVEMENT_SPEED), slow = 0;
		List<String> refused = new ArrayList<>();
		for (Armor a : BOMB_SUIT) {
			slow += a.piece.slows();
			if (zombie.tryEquip(world, new ItemStack(a.item())).isEmpty()) refused.add(a.id);
		}
		check.accept(refused.isEmpty(), "a zombie puts on what it finds, not " + refused);
		zombie.tick();
		check.accept(Math.abs(zombie.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) - speed * (1 - slow)) < 0.001 && Math.abs(slow - 0.3) < 0.001, "a whole Bomb Suit slows by 30%, got " + zombie.getAttributeValue(EntityAttributes.MOVEMENT_SPEED) + " of " + speed);
		check.accept(zombie.getAttributeValue(EntityAttributes.EXPLOSION_KNOCKBACK_RESISTANCE) >= 4 * Tuning.BOMB_SUIT_STANDS - 0.001, "and no blast moves it");
	}
}
