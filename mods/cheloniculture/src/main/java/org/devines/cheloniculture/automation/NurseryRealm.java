package org.devines.cheloniculture.automation;

import net.minecraft.block.Block;
import net.minecraft.fluid.Fluid;
import net.minecraft.fluid.Fluids;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import org.devines.cheloniculture.genetics.Marker;
import org.devines.cheloniculture.genetics.TurtleType;

/**
 * Which dimension a nursery recreates, set by what its floors are made of (never by the ground it stands on): sand and
 * water for the Overworld, soul sand and lava for the Nether, end stone alone for the End. Turtles from that dimension grow
 * normally; Overworld turtles are stunted anywhere else, and Nether and End turtles do not grow at all outside their own.
 */
public enum NurseryRealm {
	OVERWORLD(Fluids.WATER, Items.GRASS_BLOCK),
	NETHER(Fluids.LAVA, Items.SOUL_SAND),
	END(Fluids.EMPTY, Items.END_STONE);

	/** Growth speed of an Overworld turtle in a Nether or End nursery. */
	public static final double STUNTED = 0.25;

	public final Fluid fluid;
	/** Drawn next to the realm's name in the nursery screen. */
	public final Item icon;

	NurseryRealm(Fluid fluid, Item icon) {
		this.fluid = fluid;
		this.icon = icon;
	}

	/** The dimension a type comes from. */
	public static NurseryRealm home(TurtleType type) {
		return type.has(Marker.NETHER) ? NETHER : type.has(Marker.END) ? END : OVERWORLD;
	}

	/** Growth speed of {@code type} here: 1 at home, {@link #STUNTED} for an Overworld turtle away, 0 for a Nether or End turtle away. */
	public double growth(TurtleType type) {
		NurseryRealm home = home(type);
		return home == this ? 1 : home == OVERWORLD ? STUNTED : 0;
	}

	/** Dry and wet floor blocks of this realm's nursery (the End uses end stone floors for both). */
	public Block dry() { return switch (this) { case OVERWORLD -> ModAutomation.NURSERY_DRY; case NETHER -> ModAutomation.NURSERY_SOUL; case END -> ModAutomation.NURSERY_END; }; }

	public Block wet() { return switch (this) { case OVERWORLD -> ModAutomation.NURSERY_WET; case NETHER -> ModAutomation.NURSERY_LAVA; case END -> ModAutomation.NURSERY_END; }; }

	/** The realm a floor block belongs to, or null for frames and controllers. */
	public static NurseryRealm of(Block floor) {
		for (NurseryRealm r : values()) if (floor == r.dry() || floor == r.wet()) return r;
		return null;
	}

	public String langKey() { return "realm.cheloniculture." + name().toLowerCase(java.util.Locale.ROOT); }
}
