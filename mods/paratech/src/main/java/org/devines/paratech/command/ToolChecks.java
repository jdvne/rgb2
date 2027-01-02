package org.devines.paratech.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import org.devines.paratech.ModBlocks;
import org.devines.paratech.ModItems;
import org.devines.paratech.Tools;
import org.devines.paratech.data.AnomalyData;
import org.devines.paratech.mob.ModMobs;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** The Scrantonum tools: a rig to try them on, and the part of {@link Selftest} for them. */
final class ToolChecks {
	/** In the order of {@link ModItems#SCRANTONUM_TOOLS}. */
	private static final List<Item> DIAMOND = List.of(Items.DIAMOND_SWORD, Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE);

	/** An anomalous block for every tool, and behind each an ordinary one, with two blocks of Scrantonum, ordinary too, at the end; and two that hold still and have 100 health each, one of them anomalous. */
	static List<ItemStack> rig(Rig rig) {
		rig.clear(1, 7, -5, 5, 4);
		for (MobEntity old : rig.world.getEntitiesByClass(MobEntity.class, new Box(rig.at(4, 0, 0)).expand(5, 2, 5), MobEntity::isAiDisabled)) old.discard();   // from the last time
		Block[] odd = {Blocks.CRYING_OBSIDIAN, ModBlocks.GATEWAY_EXPERIMENT, Blocks.SOUL_SAND, Blocks.SCULK_CATALYST}, plain = {Blocks.OBSIDIAN, Blocks.OAK_LOG, Blocks.DIRT, Blocks.HAY_BLOCK};
		for (int i = 0; i < odd.length; i++) for (int u = 0; u < 2; u++) { rig.set(4, i - 1, u, odd[i]); rig.set(6, i - 1, u, plain[i]); }
		rig.set(6, 3, 0, ModBlocks.DRONE_COMPONENT);
		rig.set(6, 3, 1, ModBlocks.SCRANTONUM_BLOCK);
		still(rig, ModMobs.TYPE_BLUE_BEING, -4);
		still(rig, EntityType.IRON_GOLEM, 4);
		List<ItemStack> given = new ArrayList<>();
		ModItems.SCRANTONUM_TOOLS.forEach(i -> given.add(new ItemStack(i)));
		DIAMOND.forEach(i -> given.add(new ItemStack(i)));
		return given;
	}

	private static void still(Rig rig, EntityType<? extends MobEntity> type, int right) {
		MobEntity mob = type.create(rig.world, SpawnReason.COMMAND);
		Vec3d at = Vec3d.ofBottomCenter(rig.at(4, right, 0));
		mob.refreshPositionAndAngles(at.x, at.y, at.z, rig.forward.getOpposite().getPositiveHorizontalDegrees(), 0);
		mob.setBodyYaw(mob.getYaw());
		mob.setHeadYaw(mob.getYaw());
		mob.setAiDisabled(true);
		mob.setPersistent();
		rig.world.spawnEntity(mob);
	}

	static void run(Rig rig, BiConsumer<Boolean, String> check) {
		ServerWorld world = rig.world;
		FakePlayer player = new MemeticSelftest.Patient(world);
		made(world, check);
		mining(player, check);
		striking(world, player, check);
	}

	private static void made(ServerWorld world, BiConsumer<Boolean, String> check) {
		String[] shapes = {".i..i..s.", "iii.s..s.", "ii.is..s.", ".i..s..s.", "ii..s..s."};
		var tags = List.of(ItemTags.SWORDS, ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES);
		var enchantments = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
		for (int i = 0; i < 5; i++) {
			Item item = ModItems.SCRANTONUM_TOOLS.get(i);
			ItemStack stack = new ItemStack(item), diamond = new ItemStack(DIAMOND.get(i));
			check.accept(Selftest.craft(world, shapes[i], 'i', ModItems.SCRANTONUM_INGOT, 's', ModItems.CARBON_STEEL_INGOT).isOf(item), item + " is crafted in vanilla's shape");
			check.accept(item.getClass() == DIAMOND.get(i).getClass() && stack.isIn(tags.get(i)), item + " is the same kind of tool as " + diamond);
			check.accept(stack.getMaxDamage() == 2 * diamond.getMaxDamage(), item + " lasts twice as long as diamond, " + stack.getMaxDamage());
			check.accept(stack.get(DataComponentTypes.ATTRIBUTE_MODIFIERS).equals(diamond.get(DataComponentTypes.ATTRIBUTE_MODIFIERS)), item + " hits as hard and as fast as diamond");
			check.accept(stack.get(DataComponentTypes.TOOL).equals(diamond.get(DataComponentTypes.TOOL)), item + " mines what diamond does, as fast");
			check.accept(stack.canRepairWith(new ItemStack(ModItems.SCRANTONUM_INGOT)) && !stack.canRepairWith(new ItemStack(Items.DIAMOND)), item + " is mended with Scrantonum Ingots only");
			check.accept(enchantments.getOrThrow(Enchantments.UNBREAKING).value().isAcceptableItem(stack) && enchantments.getOrThrow(i == 0 ? Enchantments.SHARPNESS : Enchantments.EFFICIENCY).value().isAcceptableItem(stack), item + " can be enchanted");
		}
	}

	private static float speed(FakePlayer player, Item tool, BlockState state) {
		player.equipStack(EquipmentSlot.MAINHAND, new ItemStack(tool));
		return player.getBlockBreakingSpeed(state);
	}

	private static void mining(FakePlayer player, BiConsumer<Boolean, String> check) {
		var efficiency = player.getAttributeInstance(EntityAttributes.MINING_EFFICIENCY);
		Block[] odd = {Blocks.CRYING_OBSIDIAN, Blocks.CREAKING_HEART, Blocks.SOUL_SAND, Blocks.SCULK}, plain = {Blocks.STONE, Blocks.OAK_LOG, Blocks.DIRT, Blocks.HAY_BLOCK};
		for (double level : new double[]{0, 26}) {
			efficiency.setBaseValue(level);
			for (int i = 1; i < 5; i++) for (int j = 0; j < 4; j++) {
				Item ours = ModItems.SCRANTONUM_TOOLS.get(i), diamond = DIAMOND.get(i);
				float a = speed(player, ours, odd[j].getDefaultState()), b = speed(player, diamond, odd[j].getDefaultState());
				check.accept(a == 2 * b, ours + " mines " + odd[j] + " twice as fast as diamond, " + a + " and " + b);
				check.accept(speed(player, ours, plain[j].getDefaultState()) == speed(player, diamond, plain[j].getDefaultState()), ours + " mines " + plain[j] + " as diamond does");
			}
			check.accept(speed(player, ModItems.SCRANTONUM_TOOLS.getFirst(), Blocks.SCULK.getDefaultState()) == speed(player, Items.DIAMOND_SWORD, Blocks.SCULK.getDefaultState()), "a sword is no mining tool");
		}
		efficiency.setBaseValue(0);
		player.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);

		for (Block b : ModBlocks.OPENWORK) check.accept(b.getDefaultState().isIn(Tools.ANOMALOUS_BLOCKS), b + " is special enough to be seen into, so it belongs in #paratech:anomalous");
		for (Block b : Registries.BLOCK) {
			BlockState state = b.getDefaultState();
			if (state.getFluidState().isEmpty() && AnomalyData.of(state) != null) check.accept(state.isIn(Tools.ANOMALOUS_BLOCKS), b + " holds data, so it belongs in #paratech:anomalous");
		}
		for (Block b : Rigs.SCRANTONUM) {
			check.accept(!b.getDefaultState().isIn(Tools.ANOMALOUS_BLOCKS), b + " is only metal, not anomalous");
			float a = speed(player, ModItems.SCRANTONUM_TOOLS.get(1), b.getDefaultState()), d = speed(player, Items.DIAMOND_PICKAXE, b.getDefaultState());
			check.accept(a == d, "a Scrantonum Pickaxe mines " + b + " as diamond does, " + a + " and " + d);
		}
		player.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
		for (var tool : List.of(BlockTags.PICKAXE_MINEABLE, BlockTags.AXE_MINEABLE, BlockTags.SHOVEL_MINEABLE, BlockTags.HOE_MINEABLE))
			check.accept(Registries.BLOCK.stream().anyMatch(b -> b.getDefaultState().isIn(tool) && b.getDefaultState().isIn(Tools.ANOMALOUS_BLOCKS)), "there is something anomalous for " + tool.id());
	}

	private static void striking(ServerWorld world, FakePlayer player, BiConsumer<Boolean, String> check) {
		Item ours = ModItems.SCRANTONUM_TOOLS.getFirst();
		var thorns = world.getDamageSources().thorns(player);
		for (EntityType<?> type : new EntityType<?>[]{ModMobs.TYPE_BLUE_BEING, ModMobs.FASTFOOT, EntityType.WITCH, EntityType.EVOKER, EntityType.VEX, EntityType.WARDEN, EntityType.ZOMBIE, EntityType.COW}) {
			boolean odd = type != EntityType.ZOMBIE && type != EntityType.COW;
			float blow = struck(world, player, type, ours, world.getDamageSources().playerAttack(player)), diamond = struck(world, player, type, Items.DIAMOND_SWORD, world.getDamageSources().playerAttack(player));
			check.accept(diamond > 0 && Math.abs(blow - diamond * (odd ? 1.5f : 1)) < 0.01f, "a Scrantonum Sword does " + (odd ? "half again" : "no more than") + " what diamond does to " + type + ", " + blow + " and " + diamond);
			check.accept(struck(world, player, type, ModItems.SCRANTONUM_TOOLS.get(2), world.getDamageSources().playerAttack(player)) == diamond, "the axe is only an axe to " + type);
			check.accept(struck(world, player, type, ours, thorns) == struck(world, player, type, Items.DIAMOND_SWORD, thorns), "and Thorns gains nothing from a sword held, against " + type);
		}
		// a mob that holds it
		var husk = EntityType.HUSK.create(world, SpawnReason.COMMAND);
		check.accept(struck(world, husk, EntityType.VEX, ours, world.getDamageSources().mobAttack(husk)) == 15, "whoever swings it");
		player.equipStack(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
	}

	/** What a blow of 10 costs a creature with plenty of health and no armor. */
	private static float struck(ServerWorld world, LivingEntity by, EntityType<?> type, Item weapon, DamageSource source) {
		by.equipStack(EquipmentSlot.MAINHAND, new ItemStack(weapon));
		Entity made = type.create(world, SpawnReason.COMMAND);
		LivingEntity target = (LivingEntity) made;
		target.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(500);
		target.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(0);
		target.setHealth(500);
		target.damage(world, source, 10);
		return 500 - target.getHealth();
	}

	private ToolChecks() {}
}
