package org.devines.gunner.command;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.boss.dragon.EnderDragonPart;
import net.minecraft.entity.boss.dragon.phase.PhaseType;
import net.minecraft.entity.mob.HuskEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.mob.PiglinEntity;
import net.minecraft.entity.mob.ShulkerEntity;
import net.minecraft.entity.mob.ZombieEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.NbtCompound;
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
import net.minecraft.util.math.Vec3d;
import org.devines.gunner.Ammo;
import org.devines.gunner.Armor;
import org.devines.gunner.Gun;
import org.devines.gunner.Enchants;
import org.devines.gunner.ModItems;
import org.devines.gunner.dragon.DragonGuns;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.mob.Doglin;
import org.devines.gunner.mob.MobGuns;
import org.devines.gunner.mob.ModMobs;
import org.devines.gunner.shoot.Shooting;

import java.util.List;

/** Shooting ranges for playtests: each is built ahead of the player, who gets what it takes. Targets are husks that stand still, have no armor and a lot of health. */
final class Rigs {
	static final List<String> NAMES = List.of("range", "sniper", "shotgun", "akimbo", "silencer", "enchants", "recoil", "grenades", "aim", "projectiles", "endermen", "armor", "satchel", "movement", "makers", "models", "doglins", "golems", "allay", "dragon",
		"armed_zombie", "armed_husk", "armed_zombie_villager", "armed_drowned", "armed_zombified_piglin", "armed_piglin", "armed_skeleton", "armed_stray", "armed_bogged", "armed_wither_skeleton", "armed_pillager", "armed_vex");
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
				ItemStack old = GunItem.loaded(Gun.REVOLVER); // as it may be in a world from before
				old.set(org.devines.gunner.ModData.SILENCED, net.minecraft.util.Unit.INSTANCE);
				give(GunItem.loaded(Gun.PISTOL), GunItem.loaded(Gun.ASSAULT_RIFLE), GunItem.loaded(Gun.REVOLVER), old, new ItemStack(ModItems.SILENCER, 2));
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
			case "aim" -> { // a wall with targets to group shots on, somebody at three distances, and a door and a chest that right click still opens
				lane(44, 5);
				for (int s = -3; s <= 3; s++) for (int y = 0; y <= 3; y++) set(20, s, y, s % 2 == 0 && y == 1 ? Blocks.TARGET : Blocks.WHITE_CONCRETE);
				target(10, -5); target(20, 5); target(40, -5);
				set(2, 3, 0, Blocks.CHEST);
				set(2, -3, 0, Blocks.CRAFTING_TABLE);
				for (Gun g : Gun.values()) give(GunItem.loaded(g));
				ammo();
			}
			case "projectiles" -> { // what arrows can't hurt, each with its counterpart; behind the endermen and the breeze, husks
				lane(44, 10);
				for (int f = 24; f <= 44; f++) for (int s = -10; s <= 10; s++) for (int y = 5; y <= 9; y++) set(f, s, y, Blocks.AIR);
				wither(world, at(12, -8, 0), ahead.getOpposite(), true);
				wither(world, at(12, -4, 0), ahead.getOpposite(), false);
				still(world, EntityType.ENDERMAN, at(8, 0, 0), ahead.getOpposite());
				target(11, 0);
				still(world, EntityType.BREEZE, at(8, 3, 0), ahead.getOpposite());
				target(11, 3);
				shulker(world, at(8, 6, 0), 0);
				shulker(world, at(8, 8, 0), 100);
				HuskEntity armored = target(8, 10);
				armored.equipStack(EquipmentSlot.CHEST, enchanted(world, new ItemStack(Items.LEATHER_CHESTPLATE), Enchantments.PROJECTILE_PROTECTION, 4));
				armored.equipStack(EquipmentSlot.LEGS, enchanted(world, new ItemStack(Items.LEATHER_LEGGINGS), Enchantments.PROJECTILE_PROTECTION, 4));
				dragon(world, at(34, 0, 0), ahead.getOpposite(), true);
				set(18, -2, 1, Blocks.TARGET);
				set(18, 0, 1, Blocks.DECORATED_POT);
				set(18, 2, 0, Blocks.STONE);
				world.setBlockState(at(18, 2, 1), Blocks.BELL.getDefaultState().with(net.minecraft.block.BellBlock.FACING, ahead));
				give(GunItem.loaded(Gun.ASSAULT_RIFLE), enchanted(world, Gun.HUNTING_RIFLE, Enchantments.PIERCING, 4), new ItemStack(Items.BOW), new ItemStack(Items.ARROW, 64));
				ammo();
			}
			case "endermen" -> { // nothing behind them that a bullet could hit instead
				lane(30, 7);
				for (int s = -4; s <= 4; s += 4) still(world, EntityType.ENDERMAN, at(8, s, 0), ahead.getOpposite());
				give(GunItem.loaded(Gun.HUNTING_RIFLE), GunItem.loaded(Gun.ASSAULT_RIFLE), GunItem.loaded(Gun.SHOTGUN), new ItemStack(Items.BOW), new ItemStack(Items.ARROW, 64), new ItemStack(Items.ENDERMAN_SPAWN_EGG, 16));
				ammo();
			}
			case "armor" -> { // one in nothing and one in each set to shoot and bomb; far behind them, somebody who shoots back
				lane(34, 7);
				Armor[][] sets = {{}, {Armor.BULLETPROOF_VEST}, ArmorChecks.SWAT, ArmorChecks.BOMB_SUIT};
				for (int i = 0; i < 4; i++) {
					HuskEntity h = target(8, i * 4 - 6);
					for (Armor a : sets[i]) h.equipStack(a.type.getEquipmentSlot(), new ItemStack(a.item()));
				}
				MobGuns.arm(mob(EntityType.WITHER_SKELETON, world, at(32, 0, 0), ahead.getOpposite()), Gun.AK_RIFLE); // daylight doesn't burn it
				for (Armor a : Armor.values()) give(new ItemStack(a.item()));
				give(GunItem.loaded(Gun.ASSAULT_RIFLE), GunItem.loaded(Gun.SHOTGUN), new ItemStack(ModItems.FRAG_GRENADE, 16), new ItemStack(ModItems.IMPACT_GRENADE, 16), new ItemStack(Items.CREEPER_SPAWN_EGG, 8));
				ammo();
			}
			case "satchel" -> { // one full of everything to wear, one empty, loose rounds that go first, and empty guns
				lane(20, 3);
				target(12, 0);
				for (Gun g : new Gun[]{Gun.PISTOL, Gun.ASSAULT_RIFLE, Gun.SHOTGUN}) give(new ItemStack(g.item()));
				ItemStack full = SatchelItem.with(ModItems.AMMO.values().stream().flatMap(a -> java.util.stream.Stream.of(new ItemStack(a, 64), new ItemStack(a, 64), new ItemStack(a, 64))).toArray(ItemStack[]::new));
				give(full, new ItemStack(ModItems.AMMUNITION_SATCHEL), new ItemStack(Ammo.PISTOL.item(), 20), new ItemStack(ModItems.FRAG_GRENADE, 4), new ItemStack(Items.ARMOR_STAND));
			}
			case "movement" -> { // straight ahead a wall to lean out from behind, two hiding; left, a tunnel to crawl into with one far beyond; right, a pit to slide up to
				lane(42, 7);
				for (int s = -7; s <= 0; s++) for (int y = 0; y <= 2; y++) set(6, s, y, Blocks.STONE_BRICKS);
				target(14, 1);
				target(20, 2);
				for (int f = 6; f <= 12; f++) {
					set(f, -4, 0, Blocks.STONE_BRICKS);
					set(f, -6, 0, Blocks.STONE_BRICKS);
					for (int s = -6; s <= -4; s++) set(f, s, 1, Blocks.STONE_BRICKS);
					set(f, -5, 0, Blocks.AIR);
				}
				target(40, -5);
				for (int f = 12; f <= 17; f++) for (int s = 3; s <= 7; s++) for (int y = -4; y < 0; y++) {
					boolean rim = f == 12 || f == 17 || s == 3 || s == 7 || y == -4;
					set(f, s, y, rim ? Blocks.SMOOTH_STONE : Blocks.AIR);
				}
				for (int y = -3; y < 0; y++) world.setBlockState(at(13, 5, y), Blocks.LADDER.getDefaultState().with(net.minecraft.block.LadderBlock.FACING, ahead));
				give(GunItem.loaded(Gun.ASSAULT_RIFLE), GunItem.loaded(Gun.SNIPER_RIFLE));
				ammo();
			}
			case "makers" -> { // Rubies' machines and all that guns are made of
				lane(3, 2);
				set(2, -1, 0, org.devines.rubies.ModBlocks.MACHINING_TABLE);
				set(2, 0, 0, Blocks.CRAFTING_TABLE);
				set(2, 1, 0, org.devines.rubies.ModBlocks.BURR_MILL);
				for (int s : new int[]{-1, 1}) if (world.getBlockEntity(at(2, s, 0)) instanceof org.devines.rubies.machine.MachineBlockEntity m) m.setEnergy(org.devines.packcore.Power.spu(100000));
				give(new ItemStack(org.devines.paratech.ModItems.CARBON_STEEL_INGOT, 64), new ItemStack(org.devines.paratech.ModItems.CARBON_STEEL_INGOT, 64), new ItemStack(ModItems.LEAD_INGOT, 64), new ItemStack(ModItems.RAW_LEAD, 16),
					new ItemStack(Items.COPPER_INGOT, 64), new ItemStack(Items.GUNPOWDER, 64), new ItemStack(Items.PAPER, 16), new ItemStack(Items.STICK, 32), new ItemStack(Items.IRON_NUGGET, 32), new ItemStack(Items.SPYGLASS), new ItemStack(Items.NETHERITE_INGOT),
					new ItemStack(Items.STRING, 64), new ItemStack(org.devines.paratech.ModItems.DURABLE_PLATING, 16), new ItemStack(Items.LEATHER, 8), new ItemStack(Items.GREEN_WOOL, 8), new ItemStack(Items.BLACK_STAINED_GLASS_PANE, 4), new ItemStack(Items.TINTED_GLASS, 4), new ItemStack(Items.NETHERITE_SCRAP, 2));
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
			case "golems" -> { // an iron and a snow one with empty hands, and a villager between them who must come to no harm; what they fight comes out of the eggs
				lane(34, 7);
				mob(EntityType.IRON_GOLEM, at(4, -3, 0), ahead);
				mob(EntityType.SNOW_GOLEM, at(4, 3, 0), ahead);
				still(world, EntityType.VILLAGER, at(8, 0, 0), ahead.getOpposite());
				for (Gun g : new Gun[]{Gun.SHOTGUN, Gun.CLIP_SHOTGUN, Gun.JUDGE_SHOTGUN, Gun.SMG, Gun.PISTOL}) give(GunItem.loaded(g));
				give(new ItemStack(Items.HUSK_SPAWN_EGG, 16), new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.SHEARS));
			}
			case "allay" -> { // one with empty hands
				lane(34, 7);
				mob(EntityType.ALLAY, at(3, 0, 1), ahead.getOpposite());
				for (Gun g : new Gun[]{Gun.PISTOL, Gun.ASSAULT_RIFLE, Gun.SNIPER_RIFLE}) give(GunItem.loaded(g));
				give(new ItemStack(Items.HUSK_SPAWN_EGG, 16));
			}
			case "dragon" -> { // one with its guns, in the air where it is: it shoots at a player in Survival, else at the husk
				lane(34, 7);
				HuskEntity victim = target(8, 5);
				EnderDragonEntity d = dragon(world, at(30, 0, 8), ahead.getOpposite(), false);
				d.setSilent(false);
				d.setTarget(victim);
				DragonGuns.arm(d);
				for (Item i : new Item[]{Items.IRON_HELMET, Items.IRON_CHESTPLATE, Items.IRON_LEGGINGS, Items.IRON_BOOTS, Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS}) give(new ItemStack(i));
				give(GunItem.loaded(Gun.ASSAULT_RIFLE), new ItemStack(Items.OBSIDIAN, 64));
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

	/** Any mob, unmoving and unharmed by the sun. */
	static <T extends MobEntity> T still(ServerWorld world, EntityType<T> type, BlockPos pos, Direction facing) {
		T m = type.create(world, SpawnReason.COMMAND);
		float yaw = facing.getPositiveHorizontalDegrees();
		m.refreshPositionAndAngles(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
		m.setHeadYaw(yaw);
		m.setBodyYaw(yaw);
		m.setAiDisabled(true);
		m.setSilent(true);
		m.setPersistent();
		world.spawnEntity(m);
		return m;
	}

	/** With its armor up, which it has from half of its health down, or not yet. */
	static WitherEntity wither(ServerWorld world, BlockPos pos, Direction facing, boolean armored) {
		WitherEntity w = still(world, EntityType.WITHER, pos, facing);
		w.setHealth(w.getMaxHealth() * (armored ? 0.4f : 1));
		return w;
	}

	/** @param open 0 closed, to 100 */
	static ShulkerEntity shulker(ServerWorld world, BlockPos pos, int open) {
		ShulkerEntity s = still(world, EntityType.SHULKER, pos, Direction.NORTH);
		NbtCompound nbt = s.writeNbt(new NbtCompound());
		nbt.putByte("Peek", (byte) open);
		s.readNbt(nbt);
		return s;
	}

	/** One that stays where it is, perched as on its portal or as if in flight. Without its own mind it doesn't place its parts, so they are put where they belong. */
	static EnderDragonEntity dragon(ServerWorld world, BlockPos pos, Direction facing, boolean perched) {
		EnderDragonEntity d = still(world, EntityType.ENDER_DRAGON, pos, facing.getOpposite()); // it flies backward, by its yaw
		d.getPhaseManager().setPhase(perched ? PhaseType.SITTING_SCANNING : PhaseType.HOLDING_PATTERN);
		Vec3d front = Vec3d.of(facing.getVector()), side = Vec3d.of(facing.rotateYClockwise().getVector());
		EnderDragonPart[] parts = d.getBodyParts(); // head, neck, body, three of the tail, the wings
		double[][] at = {{6.5, 1, 0}, {5.5, 1, 0}, {0.5, 0, 0}, {-3.5, 1.5, 0}, {-5.5, 1.5, 0}, {-7.5, 1.5, 0}, {0, 2, 4.5}, {0, 2, -4.5}};
		for (int i = 0; i < parts.length; i++) parts[i].setPosition(d.getPos().add(front.multiply(at[i][0])).add(0, at[i][1], 0).add(side.multiply(at[i][2])));
		return d;
	}

	static ItemStack enchanted(ServerWorld world, ItemStack stack, RegistryKey<Enchantment> enchantment, int level) {
		stack.addEnchantment(world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT).getOrThrow(enchantment), level);
		return stack;
	}

	static ItemStack enchanted(ServerWorld world, Gun gun, RegistryKey<Enchantment> enchantment, int level) {
		return enchanted(world, GunItem.loaded(gun), enchantment, level);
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
