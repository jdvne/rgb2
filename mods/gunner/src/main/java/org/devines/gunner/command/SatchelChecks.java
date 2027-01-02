package org.devines.gunner.command;

import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import org.devines.gunner.Ammo;
import org.devines.gunner.Enchants;
import org.devines.gunner.Gun;
import org.devines.gunner.ModItems;
import org.devines.gunner.Tuning;
import org.devines.gunner.item.GunItem;
import org.devines.gunner.item.SatchelItem;
import org.devines.gunner.screen.SatchelScreenHandler;
import org.devines.gunner.shoot.Trigger;

import java.util.function.BiConsumer;

/** The Ammunition Satchel's part of {@link Selftest}: what guns take from it, and that no click makes or loses a round. */
final class SatchelChecks {
	private static final Item ROUND = Ammo.PISTOL.item();
	private final ServerWorld world;
	private final FakePlayer player;
	private final BlockPos here;
	private final BiConsumer<Boolean, String> check;

	SatchelChecks(ServerWorld world, FakePlayer player, BlockPos here, BiConsumer<Boolean, String> check) {
		this.world = world;
		this.player = player;
		this.here = here;
		this.check = check;
	}

	private static ItemStack rounds(int n) { return new ItemStack(ROUND, n); }

	private void reload(ItemStack pistol) {
		GunItem.setRounds(pistol, 0);
		Trigger.reload(player);
		for (int i = 0; i < Gun.PISTOL.stats.reload(); i++) Trigger.tick(player);
	}

	void run() {
		loading();
		screen();
		gone();
		wearing();
	}

	private void loading() {
		ItemStack pistol = new ItemStack(Gun.PISTOL.item()), worn = SatchelItem.with(rounds(5), new ItemStack(Ammo.RIFLE.item(), 64), rounds(5)), carried = SatchelItem.with(rounds(64));
		player.setStackInHand(Hand.MAIN_HAND, pistol);
		player.getInventory().setStack(9, carried);
		player.equipStack(EquipmentSlot.CHEST, worn);
		player.getInventory().setStack(10, rounds(7));
		check.accept(Trigger.spare(player, Gun.PISTOL) == 81 && Trigger.spare(player, Gun.ASSAULT_RIFLE) == 64, "loose rounds and those in satchels are all there to load, got " + Trigger.spare(player, Gun.PISTOL));
		reload(pistol);
		check.accept(GunItem.rounds(pistol) == 12 && player.getInventory().count(ROUND) == 0 && SatchelItem.count(worn, ROUND) == 5 && SatchelItem.count(carried, ROUND) == 64, "a reload takes the 7 loose rounds first, then 5 from the satchel that is worn, got " + GunItem.rounds(pistol) + ", left " + SatchelItem.count(worn, ROUND));
		reload(pistol);
		check.accept(GunItem.rounds(pistol) == 12 && SatchelItem.count(worn, ROUND) == 0 && SatchelItem.count(carried, ROUND) == 57 && SatchelItem.count(worn, Ammo.RIFLE.item()) == 64, "then what is left there, then the one that is carried, got " + SatchelItem.count(carried, ROUND));
		ItemStack bottomless = Rigs.enchanted(world, Gun.PISTOL, Enchants.BOTTOMLESS_CLIP, 1);
		GunItem.setRounds(bottomless, 0);
		player.setStackInHand(Hand.MAIN_HAND, bottomless);
		for (int i = 0; i < 10; i++) Trigger.tick(player);
		check.accept(Trigger.pull(player) != null && SatchelItem.count(carried, ROUND) == 56, "a Bottomless Clip fires straight from a satchel");
	}

	/** Every round of the player's and in this satchel, wherever it is. */
	private int all(ItemStack satchel, SatchelScreenHandler open) { return player.getInventory().count(ROUND) + SatchelItem.count(satchel, ROUND) + (open.getCursorStack().isOf(ROUND) ? open.getCursorStack().getCount() : 0); }

	private SatchelScreenHandler open(ItemStack satchel, int slot) {
		player.getInventory().clear();
		player.getInventory().setStack(slot, satchel);
		player.getInventory().selectedSlot = 0;
		return new SatchelScreenHandler(1, player.getInventory(), satchel, slot);
	}

	/** Where a slot of the inventory is in the screen. */
	private static int shown(int slot) { return Tuning.SATCHEL_SLOTS + (slot < 9 ? 27 + slot : slot - 9); }

	private void screen() {
		ItemStack satchel = new ItemStack(ModItems.AMMUNITION_SATCHEL);
		SatchelScreenHandler s = open(satchel, 0);
		for (int i = 9; i < 22; i++) player.getInventory().setStack(i, rounds(64));
		for (int i = 9; i < 22; i++) s.onSlotClick(shown(i), 0, SlotActionType.QUICK_MOVE, player);
		check.accept(SatchelItem.count(satchel, ROUND) == 12 * 64 && player.getInventory().count(ROUND) == 64, "it holds 12 stacks and no more, got " + SatchelItem.count(satchel, ROUND));
		Item[] refused = {ModItems.FRAG_GRENADE, ModItems.LEAD_BULLETS, ModItems.AMMUNITION_SATCHEL, Items.SHULKER_BOX, Items.ARROW};
		s.onSlotClick(0, 0, SlotActionType.QUICK_MOVE, player);
		for (Item i : refused) {
			player.getInventory().setStack(30, new ItemStack(i));
			s.onSlotClick(shown(30), 0, SlotActionType.QUICK_MOVE, player);
			s.onSlotClick(shown(30), 0, SlotActionType.PICKUP, player);
			s.onSlotClick(0, 0, SlotActionType.PICKUP, player);
			check.accept(!s.getSlot(0).hasStack() && s.getCursorStack().isOf(i), i + " doesn't go in");
			s.setCursorStack(ItemStack.EMPTY);
		}
		for (Ammo a : Ammo.values()) check.accept(s.getSlot(0).canInsert(new ItemStack(a.item())), a.id + " goes in");

		for (int slot : new int[]{0, 5, 20, 40}) {
			satchel = SatchelItem.with(rounds(30), rounds(40));
			s = open(satchel, slot);
			player.getInventory().setStack(12, rounds(10));
			for (int click = 0; click < 2; click++) for (SlotActionType type : new SlotActionType[]{SlotActionType.PICKUP, SlotActionType.QUICK_MOVE, SlotActionType.THROW, SlotActionType.SWAP}) if (slot < 36) s.onSlotClick(shown(slot), click, type, player);
			for (int to : new int[]{0, 1, shown(12), shown(25)}) for (int button : new int[]{0, 5, 40}) s.onSlotClick(to, button, SlotActionType.SWAP, player);
			check.accept(player.getInventory().getStack(slot) == satchel && s.canUse(player), "no click, number key or F moves the open satchel from slot " + slot);
			check.accept(all(satchel, s) == 80, "and no round is made or lost, got " + all(satchel, s));
		}

		satchel = SatchelItem.with(rounds(30));
		s = open(satchel, 5);
		ItemStack pistol = new ItemStack(Gun.PISTOL.item());
		player.setStackInHand(Hand.MAIN_HAND, pistol);
		reload(pistol);
		s.onSlotClick(0, 0, SlotActionType.PICKUP, player);
		check.accept(s.getCursorStack().getCount() == 18 && SatchelItem.count(satchel, ROUND) == 0, "what a reload took while it was open is gone from the screen too, got " + s.getCursorStack());
		s.onSlotClick(3, 1, SlotActionType.PICKUP, player);
		check.accept(all(satchel, s) == 18 && SatchelItem.count(satchel, ROUND) == 1, "each change is in the satchel at once");
	}

	private void gone() {
		ItemStack satchel = SatchelItem.with(rounds(64), rounds(64));
		SatchelScreenHandler s = open(satchel, 0);
		player.dropSelectedItem(true);
		s.onSlotClick(0, 0, SlotActionType.QUICK_MOVE, player);
		s.onSlotClick(1, 0, SlotActionType.PICKUP, player);
		check.accept(!s.canUse(player) && player.getInventory().count(ROUND) == 0 && s.getCursorStack().isEmpty(), "once it is dropped, nothing comes out of the open screen");

		ItemEntity item = new ItemEntity(world, here.getX() + 4.5, here.getY(), here.getZ() + 0.5, SatchelItem.with(rounds(64), rounds(20)));
		world.spawnEntity(item);
		item.damage(world, world.getDamageSources().inFire(), 100);
		int spilled = world.getEntitiesByType(EntityType.ITEM, new Box(here).expand(12), e -> e.getStack().isOf(ROUND)).stream().mapToInt(e -> e.getStack().getCount()).sum();
		check.accept(item.isRemoved() && spilled == 84, "burned, it leaves what was in it, got " + spilled);
		for (Entity e : world.getOtherEntities(null, new Box(here).expand(12), e -> !e.isPlayer())) e.discard();
	}

	private void wearing() {
		ItemStack satchel = SatchelItem.with(rounds(64));
		check.accept(player.canEquip(satchel, EquipmentSlot.CHEST), "a player can wear it");
		player.getInventory().clear();
		int bare = player.getArmor();
		player.equipStack(EquipmentSlot.CHEST, satchel);
		check.accept(player.getArmor() == bare, "it is no armor");
		for (EntityType<? extends net.minecraft.entity.mob.MobEntity> type : java.util.List.of(EntityType.ZOMBIE, EntityType.PIGLIN, EntityType.SKELETON)) {
			var mob = Rigs.still(world, type, here.add(6, 0, 0), Direction.WEST);
			mob.tryEquip(world, satchel.copy());
			check.accept(mob.getEquippedStack(EquipmentSlot.CHEST).isEmpty(), type + " doesn't wear it");
			mob.discard();
		}
	}
}
