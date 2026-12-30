package org.devines.briars;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.damage.DamageType;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameRules;
import org.devines.packcore.PackCore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Briars: annoyances that stay out of what you build, and a few thorny things to make of them. Briar patches (a thorny bush per climate whose
 * berries only hurt), kudzu (covers ground, trees and walls under open sky) and quicksand (pools in jungles). {@code /gamerule
 * doKudzuSpread false} stops kudzu, {@code doQuicksand false} makes quicksand harmless.
 */
public class Briars implements ModInitializer {
	public static final String MOD_ID = "briars";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	/** Walking through or handling a briar. */
	public static final RegistryKey<DamageType> BRIAR = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "briar"));
	/** Eating a briar berry. */
	public static final RegistryKey<DamageType> BRIAR_BERRY = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "briar_berry"));

	/** The crown of thorns pricking whoever wears it. */
	public static final RegistryKey<DamageType> CROWN = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "crown_of_thorns"));

	/** On boots or leggings: no harm from anything in the {@code #briars:pricks} damage tag, and no slowing ({@link Bushwhacker}). The id is its first name, Thornproof: gear has it. */
	public static final RegistryKey<Enchantment> BUSHWHACKER = RegistryKey.of(RegistryKeys.ENCHANTMENT, Identifier.of(MOD_ID, "thornproof"));

	/** Being consumed by kudzu in your sleep (the {@link KudzuBed} easter egg). */
	public static final RegistryKey<DamageType> KUDZU = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "kudzu"));

	/** Smothering under quicksand. */
	public static final RegistryKey<DamageType> QUICKSAND_DAMAGE = RegistryKey.of(RegistryKeys.DAMAGE_TYPE, Identifier.of(MOD_ID, "quicksand"));

	public static GameRules.Key<GameRules.BooleanRule> KUDZU_SPREADS;
	/** Off: no new pools generate, and quicksand still holds you but never hurts. */
	public static GameRules.Key<GameRules.BooleanRule> QUICKSAND;

	@Override
	public void onInitialize() {
		if (!PackCore.isEnabled(MOD_ID)) return;
		KUDZU_SPREADS = GameRuleRegistry.register("doKudzuSpread", GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));
		QUICKSAND = GameRuleRegistry.register("doQuicksand", GameRules.Category.UPDATES, GameRuleFactory.createBooleanRule(true));
		ModBlocks.register();
		Harvest.register();
		ModWorld.register();
		KudzuBed.register();
		CommandRegistrationCallback.EVENT.register((dispatcher, registries, env) -> BriarsCommand.register(dispatcher));
		LOGGER.info("Briars loaded");
	}
}
