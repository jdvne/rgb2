package org.devines.paratech.memetic;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.DamageTypeTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.random.Random;
import net.minecraft.world.World;
import org.devines.packcore.PackCore;
import org.devines.paratech.Paratech;
import org.devines.paratech.Tuning;
import org.devines.paratech.world.SealedChamber;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Who has which {@link Cognitohazard}. They are saved with the entity, are no status effects (so milk does nothing), and end with
 * death. A player's client knows its own: blindness and moving backwards or sideways are up to it ({@code client/HazardView}, {@code KeyboardInputMixin}).
 */
public final class Cognitohazards {
	private static final AttachmentType<Set<Cognitohazard>> HAZARDS = AttachmentRegistry.create(Paratech.id("cognitohazards"), b -> b
		.persistent(Cognitohazard.CODEC.listOf().xmap(Cognitohazards::set, List::copyOf))
		.syncWith(PacketCodecs.VAR_INT.<Set<Cognitohazard>>xmap(Cognitohazards::unpack, Cognitohazards::pack).cast(), AttachmentSyncPredicate.targetOnly()));
	/** Those that are nothing but a change to an attribute, which is saved with the entity as they are. */
	private record Change(RegistryEntry<EntityAttribute> attribute, double by) {}

	private static final Map<Cognitohazard, Change> CHANGES = Map.of(Cognitohazard.SPEED_REDUCTION, new Change(EntityAttributes.MOVEMENT_SPEED, Tuning.HAZARD_SPEED),
		Cognitohazard.SPEED_INCREASE, new Change(EntityAttributes.MOVEMENT_SPEED, Tuning.HAZARD_FASTER), Cognitohazard.GROUNDED, new Change(EntityAttributes.JUMP_STRENGTH, -1));
	private static final RegistryKey<DamageType> OVERHEATING = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Paratech.id("overheating"));

	private static Set<Cognitohazard> set(Collection<Cognitohazard> from) { return from.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(from)); }
	static int pack(Set<Cognitohazard> hazards) { return hazards.stream().mapToInt(h -> 1 << h.ordinal()).sum(); }

	static Set<Cognitohazard> unpack(int bits) {
		EnumSet<Cognitohazard> all = EnumSet.noneOf(Cognitohazard.class);
		for (Cognitohazard h : Cognitohazard.values()) if ((bits >> h.ordinal() & 1) == 1) all.add(h);
		return set(all);
	}

	// ---- having, getting and losing them ------------------------------------------------------------------------------

	/** In the enum's order. */
	public static Set<Cognitohazard> of(LivingEntity entity) { return entity.getAttachedOrElse(HAZARDS, Set.of()); }
	public static boolean has(LivingEntity entity, Cognitohazard hazard) { return of(entity).contains(hazard); }

	private static void put(LivingEntity entity, Set<Cognitohazard> hazards) {
		if (hazards.isEmpty()) entity.removeAttached(HAZARDS); else entity.setAttached(HAZARDS, hazards);
		CHANGES.forEach((hazard, change) -> {
			EntityAttributeInstance attribute = entity.getAttributeInstance(change.attribute);
			Identifier id = Paratech.id(hazard.asString());
			if (attribute == null) return;
			if (!hazards.contains(hazard)) attribute.removeModifier(id);
			else if (!attribute.hasModifier(id)) attribute.addPersistentModifier(new EntityAttributeModifier(id, change.by, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
		});
	}

	/** False if they had it already, or it does nothing to their kind. */
	public static boolean give(LivingEntity entity, Cognitohazard hazard) {
		if (!hazard.affects(entity) || has(entity, hazard)) return false;
		EnumSet<Cognitohazard> all = EnumSet.of(hazard);
		all.addAll(of(entity));
		put(entity, set(all));
		if (entity instanceof ServerPlayerEntity player) {
			if (!SealedChamber.warned(player)) player.sendMessage(Text.translatable("message.paratech.hazard", hazard.text()).formatted(Formatting.GRAY), true);
			player.playSoundToPlayer(SoundEvents.ENTITY_ELDER_GUARDIAN_CURSE, SoundCategory.PLAYERS, 0.35f, 1.6f);
			PackCore.signal("paratech:hazard_" + hazard.asString());
		}
		return true;
	}

	public static boolean clear(LivingEntity entity, Cognitohazard hazard) {
		if (!has(entity, hazard)) return false;
		EnumSet<Cognitohazard> left = EnumSet.copyOf(of(entity));
		left.remove(hazard);
		put(entity, set(left));
		if (left.isEmpty()) PackCore.signal("paratech:hazards_cleared");
		return true;
	}

	/** What a bed does, as class F amnestics do: clears every low-class cognitohazard. Returns how many there were. */
	public static int clearLow(LivingEntity entity) { return clearUpTo(entity, 'F'); }

	/** Clears every cognitohazard of this class and the milder ones; returns how many there were. */
	public static int clearUpTo(LivingEntity entity, char hazardClass) {
		int n = 0;
		for (Cognitohazard h : List.copyOf(of(entity))) if (h.hazardClass >= hazardClass && clear(entity, h)) n++;
		return n;
	}

	/** Clears one cognitohazard of just this class, any of them, and says which; null if there are none. */
	@Nullable
	public static Cognitohazard clearOne(LivingEntity entity, char hazardClass, Random random) {
		List<Cognitohazard> all = of(entity).stream().filter(h -> h.hazardClass == hazardClass).toList();
		if (all.isEmpty()) return null;
		Cognitohazard h = all.get(random.nextInt(all.size()));
		clear(entity, h);
		return h;
	}

	// ---- what they do -------------------------------------------------------------------------------------------------

	/** Whether pressing back does nothing, and left and right. On foot and in the water only: riding, gliding and creative flight are no walking, running or swimming. */
	public static boolean noBackwards(PlayerEntity player) { return has(player, Cognitohazard.NO_BACKWARDS) && onFoot(player); }
	public static boolean noSideways(PlayerEntity player) { return has(player, Cognitohazard.TUNNELED) && onFoot(player); }
	private static boolean onFoot(PlayerEntity player) { return !player.hasVehicle() && !player.getAbilities().flying && !player.isGliding(); }

	/** A tick of it. */
	public static void hunger(PlayerEntity player) { if (has(player, Cognitohazard.HUNGER)) player.addExhaustion(Tuning.HAZARD_EXHAUSTION); }

	/** In water, in powder snow, in a cauldron of either, or in the End. Rain is no help. */
	public static boolean cooled(LivingEntity entity) {
		World world = entity.getWorld();
		if (world.getRegistryKey() == World.END) return true;
		for (BlockPos pos : new BlockPos[]{entity.getBlockPos(), BlockPos.ofFloored(entity.getEyePos())}) {
			BlockState state = world.getBlockState(pos);
			if (state.getFluidState().isIn(FluidTags.WATER) && pos.getY() + state.getFluidState().getHeight(world, pos) > entity.getY()) return true;
			if (state.isOf(Blocks.POWDER_SNOW) || state.isOf(Blocks.WATER_CAULDRON) || state.isOf(Blocks.POWDER_SNOW_CAULDRON)) return true;
		}
		return false;
	}

	/** One bout of it: half a heart, wherever it isn't cool. */
	public static void overheat(ServerWorld world, LivingEntity entity) {
		if (has(entity, Cognitohazard.OVERHEATING) && !cooled(entity)) entity.damage(world, world.getDamageSources().create(OVERHEATING), Tuning.HAZARD_HEAT);
	}

	/** Got into a bed. That is enough: sleeping isn't always possible. */
	public static void lay(LivingEntity entity) {
		if (entity.getWorld().isClient) return;
		if (clearLow(entity) > 0 && entity instanceof ServerPlayerEntity player) player.sendMessage(Text.translatable("message.paratech.hazard_slept").formatted(Formatting.GREEN), true);
	}

	/** Came back as a new entity: from the End with everything, from death with nothing. */
	public static void respawned(LivingEntity was, LivingEntity now, boolean alive) { put(now, alive ? of(was) : Set.of()); }

	public static void register() {
		ServerTickEvents.END_WORLD_TICK.register(Cognitohazards::tick);
		EntitySleepEvents.START_SLEEPING.register((entity, pos) -> lay(entity));
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !source.isIn(DamageTypeTags.IS_FREEZING) || !has(entity, Cognitohazard.OVERHEATING));
		ServerPlayerEvents.AFTER_RESPAWN.register(Cognitohazards::respawned);
	}

	private static void tick(ServerWorld world) {
		for (ServerPlayerEntity player : world.getPlayers()) {
			if (player.isSpectator() || !player.isAlive()) continue;
			hunger(player);
			if ((world.getTime() + player.getId()) % Tuning.HAZARD_HEAT_INTERVAL == 0) overheat(world, player);
			if ((world.getTime() + player.getId()) % Tuning.GLYPH_INTERVAL != 0) continue;
			for (Cognitohazard seen : GlyphBlock.seenBy(world, player, h -> h.affects(player) && !has(player, h))) give(player, seen);
		}
	}

	private Cognitohazards() {}
}
