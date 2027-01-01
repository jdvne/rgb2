package org.devines.gunner.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import org.devines.gunner.Ammo;
import org.devines.gunner.Gun;
import org.devines.gunner.Enchants;
import org.devines.gunner.ModItems;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.shoot.Shooting;

import java.util.List;

/** Shooting ranges for playtests: each is built ahead of the player, who gets what it takes. Targets are husks that stand still, have no armor and a lot of health. */
final class Rigs {
	static final List<String> NAMES = List.of("range", "sniper", "shotgun", "akimbo", "silencer", "enchants", "recoil", "grenades", "makers", "models", "doglins",
		"armed_zombie", "armed_husk", "armed_zombie_villager", "armed_drowned", "armed_zombified_piglin", "armed_piglin", "armed_skeleton", "armed_stray", "armed_bogged", "armed_wither_skeleton");
	static final float HEALTH = 200;

	private final ServerWorld world;
	private final ServerPlayerEntity player;
	private final BlockPos origin;
	private final Direction ahead;

	private Rigs(ServerPlayerEntity player) {
		this.player = player;
		this.world = player.getServerWorld();
		this.origin = player.getBlockPos();
		this.ahead = player.getHorizontalFacing();
	}

	static void build(ServerPlayerEntity player, String name) { new Rigs(player).build(name); }

	private void build(String name) {
		switch (name) {
			case "range" -> { // a target at each distance, side by side so that none hides another
				lane(66, 5);
				int[] far = {5, 10, 20, 40, 60};
				for (int i = 0; i < far.length; i++) target(far[i], i * 2 - 4);
				for (Gun g : Gun.values()) give(GunItem.loaded(g));
				ammo();
			}
			case "sniper" -> { // three with only their heads over a wall
				lane(66, 5);
				target(30, -3); target(60, -1);
				for (int far : new int[]{20, 40, 60}) {
					target(far, 3);
					set(far - 1, 3, 0, Blocks.STONE_BRICKS);
					set(far - 1, 3, 1, Blocks.STONE_BRICK_SLAB);
				}
				give(GunItem.loaded(Gun.SNIPER_RIFLE), new ItemStack(Ammo.HEAVY.item(), 64));
			}
			case "shotgun" -> {
				lane(20, 5);
				for (int i = -1; i <= 1; i++) { target(4, i); target(14, i); }
				for (Gun g : new Gun[]{Gun.SHOTGUN, Gun.CLIP_SHOTGUN, Gun.JUDGE_SHOTGUN}) give(GunItem.loaded(g));
				give(new ItemStack(Ammo.SHELL.item(), 64));
			}
			case "akimbo" -> {
				lane(20, 5);
				for (int i = -4; i <= 4; i += 2) target(10, i);
				player.setStackInHand(Hand.MAIN_HAND, GunItem.loaded(Gun.PISTOL));
				player.setStackInHand(Hand.OFF_HAND, GunItem.loaded(Gun.PISTOL));
				for (Gun g : new Gun[]{Gun.REVOLVER, Gun.REVOLVER, Gun.JUDGE_SHOTGUN, Gun.JUDGE_SHOTGUN}) give(GunItem.loaded(g));
				ammo();
			}
			case "silencer" -> {
				lane(20, 3);
				target(12, 0);
				set(2, 2, 0, Blocks.CRAFTING_TABLE);
				give(GunItem.loaded(Gun.PISTOL), GunItem.loaded(Gun.ASSAULT_RIFLE), new ItemStack(ModItems.SILENCER, 2));
				ammo();
			}
			case "enchants" -> { // left, five in a row for Piercing; right, one in diamond for Shattering beside one without
				lane(20, 5);
				for (int i = 0; i < 5; i++) target(6 + 2 * i, -3);
				target(8, 2);
				HuskEntity armored = target(8, 4);
				armored.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
				armored.equipStack(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
				armored.equipStack(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
				armored.equipStack(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
				give(GunItem.loaded(Gun.HUNTING_RIFLE), enchanted(world, Gun.HUNTING_RIFLE, Enchantments.PIERCING, 4), enchanted(world, Gun.HUNTING_RIFLE, Enchants.SHATTERING, 4),
					enchanted(world, Gun.HUNTING_RIFLE, Enchantments.POWER, 5), enchanted(world, Gun.SMG, Enchants.BOTTOMLESS_CLIP, 1));
				ammo();
			}
			case "recoil" -> {
				lane(20, 5);
				give(enchanted(world, Gun.LIGHT_MACHINE_GUN, Enchants.HEAVY_RECOIL, 3), enchanted(world, Gun.SMG, Enchants.HEAVY_RECOIL, 3), enchanted(world, Gun.SHOTGUN, Enchants.HEAVY_RECOIL, 3));
				ammo();
			}
			case "grenades" -> { // a glass hut with two inside, and two in the open
				lane(20, 5);
				for (int f = 9; f <= 13; f++) for (int s = -2; s <= 2; s++) for (int y = 0; y <= 3; y++)
					if (f == 9 || f == 13 || Math.abs(s) == 2 || y == 3) set(f, s, y, f == 9 && s == 0 && y < 2 ? Blocks.AIR : Blocks.GLASS);
				target(11, -1); target(11, 1); target(6, -4); target(8, 4);
				give(new ItemStack(ModItems.FRAG_GRENADE, 16), new ItemStack(ModItems.IMPACT_GRENADE, 16));
			}
			case "makers" -> { // Rubies' machines and all that guns are made of
				lane(3, 2);
				set(2, -1, 0, org.devines.rubies.ModBlocks.MACHINING_TABLE);
				set(2, 0, 0, Blocks.CRAFTING_TABLE);
				set(2, 1, 0, org.devines.rubies.ModBlocks.BURR_MILL);
				for (int s : new int[]{-1, 1}) if (world.getBlockEntity(at(2, s, 0)) instanceof org.devines.rubies.machine.MachineBlockEntity m) m.setEnergy(org.devines.packcore.Power.spu(100000));
				give(new ItemStack(org.devines.paratech.ModItems.CARBON_STEEL_INGOT, 64), new ItemStack(org.devines.paratech.ModItems.CARBON_STEEL_INGOT, 64), new ItemStack(ModItems.LEAD_INGOT, 64), new ItemStack(ModItems.RAW_LEAD, 16),
					new ItemStack(Items.COPPER_INGOT, 64), new ItemStack(Items.GUNPOWDER, 64), new ItemStack(Items.PAPER, 16), new ItemStack(Items.STICK, 32), new ItemStack(Items.IRON_NUGGET, 32), new ItemStack(Items.SPYGLASS), new ItemStack(Items.NETHERITE_INGOT));
			}
			case "models" -> { // every gun held by somebody, and in a frame behind them
				lane(8, 11);
				int i = 0;
				for (Gun g : Gun.values()) {
					HuskEntity h = target(4, i * 2 - 10);
					ItemStack stack = GunItem.loaded(g);
					h.equipStack(EquipmentSlot.MAINHAND, stack.copy());
					if (g.hold == Gun.Hold.ONE_HAND) h.equipStack(EquipmentSlot.OFFHAND, stack.copy());
					set(7, i * 2 - 10, 1, Blocks.STONE_BRICKS);
					var frame = new net.minecraft.entity.decoration.ItemFrameEntity(world, at(6, i * 2 - 10, 1), ahead.getOpposite());
					frame.setHeldItemStack(stack, false);
					world.spawnEntity(frame);
					i++;
				}
			}
			case "doglins" -> { // three of them, and as many skeletons, both kinds, on the far side of a pen
				lane(34, 7);
				for (int f = 5; f <= 33; f++) for (int s = -7; s <= 7; s++) if (f == 5 || f == 33 || Math.abs(s) == 7) for (int y = 0; y <= 3; y++) set(f, s, y, Blocks.GLASS);
				for (int i = -1; i <= 1; i++) {
					doglin(world, at(8, 4 * i, 0), ahead);
					mob(i == 0 ? EntityType.WITHER_SKELETON : EntityType.SKELETON, at(29, 4 * i, 0), ahead.getOpposite());
				}
				give(GunItem.loaded(Gun.AK_RIFLE));
				ammo();
			}
			default -> { // armed_<mob>
				lane(34, 7);
				EntityType<?> type = Registries.ENTITY_TYPE.get(Identifier.ofVanilla(name.substring("armed_".length())));
				if (MobGuns.suiting(type).isEmpty()) throw new IllegalArgumentException(name);
				armed(world, type, at(18, 0, 0), ahead.getOpposite());
				for (int s = -7; s <= 7; s += 7) for (int y = 0; y < 2; y++) set(9, s, y, Blocks.HAY_BLOCK);
				give(GunItem.loaded(Gun.PISTOL), new ItemStack(Ammo.PISTOL.item(), 64), new ItemStack(Items.SHIELD));
			}
		}
	}

	private BlockPos at(int forward, int side, int up) { return origin.offset(ahead, forward).offset(ahead.rotateYClockwise(), side).up(up); }

	private void set(int forward, int side, int up, Block block) { world.setBlockState(at(forward, side, up), block.getDefaultState()); }

	/** Clears the way ahead and lays a floor. */
	private void lane(int length, int half) {
		for (int f = -1; f <= length; f++) for (int s = -half; s <= half; s++) {
			set(f, s, -1, f % 10 == 0 && f > 0 ? Blocks.YELLOW_CONCRETE : Blocks.SMOOTH_STONE);
			for (int y = 0; y <= 4; y++) set(f, s, y, Blocks.AIR);
		}
	}

	private HuskEntity target(int forward, int side) {
		HuskEntity h = target(world, at(forward, side, 0), ahead.getOpposite(), HEALTH);
		h.setCustomName(Text.literal(forward + " m"));
		h.setCustomNameVisible(true);
		return h;
	}

	/** Somebody to shoot at, with no armor and this much health. */
	static HuskEntity target(ServerWorld world, BlockPos pos, Direction facing, float health) {
		HuskEntity h = EntityType.HUSK.create(world, SpawnReason.COMMAND);
		h.setBaby(false);
		h.setAiDisabled(true);
		h.setSilent(true);
		h.setPersistent();
		h.getAttributeInstance(EntityAttributes.ARMOR).setBaseValue(0);
		h.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(health);
		h.setHealth(health);
		float yaw = facing.getPositiveHorizontalDegrees();
		h.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
		h.setHeadYaw(yaw);
		h.setBodyYaw(yaw);
		world.spawnEntity(h);
		return h;
	}

	/** One with what vanilla gives it, a helmet against the sun, and no wish to turn into something else here. */
	static MobEntity mob(EntityType<?> type, ServerWorld world, BlockPos pos, Direction facing) {
		MobEntity m = (MobEntity) type.create(world, SpawnReason.COMMAND);
		m.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing.getPositiveHorizontalDegrees(), 0);
		m.initialize(world, world.getLocalDifficulty(pos), SpawnReason.COMMAND, null);
		if (m instanceof ZombieEntity z) z.setBaby(false);
		if (m instanceof PiglinEntity p) { p.setBaby(false); p.setImmuneToZombification(true); }
		m.equipStack(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
		m.setPersistent();
		world.spawnEntity(m);
		return m;
	}

	private void mob(EntityType<?> type, BlockPos pos, Direction facing) { mob(type, world, pos, facing); }

	/** One with a gun that suits it. */
	static MobEntity armed(ServerWorld world, EntityType<?> type, BlockPos pos, Direction facing) {
		MobEntity m = mob(type, world, pos, facing);
		MobGuns.arm(m, Util.getRandom(MobGuns.suiting(type), world.getRandom()));
		return m;
	}

	static Doglin doglin(ServerWorld world, BlockPos pos, Direction facing) {
		Doglin d = ModMobs.DOGLIN.create(world, SpawnReason.COMMAND);
		d.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing.getPositiveHorizontalDegrees(), 0);
		d.initialize(world, world.getLocalDifficulty(pos), SpawnReason.COMMAND, null);
		d.setPersistent();
		world.spawnEntity(d);
		return d;
	}

	static ItemStack enchanted(ServerWorld world, Gun gun, RegistryKey<Enchantment> enchantment, int level) {
		ItemStack stack = GunItem.loaded(gun);
		stack.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(enchantment), level);
		return stack;
	}

	/** One shot past the player, by somebody this far ahead: what others see and hear of a shot. */
	static void hear(ServerPlayerEntity player, Gun gun, int distance, boolean silenced) {
		ServerWorld world = player.getServerWorld();
		BlockPos at = player.getBlockPos().offset(player.getHorizontalFacing(), distance);
		HuskEntity h = target(world, at, player.getHorizontalFacing().getOpposite(), HEALTH);
		ItemStack stack = GunItem.loaded(gun);
		if (silenced) stack.set(org.devines.gunner.ModData.SILENCED, net.minecraft.util.Unit.INSTANCE);
		h.equipStack(EquipmentSlot.MAINHAND, stack);
		Shooting.fire(h, stack, Hand.MAIN_HAND, player.getEyePos().add(0, 1.5, 0).subtract(h.getEyePos()), 0, Shooting.UNSCOPED);
		h.setCustomName(Text.literal(distance + " m"));
	}

	private void give(ItemStack... stacks) { give(player, stacks); }

	static void give(PlayerEntity player, ItemStack... stacks) { for (ItemStack s : stacks) player.getInventory().offerOrDrop(s); }

	private void ammo() { ammo(player); }

	static void ammo(PlayerEntity player) { for (Item i : ModItems.AMMO.values()) give(player, new ItemStack(i, 64)); }
}
