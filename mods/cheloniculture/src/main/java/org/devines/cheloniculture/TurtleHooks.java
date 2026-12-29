package org.devines.cheloniculture;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.TurtleEggBlock;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.entity.attribute.EntityAttributeModifier;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.TurtleEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.GameRules;
import org.devines.cheloniculture.behavior.Duel;
import org.devines.cheloniculture.behavior.Pack;
import org.devines.cheloniculture.behavior.Loyalty;
import org.devines.cheloniculture.behavior.Miner;
import org.devines.cheloniculture.behavior.Roles;
import org.devines.cheloniculture.genetics.Gene;
import org.devines.cheloniculture.genetics.Genetics;
import org.devines.cheloniculture.genetics.Genome;
import org.devines.cheloniculture.genetics.Trait;
import org.devines.cheloniculture.genetics.TurtleType;
import org.devines.cheloniculture.genetics.TurtleTypes;
import org.devines.cheloniculture.automation.Release;
import org.devines.cheloniculture.block.IncubatorBlockEntity;
import org.devines.cheloniculture.mixin.TurtleEntityAccessor;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Glue between vanilla turtle events (called from mixins / entity events) and the genetics rules. */
public final class TurtleHooks {
	static final long CLUTCH_LIFETIME_TICKS = 144_000; // 2 hours; eggs hatch long before this
	public static final float THORNS_DAMAGE = 2;
	static final Identifier SPEED_MOD = Identifier.of(Cheloniculture.MOD_ID, "gene_speed");
	static final Identifier SIZE_MOD = Identifier.of(Cheloniculture.MOD_ID, "type_size");
	static final Identifier HEALTH_MOD = Identifier.of(Cheloniculture.MOD_ID, "gene_vitality");

	public static void register() {
		org.devines.cheloniculture.behavior.Combat.register();
		ServerEntityEvents.ENTITY_LOAD.register((entity, world) -> {
			if (entity instanceof TurtleEntity turtle) onTurtleLoad(turtle, world);
		});
		// a farmer stands inside its crop, whose outline catches the crosshair first: a click on that block reaches the farmer
		// (sneak to use the block itself)
		UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
			if (player.isSneaking() || player.isSpectator()) return ActionResult.PASS;
			for (TurtleEntity t : world.getEntitiesByClass(TurtleEntity.class, new Box(hit.getBlockPos()), org.devines.cheloniculture.behavior.Farmer::isFarmer)) {
				ActionResult r = Miner.interact(t, player, hand);
				if (r != null) return r;
			}
			return ActionResult.PASS;
		});
	}

	@Nullable
	public static Genome genomeOf(TurtleEntity t) { return t.getAttached(ModAttachments.GENOME); }

	/** Tagged = carries an ear tag from the Tagging Pliers, or was named with a vanilla name tag. */
	public static boolean isTagged(TurtleEntity t) { return t.hasCustomName() || t.getAttached(ModAttachments.TAG_SIDE) != null; }

	/**
	 * Which flipper shows the ear tag ("left"/"right", the turtle's own left/right), or null if untagged.
	 * Turtles tagged only by a vanilla name tag get a stable side derived from their UUID.
	 */
	@Nullable
	public static String tagSide(TurtleEntity t) {
		String side = t.getAttached(ModAttachments.TAG_SIDE);
		if (side != null) return side;
		return t.hasCustomName() ? ((t.getUuid().hashCode() & 1) == 0 ? "left" : "right") : null;
	}

	/** The turtle's side facing a viewer at offset (dx, dz) from it. Entity yaw 0 faces +Z, so its left is +X. */
	public static String sideFor(float yawDegrees, double dx, double dz) {
		double rad = Math.toRadians(yawDegrees);
		return (Math.cos(rad) * dx + Math.sin(rad) * dz) >= 0 ? "left" : "right";
	}

	public static BlockPos homePos(TurtleEntity t) { return ((TurtleEntityAccessor) t).chelo$homePos(); }

	/** Server-side: store the genome and push its effects onto the entity's attributes. */
	public static void setGenome(TurtleEntity t, Genome g) {
		t.setAttached(ModAttachments.GENOME, g);
		applyAttributes(t, g);
	}

	static void applyAttributes(TurtleEntity t, Genome g) {
		boolean wasFull = t.getHealth() >= t.getMaxHealth();
		modifier(t, EntityAttributes.MOVEMENT_SPEED, SPEED_MOD, g.speedFactor() - 1);
		modifier(t, EntityAttributes.SCALE, SIZE_MOD, scaleOf(g.turtleType()) - 1);
		EntityAttributeInstance armor = t.getAttributeInstance(EntityAttributes.ARMOR);
		if (armor != null) armor.setBaseValue(g.armorPoints(Roles.armor(g.turtleType())));
		modifier(t, EntityAttributes.MAX_HEALTH, HEALTH_MOD, g.healthFactor() * Roles.health(g.turtleType()) - 1);
		if (wasFull || t.getHealth() > t.getMaxHealth()) t.setHealth(t.getMaxHealth());
		regeneration(t, g);
	}

	/** The Regenerative gene: an endless Regeneration I, put back if anything clears it. */
	private static void regeneration(TurtleEntity t, Genome g) {
		if (t.getWorld().isClient) return;
		StatusEffectInstance now = t.getStatusEffect(StatusEffects.REGENERATION);
		if (g.has(Trait.REGENERATIVE)) {
			if (now == null) t.addStatusEffect(new StatusEffectInstance(StatusEffects.REGENERATION, StatusEffectInstance.INFINITE, 0, true, false));
		} else if (now != null && now.isInfinite() && now.isAmbient()) {
			t.removeStatusEffect(StatusEffects.REGENERATION);
		}
	}

	/** Upkeep for slot genes on a live turtle. */
	public static void geneTick(TurtleEntity t) {
		Genome g = genomeOf(t);
		if (g != null && t.age % 100 == 0 && g.has(Trait.REGENERATIVE)) regeneration(t, g);
		if (g != null) climateGrowth(t, g);
	}

	/** The Thorny gene: whoever strikes it gets pricked. */
	public static void thorns(ServerWorld world, TurtleEntity t, DamageSource source) {
		Genome g = genomeOf(t);
		if (g != null && g.has(Trait.THORNY) && source.getAttacker() instanceof LivingEntity attacker && attacker != t) {
			// cactus, not thorns: the thorns type does no damage to players on Peaceful
			if (attacker.damage(world, world.getDamageSources().cactus(), THORNS_DAMAGE)) {
				world.spawnParticles(ParticleTypes.CRIT, attacker.getX(), attacker.getBodyY(0.6), attacker.getZ(), 12, 0.2, 0.2, 0.2, 0.1);
				world.playSound(null, t.getBlockPos(), SoundEvents.ENCHANT_THORNS_HIT, SoundCategory.NEUTRAL, 1f, 1f);
			}
		}
	}

	/** The most the vanilla scale attribute allows; TurtleEntityMixin.clampScale makes up the rest for bigger types. */
	public static final float ATTRIBUTE_MAX_SCALE = 16f;

	/** Mining and farmer turtles are shrunk from the turtle's 1.2 block width to exactly one block. */
	public static float scaleOf(TurtleType type) { return type == TurtleTypes.MINING || type == TurtleTypes.FARMER ? 1 / 1.2f : type.size(); }

	private static void modifier(TurtleEntity t, net.minecraft.registry.entry.RegistryEntry<net.minecraft.entity.attribute.EntityAttribute> attr, Identifier id, double amount) {
		EntityAttributeInstance inst = t.getAttributeInstance(attr);
		if (inst != null) inst.overwritePersistentModifier(new EntityAttributeModifier(id, amount, EntityAttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
	}

	/** Every turtle entering a server world: hatchlings roll from their clutch, everyone else gets a wild genome if missing. */
	static void onTurtleLoad(TurtleEntity turtle, ServerWorld world) {
		Pack.onLoad(turtle);
		Genome existing = genomeOf(turtle);
		if (existing != null) { applyAttributes(turtle, existing); return; }

		if (turtle.isBaby()) {
			Clutch clutch = findClutch(world, homePos(turtle));
			if (clutch != null) {
				Genome child = Genetics.breed(clutch.mother(), clutch.father(), world.getRandom(), 1.0, clutch.inheritance());
				setGenome(turtle, child);
				turtle.setBreedingAge(-child.growTicks());
				return;
			}
		}
		setGenome(turtle, Genetics.wild(TurtleTypes.GREEN, world.getRandom()));
	}

	/** Get (creating a wild genome if needed) the genome of a server-side turtle. */
	public static Genome ensureGenome(TurtleEntity t) {
		Genome g = genomeOf(t);
		if (g == null) { g = Genetics.wild(TurtleTypes.GREEN, t.getRandom()); setGenome(t, g); }
		return g;
	}

	// ---- breeding / laying -------------------------------------------------------------------------------------

	public static void recordParents(TurtleEntity mother, TurtleEntity father) {
		mother.setAttached(ModAttachments.PENDING_PARENTS, new Clutch.Parents(ensureGenome(mother), ensureGenome(father)));
	}

	public static void onEggLaid(ServerWorld world, TurtleEntity mother, BlockPos eggPos) {
		Clutch.Parents p = mother.getAttached(ModAttachments.PENDING_PARENTS);
		Genome self = ensureGenome(mother);
		Genome momG = p != null ? p.mother() : self, dadG = p != null ? p.father() : self;
		mother.removeAttached(ModAttachments.PENDING_PARENTS);
		int eggs = clutchSize(self.level(Gene.FERTILITY), world.getRandom());

		// An incubator within reach takes the whole clutch (and hatches it with bonuses); otherwise it's a normal egg block.
		if (IncubatorBlockEntity.tryAbsorb(world, eggPos, momG, dadG, eggs)) {
			world.removeBlock(eggPos, false);
			return;
		}
		recordClutch(world, eggPos, momG, dadG);
		BlockState state = world.getBlockState(eggPos);
		if (state.isOf(Blocks.TURTLE_EGG)) world.setBlockState(eggPos, state.with(TurtleEggBlock.EGGS, eggs));
	}

	/** A turtle egg item was placed as a block: an egg with parents (nest or picked-up) brings them along as the block's clutch. */
	public static void onEggPlaced(ServerWorld world, BlockPos pos, ItemStack stack) {
		Clutch.Parents p = org.devines.cheloniculture.world.NestEggs.parentsOf(stack);
		if (p != null) recordClutch(world, pos, p, org.devines.cheloniculture.world.NestEggs.isWild(stack));
		else forgetClutch(world, pos); // plain eggs: whatever was laid here before is gone
	}

	public static int clutchSize(float fertility, net.minecraft.util.math.random.Random random) {
		return Math.max(1, Math.min(4, 1 + (int) Math.floor(fertility / 3.0 + random.nextDouble())));
	}

	/** Clip an ear tag onto a turtle: records the flipper, applies the name tag's custom name (if renamed), keeps the turtle around. */
	public static void applyTag(TurtleEntity turtle, String side, ItemStack nameTag) {
		ensureGenome(turtle);
		turtle.setAttached(ModAttachments.TAG_SIDE, side);
		net.minecraft.text.Text name = nameTag.get(net.minecraft.component.DataComponentTypes.CUSTOM_NAME);
		if (name != null) turtle.setCustomName(name);
		turtle.setPersistent();
	}

	public static void recordClutch(ServerWorld world, BlockPos pos, Genome mother, Genome father) { recordClutch(world, pos, new Clutch.Parents(mother, father), false); }

	public static void recordClutch(ServerWorld world, BlockPos pos, Clutch.Parents parents, boolean mystery) {
		List<Clutch> list = new ArrayList<>();
		long now = world.getTime();
		for (Clutch c : clutches(world)) if (now - c.time() < CLUTCH_LIFETIME_TICKS && c.pos() != pos.asLong()) list.add(c);
		list.add(new Clutch(pos.asLong(), parents.mother(), parents.father(), now, mystery, parents.inheritance()));
		world.setAttached(ModAttachments.CLUTCHES, list);
	}

	/** Drop the clutch record at {@code pos} (its eggs were picked up). */
	public static void forgetClutch(ServerWorld world, BlockPos pos) {
		List<Clutch> list = new ArrayList<>(clutches(world));
		if (list.removeIf(c -> c.pos() == pos.asLong())) world.setAttached(ModAttachments.CLUTCHES, list);
	}

	/** Hatch time multiplier of the egg block at {@code pos}; 1 for eggs nobody here laid. */
	public static double eggTimeFactor(ServerWorld world, BlockPos pos) {
		Clutch c = findClutch(world, pos);
		return c == null ? 1 : Genome.hatchTimeFactor(c.mother(), c.father());
	}

	@Nullable
	public static Clutch findClutch(ServerWorld world, BlockPos pos) {
		for (Clutch c : clutches(world)) if (c.pos() == pos.asLong()) return c;
		return null;
	}

	private static List<Clutch> clutches(ServerWorld world) {
		List<Clutch> l = world.getAttached(ModAttachments.CLUTCHES);
		return l == null ? List.of() : l;
	}

	/** What a killed turtle of ours leaves behind. Killing one gives nothing by itself; synergies add to this. */
	@FunctionalInterface
	public interface DeathDrops { void drop(ServerWorld world, TurtleEntity turtle, DamageSource source); }

	public static final List<DeathDrops> DEATH_DROPS = new ArrayList<>();

	/** As with vanilla loot: grown turtles only, and only with doMobLoot on. */
	public static void deathDrops(ServerWorld world, TurtleEntity t, DamageSource source) {
		if (t.isBaby() || !world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) return;
		for (DeathDrops d : DEATH_DROPS) d.drop(world, t, source);
	}

	// ---- growth & the sea ----------------------------------------------------------------------------------------

	/** Every extra resource a type can drop when it grows up (empty for non-productive types). */
	public static List<Item> dropItems(TurtleType type) {
		return type.drops().stream().map(Registries.ITEM::get).filter(i -> i != net.minecraft.item.Items.AIR).toList();
	}

	/** The type's representative resource (the first of {@link #dropItems}), or null for non-productive types. */
	@Nullable
	public static Item dropItem(TurtleType type) {
		List<Item> items = dropItems(type);
		return items.isEmpty() ? null : items.get(0);
	}

	/** What one grow-up actually drops: a random pick for types with several (rainbow). */
	@Nullable
	public static Item dropItem(TurtleType type, net.minecraft.util.math.random.Random random) {
		List<Item> items = dropItems(type);
		return items.isEmpty() ? null : items.get(random.nextInt(items.size()));
	}

	/** How many of {@link #dropItem} a turtle with this genome drops: the yield gene, times Productive / Unproductive. */
	public static int dropCount(Genome g) { return dropCountForYield(g.level(Gene.YIELD)) * g.dropMultiplier(); }

	public static int dropCountForYield(float yieldLevel) { return Math.max(1, Math.round(yieldLevel / 3f)); }

	/** Productive types drop extra resources when they grow up, on top of the scute (see TurtleEntityMixin). */
	public static void onGrowUp(TurtleEntity turtle) {
		// Vanilla fires onGrowUp when crossing the baby/adult line in EITHER direction (e.g. /data merge Age:-100); only reward growing up.
		if (turtle.isBaby()) return;
		if (!(turtle.getWorld() instanceof ServerWorld world) || !world.getGameRules().getBoolean(GameRules.DO_MOB_LOOT)) return;
		Genome g = genomeOf(turtle);
		if (g == null || g.dropMultiplier() == 0) return;
		ItemStack drop = org.devines.cheloniculture.climate.Production.drop(g, org.devines.cheloniculture.climate.Conditions.at(world, turtle.getBlockPos()), world.getRandom());
		if (!drop.isEmpty()) turtle.dropStack(world, drop);
	}

	/** How often a wild baby's climate is looked at; growth is nudged by the whole interval's worth each time. */
	public static final int CLIMATE_INTERVAL = 40;

	/**
	 * A wild baby grows faster in its ideal climate (and near its fluid), slower in one it dislikes: vanilla ages it one tick
	 * per tick, this adds or takes away the difference.
	 */
	private static void climateGrowth(TurtleEntity t, Genome g) {
		if (!(t.getWorld() instanceof ServerWorld world) || !t.isBaby() || t.age % CLIMATE_INTERVAL != 0) return;
		double f = org.devines.cheloniculture.climate.Conditions.at(world, t.getBlockPos()).factor(g.turtleType());
		int delta = (int) Math.round((f - 1) * CLIMATE_INTERVAL);
		if (delta != 0) t.setBreedingAge(Math.min(0, t.getBreedingAge() + delta));
	}

	/**
	 * Can this turtle be "released"? Only adult turtles that are ours (bred through the mod, or any non-green type) and
	 * untagged and unnamed. Plain wild/vanilla green turtles and all babies never leave, tagged ones stay, and so do leashed,
	 * ridden or named turtles.
	 */
	public static boolean isReleasable(TurtleEntity t) {
		if (t.isBaby() || t.hasCustomName() || t.isLeashed() || t.hasPassengers()) return false;
		// a saddled, tamed or equipped turtle is somebody's
		return isOurs(t) && !isTagged(t) && !Saddles.isSaddled(t) && Loyalty.owner(t) == null && !Miner.equipped(t) && !Pack.has(t) && !Duel.dueling(t)
			&& !org.devines.cheloniculture.behavior.Storage.hasItems(t);
	}

	/** Bred through the mod, or any non-green type. Plain wild green turtles stay vanilla. */
	public static boolean isOurs(TurtleEntity t) {
		Genome g = genomeOf(t);
		return g != null && (g.bred() || g.turtleType() != TurtleTypes.GREEN);
	}

	/**
	 * Let an untagged adult go by hand, anywhere. The pearl goes straight into the inventory and XP is added directly;
	 * if there is no room for the pearl the turtle stays.
	 */
	public static boolean handRelease(TurtleEntity turtle, net.minecraft.entity.player.PlayerEntity player) {
		if (!(turtle.getWorld() instanceof ServerWorld world) || !turtle.isAlive() || !isReleasable(turtle)) return false;
		Release reward = Release.reward(genomeOf(turtle));
		if (reward.pearls() > 0 && !player.getInventory().insertStack(new ItemStack(ModItems.PEARL, reward.pearls()))) {
			player.sendMessage(net.minecraft.text.Text.translatable("message.cheloniculture.release_full"), true);
			return false;
		}
		player.addExperience(reward.xp());
		releaseEffects(world, turtle);
		turtle.discard();
		// the pearl landing in the inventory says enough; only explain when there is none
		if (reward.pearls() == 0) player.sendMessage(net.minecraft.text.Text.translatable("message.cheloniculture.released"), true);
		return true;
	}

	/** Releasable turtles eventually swim off into the sea (despawn without being harmed), so unwanted ones can be let go. */
	public static void seaTick(TurtleEntity turtle) {
		if (!(turtle.getWorld() instanceof ServerWorld world) || turtle.age % 20 != 0 || !turtle.isTouchingWater()) return;
		if (!isReleasable(turtle)) return;
		// with an open tide gate in reach it heads for the gate instead (and pays out there)
		if (org.devines.cheloniculture.automation.TidePortal.nearest(world, turtle.getBlockPos()) != null) return;
		if (world.getRandom().nextInt(12) == 0) {
			releaseEffects(world, turtle);
			turtle.discard();
		}
	}

	/**
	 * The "gone to sea" send-off. Plain bubble particles die the moment they leave water, so a turtle near the surface showed
	 * almost nothing: this mixes a dense underwater burst and rising columns with splash droplets that show above water.
	 */
	public static void releaseEffects(ServerWorld world, TurtleEntity turtle) {
		double x = turtle.getX(), y = turtle.getY(), z = turtle.getZ();
		world.spawnParticles(ParticleTypes.BUBBLE, x, y + 0.2, z, 120, 0.6, 0.35, 0.6, 0.15);
		world.spawnParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, y, z, 80, 0.5, 0.2, 0.5, 0.2);
		world.spawnParticles(ParticleTypes.BUBBLE_POP, x, y + 0.7, z, 40, 0.6, 0.25, 0.6, 0.05);
		world.spawnParticles(ParticleTypes.SPLASH, x, y + 0.8, z, 80, 0.6, 0.15, 0.6, 0.2);
		world.playSound(null, turtle.getBlockPos(), SoundEvents.ENTITY_PLAYER_SPLASH, SoundCategory.NEUTRAL, 0.6f, 1.3f);
	}

	private TurtleHooks() {}
}
