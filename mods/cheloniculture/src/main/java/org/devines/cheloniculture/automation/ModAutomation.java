package org.devines.cheloniculture.automation;

import net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;
import org.devines.cheloniculture.Cheloniculture;
import org.devines.cheloniculture.climate.Climate;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/** Registration of the automation chain: tubes, tank parts and controller, nursery parts and controller, tide gate machine, tide gate frame and portal. */
public final class ModAutomation {
	/** Items of the blocks below, in creative tab order. */
	public static final List<Item> ITEMS = new ArrayList<>();

	public static final Block SMALL_TUBE = register("small_tube", s -> new TubeBlock(true, s), glass());
	public static final Block LARGE_TUBE = register("large_tube", s -> new TubeBlock(false, s), glass());
	/** A pane of tank glass with an access panel in it. */
	public static final Block TANK = register("tank_controller", s -> new TankParts.Machine(s, TankBlockEntity::new, () -> ModAutomation.TANK_BE), clear());
	public static final Block TANK_FRAME = register("tank_frame", TankParts.Frame::new, metal().nonOpaque());
	public static final Block TANK_GLASS = register("tank_glass", TankParts.Glass::new, clear());
	public static final Block NURSERY_DRY = nursery("nursery_dry_floor");
	public static final Block NURSERY_WET = nursery("nursery_wet_floor");
	/** Nether nursery floors: soul sand, and a pool of lava ({@link NurseryRealm}). */
	public static final Block NURSERY_SOUL = nursery("nursery_soul_floor");
	public static final Block NURSERY_LAVA = nursery("nursery_lava_floor", true);
	/** End nursery floor: end stone, in all four floor places. */
	public static final Block NURSERY_END = nursery("nursery_end_floor");
	public static final Block NURSERY_FRAME = nursery("nursery_frame");
	/** Takes the place of one of the four frames: a nursery needs exactly one. */
	public static final Block NURSERY_CONTROLLER = nursery("nursery_controller");
	public static final Block TIDE_GATE = register("tide_gate", s -> new MachineBlock(s, TideGateBlockEntity::new, () -> ModAutomation.TIDE_GATE_BE), metal());
	/** The player-built tide gate: eight of these in a ring, a pearl in each, open a {@link #TIDE_PORTAL}. */
	public static final Block TIDE_FRAME = register("tide_gate_frame", TideFrameBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.CYAN).strength(1.5f, 6f).sounds(BlockSoundGroup.STONE).nonOpaque()
			.luminance(s -> s.get(TideFrameBlock.PEARLED) ? 3 : 0));
	public static final Block TIDE_PORTAL = registerBlock("tide_gate_portal", TidePortalBlock::new,
		AbstractBlock.Settings.create().mapColor(MapColor.WATER_BLUE).strength(-1f, 3600000f).dropsNothing().nonOpaque()
			.sounds(BlockSoundGroup.GLASS).luminance(s -> 7).pistonBehavior(PistonBehavior.BLOCK)
			.solidBlock((s, w, p) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> false));

	public static final BlockEntityType<TubeBlockEntity> TUBE_BE = blockEntity("tube", TubeBlockEntity::new, SMALL_TUBE, LARGE_TUBE);
	public static final BlockEntityType<TankBlockEntity> TANK_BE = blockEntity("tank_controller", TankBlockEntity::new, TANK);
	public static final BlockEntityType<NurseryBlockEntity> NURSERY_BE = blockEntity("nursery", NurseryBlockEntity::new, NURSERY_DRY, NURSERY_WET, NURSERY_SOUL, NURSERY_LAVA, NURSERY_END, NURSERY_FRAME, NURSERY_CONTROLLER);
	public static final BlockEntityType<TideGateBlockEntity> TIDE_GATE_BE = blockEntity("tide_gate", TideGateBlockEntity::new, TIDE_GATE);

	static { TidePortal.registerPoi(TIDE_PORTAL); }

	private static Block nursery(String name) { return nursery(name, false); }

	private static Block nursery(String name, boolean lava) {
		return register(name, s -> new NurseryBlock(s, NurseryBlockEntity::new, () -> ModAutomation.NURSERY_BE),
			metal().nonOpaque().luminance(s -> lava ? 12 : s.get(Climate.CLIMATE) ? Climate.LUMINANCE : 0));
	}

	private static AbstractBlock.Settings glass() {
		return AbstractBlock.Settings.create().strength(0.6f).sounds(BlockSoundGroup.GLASS).nonOpaque();
	}

	/** See-through like glass: no suffocation, no blocked view. */
	private static AbstractBlock.Settings clear() {
		return glass().solidBlock((s, w, p) -> false).suffocates((s, w, p) -> false).blockVision((s, w, p) -> false);
	}

	private static AbstractBlock.Settings metal() {
		return AbstractBlock.Settings.create().strength(2.5f).sounds(BlockSoundGroup.COPPER);
	}

	private static Block registerBlock(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, Identifier.of(Cheloniculture.MOD_ID, name));
		return Registry.register(Registries.BLOCK, key, factory.apply(settings.registryKey(key)));
	}

	private static Block register(String name, Function<AbstractBlock.Settings, Block> factory, AbstractBlock.Settings settings) {
		Identifier id = Identifier.of(Cheloniculture.MOD_ID, name);
		Block block = registerBlock(name, factory, settings);
		RegistryKey<Item> itemKey = RegistryKey.of(RegistryKeys.ITEM, id);
		ITEMS.add(Registry.register(Registries.ITEM, itemKey, new BlockItem(block, new Item.Settings().registryKey(itemKey).useBlockPrefixedTranslationKey())));
		return block;
	}

	private static <T extends net.minecraft.block.entity.BlockEntity> BlockEntityType<T> blockEntity(String name, FabricBlockEntityTypeBuilder.Factory<T> factory, Block... blocks) {
		return Registry.register(Registries.BLOCK_ENTITY_TYPE, Identifier.of(Cheloniculture.MOD_ID, name), FabricBlockEntityTypeBuilder.create(factory, blocks).build());
	}

	public static void register() {} // forces class load (and therefore registration)

	private ModAutomation() {}
}
